package com.senac.viaja.ui.profile

object TravelPreference {
    fun normalize(value: Int?) = (value ?: 50).coerceIn(0, 100)

    fun mode(value: Int) = if (value >= 63) "work" else "tourism"

    fun label(value: Int) = when (normalize(value)) {
        in 0..12 -> "Turismo"
        in 13..37 -> "Descoberta com rotina"
        in 38..62 -> "Equilibrado"
        in 63..87 -> "Trabalho com experiências"
        else -> "Trabalho"
    }

    fun description(value: Int) = when (normalize(value)) {
        in 0..12 -> "Mais tempo livre, passeios e descobertas."
        in 13..37 -> "Turismo em primeiro plano, com alguma previsibilidade."
        in 38..62 -> "Equilíbrio entre experiências, descanso e compromissos."
        in 63..87 -> "Rotina de trabalho preservada, sem abrir mão da cidade."
        else -> "Agenda, deslocamentos e produtividade em primeiro plano."
    }
}
