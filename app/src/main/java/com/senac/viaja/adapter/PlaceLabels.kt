package com.senac.viaja.adapter

internal fun placeTypeLabel(types: List<String>?): String? {
    val type = types?.firstOrNull { it.isNotBlank() }?.trim()?.lowercase() ?: return null
    return when (type) {
        "hotel", "lodging", "accommodation" -> "Hotel"
        "restaurant" -> "Restaurante"
        "cafe", "coffee_shop" -> "Café"
        "bar", "night_club" -> "Bar e vida noturna"
        "museum" -> "Museu"
        "attraction", "tourist_attraction" -> "Atração turística"
        "other" -> "Outros"
        "aquarium" -> "Aquário"
        "art_gallery" -> "Galeria de arte"
        "zoo" -> "Zoológico"
        "park", "national_park" -> "Parque"
        "beach" -> "Praia"
        "shopping_mall", "store" -> "Compras"
        "airport" -> "Aeroporto"
        "train_station", "transit_station" -> "Transporte"
        "coworking_space" -> "Coworking"
        else -> type.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}
