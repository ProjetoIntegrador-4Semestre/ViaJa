package com.senac.viaja.data.remote

import com.senac.viaja.data.model.*
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Headers
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object ApiClient {
    private val BASE_URL = com.senac.viaja.BuildConfig.API_BASE_URL

    private val client: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val original = chain.request()
            val token = AuthSession.tokenProvider?.invoke()
            val response = chain.proceed(apiRequestWithHeaders(original, token))
            if (response.code() == 401 && token != null) AuthSession.onUnauthorized?.invoke(token)
            response
        }
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val service: ApiService by lazy {
        retrofit.create(ApiService::class.java)
    }

    fun photoUrl(photoName: String?): String? {
        if (photoName.isNullOrBlank()) return null
        val encodedName = URLEncoder.encode(photoName, StandardCharsets.UTF_8.name())
        return BASE_URL.trimEnd('/') + "/places/photos?name=" + encodedName
    }

    fun streamAiMessage(
        sessionId:String,
        body:AiMessageWrite,
        onDelta:(String)->Unit,
        onComplete:(AiTurn)->Unit,
        onError:(String)->Unit
    ):okhttp3.Call{
        val gson=com.google.gson.Gson()
        val request=Request.Builder()
            .url(BASE_URL.trimEnd('/')+"/ai/sessions/$sessionId/messages/stream")
            .header("Accept","text/event-stream")
            .post(okhttp3.RequestBody.create(okhttp3.MediaType.parse("application/json; charset=utf-8"),gson.toJson(body)))
            .build()
        val network=client.newCall(request)
        network.enqueue(object:okhttp3.Callback{
            override fun onFailure(call:okhttp3.Call,failure:java.io.IOException){
                if(!call.isCanceled())onError("Não foi possível confirmar a resposta da Vi. Confira sua conexão e tente novamente.")
            }
            override fun onResponse(call:okhttp3.Call,response:okhttp3.Response){
                var completed=false
                try {
                response.use{
                    if(!it.isSuccessful){
                        onError(apiErrorMessage(it.code(),it.header("Retry-After")))
                        return
                    }
                    var event=""
                    val data=StringBuilder()
                    fun dispatch(){
                        if(data.isEmpty() || completed || call.isCanceled())return
                        when(event){
                            "delta"->onDelta(gson.fromJson(data.toString(),AiStreamDelta::class.java).text)
                            "complete"->{
                                val turn = gson.fromJson(data.toString(),AiTurn::class.java)
                                completed=true
                                onComplete(turn)
                            }
                            "error"->{
                                val failure=gson.fromJson(data.toString(),AiStreamError::class.java)
                                completed=true
                                onError(apiErrorMessage(failure.status))
                            }
                        }
                        event=""
                        data.setLength(0)
                    }
                    val responseBody=it.body()
                    if(responseBody==null){
                        onError("A resposta da Vi chegou vazia. Tente novamente.")
                        return
                    }
                    responseBody.charStream().buffered().useLines{lines->lines.forEach{line->
                        when{
                            line.isEmpty()->dispatch()
                            line.startsWith("event:")->event=line.substringAfter(':').trim()
                            line.startsWith("data:")->{
                                if(data.isNotEmpty())data.append('\n')
                                data.append(line.substringAfter(':').trimStart())
                            }
                        }
                    }}
                    dispatch()
                    if(!completed&&!call.isCanceled())onError("A resposta da Vi terminou antes de ser confirmada. Tente novamente.")
                }
                } catch (failure: Exception) {
                    if (!completed && !call.isCanceled()) onError("A resposta da Vi foi interrompida. Tente novamente para recuperar a conversa.")
                }
            }
        })
        return network
    }

    object AuthSession {
        var onUnauthorized: ((String) -> Unit)? = null
        var tokenProvider: (() -> String?)? = null
    }
}

private data class AiStreamDelta(val text:String)
private data class AiStreamError(val status:Int,val message:String?)

