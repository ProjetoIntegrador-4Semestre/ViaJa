package com.senac.viaja.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.senac.viaja.data.model.*
import com.senac.viaja.data.remote.ApiClient
import com.senac.viaja.data.remote.retryAfterMessage
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

const val SESSION_EXPIRED_ACTION="com.senac.viaja.SESSION_EXPIRED"

class AuthRepository(context: Context) {

    private val applicationContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        applicationContext.getSharedPreferences("viaja_session", Context.MODE_PRIVATE)
    }

    init {
        ApiClient.AuthSession.tokenProvider = { getToken() }
        ApiClient.AuthSession.onUnauthorized = { rejectedToken ->
            val current = prefs.getString("auth_token", null)?.let { runCatching { SessionCipher.decrypt(it) }.getOrNull() }
            if (current == rejectedToken){
                clearSession()
                applicationContext.sendBroadcast(android.content.Intent(SESSION_EXPIRED_ACTION).setPackage(applicationContext.packageName))
            }
        }
    }

    fun login(
        email: String,
        senha: String,
        onSuccess: (AuthToken) -> Unit,
        onError: (String) -> Unit
    ) {
        ApiClient.service.login(LoginRequest(email, senha)).enqueue(object : Callback<LoginResponse> {
            override fun onResponse(call: Call<LoginResponse>, response: Response<LoginResponse>) {
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    val user = body.user
                    val rawToken = response.headers()["Authorization"]
                        ?.takeIf { it.startsWith("Bearer ") }?.removePrefix("Bearer ")
                    if (user == null || user.id <= 0 || user.email.isBlank() || !isTokenCurrent(rawToken)) {
                        onError("Resposta de autenticação inválida. Tente novamente.")
                        return
                    }
                    val token = AuthToken(token = rawToken!!, user = user)
                    try { saveSession(token); onSuccess(token) } catch(error:Exception) { onError("Não foi possível proteger a sessão neste dispositivo.") }
                } else {
                    if (response.code() == 429) {
                        onError(retryAfterMessage(response.headers()["Retry-After"]))
                        return
                    }
                    val errorMsg = when (response.code()) {
                        401 -> "E-mail ou senha inválidos."
                        503 -> "O serviço de login está temporariamente indisponível. Tente novamente em instantes."
                        else -> "Não foi possível entrar agora. Tente novamente."
                    }
                    onError(errorMsg)
                }
            }

            override fun onFailure(call: Call<LoginResponse>, t: Throwable) {
                onError("Falha na conexão com a API: ${t.localizedMessage}")
            }
        })
    }

    fun register(
        name: String,
        email: String,
        senha: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        ApiClient.service.signup(SignupRequest(name, email, senha)).enqueue(object : Callback<ApiResponse> {
            override fun onResponse(call: Call<ApiResponse>, response: Response<ApiResponse>) {
                if (response.isSuccessful) {
                    onSuccess()
                } else {
                    if (response.code() == 429) {
                        onError(retryAfterMessage(response.headers()["Retry-After"]))
                        return
                    }
                    val errorMsg = response.errorBody()?.string() ?: "Erro ao registrar na API"
                    onError(errorMsg)
                }
            }

            override fun onFailure(call: Call<ApiResponse>, t: Throwable) {
                onError("Falha na conexão com a API: ${t.localizedMessage}")
            }
        })
    }

    fun getToken(): String? {
        val stored = prefs.getString("auth_token", null)
        val token = stored?.let { runCatching { SessionCipher.decrypt(it) }.getOrNull() }
        if (!isTokenCurrent(token)) {
            clearSession(false)
            return null
        }
        if(stored!=null&&!stored.startsWith("enc:"))runCatching{prefs.edit().putString("auth_token",SessionCipher.encrypt(token!!)).apply()}
        return token
    }

    fun getUser(): ViajaUser? {
        if (getToken() == null) return null
        val id = prefs.all["user_id"] as? Long ?: return null
        val email = prefs.getString("user_email", null)
        if (id <= 0 || email.isNullOrBlank()) return null
        return ViajaUser(id, email, prefs.getString("user_name", null), prefs.getString("user_mode", null), prefs.getInt("user_preference_level", -1).takeIf { it >= 0 })
    }

    fun clearSession(revokeOffline: Boolean = true) {
        prefs.edit().clear().apply()
        if(revokeOffline) applicationContext.getSharedPreferences("viaja_offline_access",Context.MODE_PRIVATE).edit().clear().apply()
    }
    fun offlineOwner(): Long? = applicationContext.getSharedPreferences("viaja_offline_access",Context.MODE_PRIVATE).getLong("owner",0).takeIf { it>0 }
    fun install(token: String,user: ViajaUser): Boolean {
        if(!isTokenCurrent(token)||user.id<=0||user.email.isBlank())return false
        return runCatching { saveSession(AuthToken(token,user)); true }.getOrDefault(false)
    }

    private fun isTokenCurrent(token: String?): Boolean {
        return try {
            val parts = token?.split('.') ?: return false
            if (parts.size != 3) return false
            val payload = String(android.util.Base64.decode(parts[1], android.util.Base64.URL_SAFE), Charsets.UTF_8)
            val claims = org.json.JSONObject(payload)
            claims.getLong("exp") > System.currentTimeMillis() / 1000 && claims.getString("sub").isNotBlank()
        } catch (error: Exception) {
            false
        }
    }

    fun updateStoredUser(name: String, email: String, defaultMode: String? = null, preferenceLevel: Int? = null) {
        getUser() ?: return
        val editor = prefs.edit()
            .putString("user_name", name)
            .putString("user_email", email)
        defaultMode?.let { editor.putString("user_mode", it) }
        preferenceLevel?.let { editor.putInt("user_preference_level", it.coerceIn(0, 100)) }
        editor.apply()
    }

    private fun saveSession(token: AuthToken) {
        val encrypted = SessionCipher.encrypt(token.token)
        prefs.edit()
            .putString("auth_token", encrypted)
            .putLong("user_id", token.user.id)
            .putString("user_mode", token.user.defaultMode)
            .putString("user_email", token.user.email)
            .putString("user_name", token.user.name ?: "")
            .putInt("user_preference_level", token.user.preferenceLevel ?: if (token.user.defaultMode == "work") 100 else 0)
            .apply()
        applicationContext.getSharedPreferences("viaja_offline_access",Context.MODE_PRIVATE).edit().putLong("owner",token.user.id).apply()
    }
}
