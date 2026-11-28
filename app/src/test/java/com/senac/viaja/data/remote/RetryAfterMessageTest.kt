package com.senac.viaja.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class RetryAfterMessageTest {
    @Test
    fun usesSecondsForShortWaits() {
        assertEquals("Muitas tentativas. Tente novamente em 45 segundos.", retryAfterMessage("45"))
    }

    @Test
    fun roundsLongWaitsUpToMinutes() {
        assertEquals("Muitas tentativas. Tente novamente em 2 minutos.", retryAfterMessage("61"))
    }

    @Test
    fun fallsBackWhenHeaderIsMissing() {
        assertEquals(
            "Muitas tentativas. Aguarde um pouco antes de tentar novamente.",
            retryAfterMessage(null)
        )
    }
}