interface ApiService {
    @GET("account/profile") fun account(): Call<AccountProfile>
    @PUT("account/profile") fun saveAccount(@Body body: ProfileWrite): Call<ProfileSession>
    @HTTP(method="DELETE",path="account/profile",hasBody=true) fun deleteAccount(@Body body: DeleteAccountWrite): Call<Void>
    @GET("discovery/destinations/countries") fun destinationCountries(): Call<List<DestinationCountry>>
    @GET("discovery/destinations/cities") fun destinationCities(@Query("q") query: String, @Query("country") country: String?): Call<List<DestinationSuggestion>>
    @POST("discovery/destinations/cities") fun importDestination(@Body body: DestinationImport): Call<City>
    @GET("discovery/options") fun discoveryOptions(): Call<DiscoveryOptions>
    @GET("discovery/places") fun discover(@Query("q") query: String,@Query("cityId") city: Long?,@Query("type") type: String?,@Query("maxPrice") maxPrice: Long?,@Query("minRating") rating: Float?,@Query("sort") sort: String,@Query("page") page: Int,
        @Query("pageToken") pageToken: String?, @Query("priceLevel") priceLevel: String?, @Query("destinationId") destinationId: String? = null): Call<DiscoveryPage>
    @GET("discovery/area") fun discoverArea(@Query("q") query: String, @Query("type") type: String?,
        @Query("minRating") rating: Float?, @Query("priceLevel") price: String?, @Query("page") page: Int,
        @Query("pageToken") token: String?, @Query("south") south: Double, @Query("west") west: Double,
        @Query("north") north: Double, @Query("east") east: Double): Call<DiscoveryPage>
    @PUT("discovery/places/{id}/rating") fun rate(@Path("id") id: String,@Body body: RatingWrite): Call<RatingResult>
    @GET("trips/{id}/map") fun tripMap(@Path("id") id: Long): Call<List<MapStop>>
    @GET("trips/{id}/weather") fun tripWeather(@Path("id") id: Long): Call<WeatherView>
    @GET("trips/{id}/export") fun tripExport(@Path("id") id: Long,@Query("full") full: Boolean): Call<TripBundle>
    @GET("trips/{id}/offline") fun tripOffline(@Path("id") id: Long): Call<TripBundle>
    @GET("ai/quota") fun aiQuota(): Call<AiQuota>
    @GET("ai/sessions") fun aiSessions(): Call<List<RemoteAiSession>>
    @PUT("ai/sessions/{id}") fun aiCreate(@Path("id") id: String,@Body body: AiSessionWrite): Call<RemoteAiSession>
    @GET("ai/sessions/{id}") fun aiHistory(@Path("id") id: String): Call<List<AiTurn>>
    @DELETE("ai/sessions/{id}") fun aiDelete(@Path("id") id: String): Call<Void>
    @POST("ai/sessions/{id}/messages") fun aiSend(@Path("id") id: String,@Body body: AiMessageWrite): Call<AiTurn>
    @POST("ai/sessions/{id}/messages/{requestId}/apply") fun aiApply(@Path("id") id: String,@Path("requestId") requestId: String): Call<AiTurn>
    @POST("auth/recovery") fun recovery(@Body body: RecoveryWrite): Call<ApiResponse>
    @POST("auth/reset") fun reset(@Body body: ResetWrite): Call<ApiResponse>
    @POST("auth/google/start") fun googleStart(): Call<GoogleStart>
    @POST("auth/google/result") fun googleResult(@Body body: GooglePoll): Call<GoogleSession>



    @POST("auth/login")
    fun login(@Body body: LoginRequest): Call<LoginResponse>

    @POST("auth/signup")
    fun signup(@Body body: SignupRequest): Call<ApiResponse>


    @GET("users")
    fun getUsers(): Call<Any>

    @GET("users/{id}")
    fun getUserById(@Path("id") id: Long): Call<ViajaUser>

    @PUT("users/{id}")
    fun updateUser(@Path("id") id: Long, @Body body: Any): Call<Any>

    @GET("places/search")
    fun searchPlaces(@Query("q") q: String?): Call<List<Place>>

    @GET("places/nearby")
    fun nearbyPlaces(
        @Query("lat") latitude: Double,
        @Query("lng") longitude: Double,
        @Query("radius") radiusMeters: Double = 20_000.0
    ): Call<List<Place>>

    @GET("places")
    fun getPlaces(@Query("size") size: Int): Call<CatalogPlacePage>

    @GET("places/{id}")
    fun getPlace(@Path("id") id: String): Call<Place>

    @POST("places/import")
    fun importPlace(@Body body: LocalImportRequest): Call<Place>

    @POST("maps/routes")
    fun route(@Body body: RouteRequest): Call<RouteResponse>

    @GET("maps/geocode")
    fun geocode(@Query("address") address: String): Call<List<GeocodeResponse>>

    @POST("places")
    fun createPlace(@Body body: Any): Call<Any>

    @PUT("places/{id}")
    fun updatePlace(@Path("id") id: String, @Body body: Any): Call<Any>

    @DELETE("places/{id}")
    fun deletePlace(@Path("id") id: String): Call<Any>


    @GET("trips")
    fun getTrips(@Query("page") page: Int = 0): Call<TripPage>

    @GET("trips/user/{userId}")
    fun getTripsByUser(@Path("userId") userId: Long, @Query("page") page: Int = 0): Call<TripPage>

    @POST("trips")
    fun createTrip(@Body request: TripRequest): Call<TripResponse>

