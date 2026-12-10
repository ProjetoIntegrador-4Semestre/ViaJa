package com.senac.viaja.adapter

internal fun placeTypeLabel(types: List<String>?): String? {
    val type = types?.firstOrNull { it.isNotBlank() }?.trim()?.lowercase() ?: return null
    return when (type) {
        "hotel", "lodging", "accommodation" -> "Hotel"
        "restaurant" -> "Restaurante"
        "cafe", "coffee_shop" -> "Café"
        "bar", "night_club" -> "Bar e vida noturna"
        "museum" -> "Museu"
        "art_museum" -> "Museu de arte"
        "history_museum" -> "Museu de história"
        "science_museum" -> "Museu de ciência"
        "historical_landmark", "historical_place" -> "Patrimônio histórico"
        "monument" -> "Monumento"
        "church", "cathedral" -> "Igreja"
        "botanical_garden", "garden" -> "Jardim"
        "observation_deck" -> "Mirante"
        "cultural_center" -> "Centro cultural"
        "performing_arts_theater" -> "Teatro"
        "event_venue" -> "Espaço de eventos"
        "visitor_center" -> "Centro de visitantes"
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
