package com.senac.viaja.data.remote

internal fun retryAfterMessage(value: String?): String {
    val seconds = value?.toLongOrNull()?.coerceAtLeast(1)
        ?: return "Muitas tentativas. Aguarde um pouco antes de tentar novamente."
    if (seconds < 60) {
        return "Muitas tentativas. Tente novamente em $seconds segundos."
    }
    val minutes = (seconds + 59) / 60
    return "Muitas tentativas. Tente novamente em $minutes minutos."
}