    @GET("trips/{id}")
    fun getTripById(@Path("id") id: Long): Call<TripResponse>

    @PUT("trips/{id}")
    fun updateTrip(@Path("id") id: Long, @Body request: TripRequest): Call<TripResponse>

    @DELETE("trips/{id}")
    fun deleteTrip(@Path("id") id: Long): Call<Void>


    @GET("users/{userId}/saved-locals")
    fun getSavedLocals(
        @Path("userId") userId: Long,
        @Query("page") page: Int = 0,
        @Query("size") size: Int? = null,
        @Query("sort") sort: String? = null
    ): Call<SavedPage>

    @GET("users/{userId}/saved-locals/{localId}")
    fun getSavedLocal(@Path("userId") userId: Long, @Path("localId") localId: Long): Call<SavedItem>

    @POST("users/{userId}/saved-locals")
    fun saveLocal(@Path("userId") userId: Long, @Body body: SavePlaceRequest): Call<Void>

    @DELETE("users/{userId}/saved-locals/{localId}")
    fun unsaveLocal(@Path("userId") userId: Long, @Path("localId") localId: Long): Call<Void>


    @GET("interests")
    fun getInterests(): Call<Any>

    @GET("interests/{id}")
    fun getInterestById(@Path("id") id: Long): Call<Any>

    @POST("interests")
    fun createInterest(@Body body: Any): Call<Any>

    @PUT("interests/{id}")
    fun updateInterest(@Path("id") id: Long, @Body body: Any): Call<Any>

    @DELETE("interests/{id}")
    fun deleteInterest(@Path("id") id: Long): Call<Any>


    @GET("cities")
    fun getCities(@Query("page") page: Int = 0): Call<CityPage>

    @GET("cities/{id}")
    fun getCityById(@Path("id") id: Long): Call<City>

    @POST("cities")
    fun createCity(@Body body: Any): Call<Any>

    @PUT("cities/{id}")
    fun updateCity(@Path("id") id: Long, @Body body: Any): Call<Any>

    @DELETE("cities/{id}")
    fun deleteCity(@Path("id") id: Long): Call<Any>


    @GET("locals/{localId}/reviews")
    fun getReviewsByLocal(@Path("localId") localId: Long): Call<Any>

    @POST("locals/{localId}/reviews")
    fun createReview(@Path("localId") localId: Long, @Body body: Any): Call<Any>

    @PUT("locals/{localId}/reviews/{id}")
    fun updateReview(@Path("localId") localId: Long, @Path("id") id: Long, @Body body: Any): Call<Any>

    @DELETE("locals/{localId}/reviews/{id}")
    fun deleteReview(@Path("localId") localId: Long, @Path("id") id: Long): Call<Any>


    @GET("billing/stripe/subscription")
    fun getStripeSubscription(): Call<StripeSubscription>

    @POST("billing/stripe/checkout")
    fun startStripeCheckout(): Call<StripeHostedUrl>

    @POST("billing/stripe/portal")
    fun openStripePortal(): Call<StripeHostedUrl>

    @POST("trip-locals")
    fun addTripLocal(@Body stop: TripLocal): Call<TripLocal>

    @GET("trips/{tripId}/itinerary")
    fun getEditableItinerary(@Path("tripId") tripId: Long): Call<List<TripLocal>>

    @GET("trips/{tripId}/itinerary/places")
    fun getItineraryPlaces(@Path("tripId") tripId: Long): Call<List<ItineraryPlace>>

    @PUT("trips/{tripId}/itinerary")
    fun saveItinerary(@Path("tripId") tripId: Long, @Body body: ItinerarySaveRequest): Call<List<TripLocal>>

    @GET("trip-locals/trip/{tripId}")
    fun getTripLocalsByTrip(@Path("tripId") tripId: Long): Call<List<TripLocal>>

    @POST("trip-locals")
    fun createTripLocal(@Body body: Any): Call<Any>

    @PUT("trip-locals/{tripId}/{localId}")
    fun updateTripLocal(@Path("tripId") tripId: Long, @Path("localId") localId: Long, @Body body: Any): Call<Any>

    @PUT("trip-locals/{tripId}/{localId}/schedule")
    fun updateStopSchedule(@Path("tripId") tripId: Long, @Path("localId") localId: Long, @Body schedule: StopSchedule): Call<TripLocal>

    @DELETE("trip-locals/{tripId}/{localId}")
    fun deleteTripLocal(@Path("tripId") tripId: Long, @Path("localId") localId: Long): Call<Any>


    @GET("trips/{tripId}/notes")
    fun getTripNotes(@Path("tripId") tripId: Long, @Query("sort") sort: String = "id,desc", @Query("page") page: Int = 0): Call<TripNotesPage>

    @POST("trips/{tripId}/notes")
    fun createTripNote(@Path("tripId") tripId: Long, @Body body: NoteWrite): Call<NotebookNote>

    @PUT("trips/{tripId}/notes/{id}")
    fun updateTripNote(@Path("tripId") tripId: Long, @Path("id") id: Long, @Body body: NoteWrite): Call<NotebookNote>

    @DELETE("trips/{tripId}/notes/{id}")
    fun deleteTripNote(@Path("tripId") tripId: Long, @Path("id") id: Long): Call<Void>


    @GET("trips/{tripId}/expenses")
    fun getExpenses(@Path("tripId") tripId: Long): Call<ExpenseReport>

    @PUT("trips/{tripId}/expenses/{id}")
    fun saveExpense(@Path("tripId") tripId: Long, @Path("id") id: String, @Body body: ExpenseWrite): Call<TripExpense>

    @DELETE("trips/{tripId}/expenses/{id}")
    fun deleteExpense(@Path("tripId") tripId: Long, @Path("id") id: String, @Query("version") version: Long): Call<Void>

    @GET("trips/{tripId}/expenses/{id}/receipt")
    @Headers("Accept: */*")
    fun getReceipt(@Path("tripId") tripId: Long, @Path("id") id: String): Call<okhttp3.ResponseBody>

    @Multipart
    @PUT("trips/{tripId}/expenses/{id}/receipt")
    fun uploadReceipt(@Path("tripId") tripId: Long, @Path("id") id: String, @Query("version") version: Long,
                      @Part file: okhttp3.MultipartBody.Part): Call<TripExpense>

    @DELETE("trips/{tripId}/expenses/{id}/receipt")
    fun removeReceipt(@Path("tripId") tripId: Long, @Path("id") id: String, @Query("version") version: Long): Call<TripExpense>

    @GET("trips/{tripId}/checklist")
    fun getChecklist(@Path("tripId") tripId: Long): Call<List<ChecklistItem>>

    @PUT("trips/{tripId}/checklist/{id}")
    fun saveChecklistItem(@Path("tripId") tripId: Long, @Path("id") id: String, @Body body: ChecklistWrite): Call<ChecklistItem>

    @DELETE("trips/{tripId}/checklist/{id}")
    fun deleteChecklistItem(@Path("tripId") tripId: Long, @Path("id") id: String): Call<Void>

    @GET("trip-memos/trip-locals/{tripId}/{localId}/memos")
    fun getTripMemos(@Path("tripId") tripId: Long, @Path("localId") localId: Long): Call<List<TripMemo>>

    @POST("trip-memos")
    fun createTripMemo(@Body body: MemoWrite): Call<NotebookNote>

    @PUT("trip-memos/{id}")
    fun updateTripMemo(@Path("id") id: Long, @Body body: NoteWrite): Call<NotebookNote>

    @DELETE("trip-memos/{id}")
    fun deleteTripMemo(@Path("id") id: Long): Call<Void>


    @GET("medias")
    fun getMedias(): Call<Any>

    @POST("medias")
    fun createMedia(@Body body: Any): Call<Any>

    @PUT("medias/{id}")
    fun updateMedia(@Path("id") id: Long, @Body body: Any): Call<Any>

    @DELETE("medias/{id}")
    fun deleteMedia(@Path("id") id: Long): Call<Any>


    @GET("users/{userId}/interests")
    fun getUserInterests(@Path("userId") userId: Long): Call<Any>

    @POST("users/{userId}/interests")
    fun addUserInterest(@Path("userId") userId: Long, @Body body: Any): Call<Any>

    @DELETE("users/{userId}/interests/{interestId}")
    fun removeUserInterest(@Path("userId") userId: Long, @Path("interestId") interestId: Long): Call<Any>


    @GET("locals/{localId}/interests")
    fun getLocalInterests(@Path("localId") localId: Long): Call<Any>

    @POST("locals/{localId}/interests")
    fun addLocalInterest(@Path("localId") localId: Long, @Body body: Any): Call<Any>

    @DELETE("locals/{localId}/interests/{interestId}")
    fun removeLocalInterest(@Path("localId") localId: Long, @Path("interestId") interestId: Long): Call<Any>
}

internal fun apiRequestWithHeaders(request: Request, token: String?): Request {
    val builder = request.newBuilder()
    if (request.header("Accept") == null) builder.header("Accept", "application/json")
    val contentType = request.body()?.contentType()?.toString()
    if (contentType != null) builder.header("Content-Type", contentType)
    else if (request.header("Content-Type") == null) builder.header("Content-Type", "application/json")
    if (!token.isNullOrBlank()) builder.header("Authorization", "Bearer $token")
    return builder.build()
}
