package com.senac.viaja.ui.main

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.senac.viaja.data.model.DiscoveryOptions
import com.senac.viaja.data.model.DiscoveryPage
import com.senac.viaja.data.model.Place
import com.senac.viaja.data.remote.ApiClient
import com.senac.viaja.data.remote.deliver
import com.senac.viaja.data.repository.PlaceCallback
import com.senac.viaja.data.repository.PlaceRepository
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

internal data class DiscoveryArea(val south: Double, val west: Double, val north: Double, val east: Double)

internal data class DiscoveryFilters(
    val area: DiscoveryArea? = null,
    val city: Long? = null,
    val destinationId: String? = null,
    val destinationLabel: String? = null,
    val category: String? = null,
    val maxPrice: Long? = null,
    val minRating: Float? = null,
    val sort: String = "default",
    val priceLevel: String? = null
)

internal data class DiscoveryUiState(
    val options: DiscoveryOptions? = null,
    val query: String = "",
    val filters: DiscoveryFilters = DiscoveryFilters(),
    val places: List<Place> = emptyList(),
    val total: Long = 0,
    val hasMore: Boolean = false,
    val busy: Boolean = true,
    val initialized: Boolean = false,
    val legacyCatalog: Boolean = false,
    val error: String? = null
)

internal class DiscoveryState : ViewModel() {
    private val changes = MutableLiveData(DiscoveryUiState())
    val ui: LiveData<DiscoveryUiState> = changes
    val current get() = checkNotNull(changes.value)
    private var initializing = false
    private var nextPage = 0
    private var nextPageToken: String? = null
    private var failedPage = 0

    fun initialize() {
        if (current.initialized || initializing) return
        initializing = true
        changes.value = current.copy(busy = true, error = null)
        ApiClient.service.discoveryOptions().enqueue(object : Callback<DiscoveryOptions> {
            override fun onResponse(call: Call<DiscoveryOptions>, response: Response<DiscoveryOptions>) {
                val options = response.body()
                when {
                    response.isSuccessful && options != null -> startCatalog(options, legacy = false)
                    response.code() == 404 || response.code() == 405 -> optionsFailed("Atualize a API do Viajá para usar a descoberta de destinos.")
                    else -> optionsFailed("Não foi possível carregar o catálogo.")
                }
            }

            override fun onFailure(call: Call<DiscoveryOptions>, t: Throwable) {
                optionsFailed("Não foi possível conectar ao catálogo.")
            }
        })
    }

    fun search(query: String, filters: DiscoveryFilters = current.filters) {
        if (!current.initialized || current.busy) return
        if (current.options?.source == "google" && query.isBlank() && filters.destinationId == null && filters.city == null && filters.area == null) {
            changes.value = current.copy(error = "Escolha um destino ou digite o que deseja buscar.")
            return
        }
        nextPage = 0
        nextPageToken = null
        loadPage(0, current.copy(query = query.trim(), filters = filters, places = emptyList(), total = 0, hasMore = false))
    }

    fun loadMore() {
        if (current.hasMore && !current.busy && current.error == null) loadPage(nextPage)
    }

    fun refresh() {
        if (current.error != null) retry() else search(current.query)
    }

    fun retry() {
        if (current.busy || current.error == null) return
        if (current.initialized) {
            if (current.query.isBlank() && current.filters.destinationId == null && current.filters.city == null && current.filters.area == null && current.options?.source == "google") return
            loadPage(failedPage)
        } else initialize()
    }

    private fun startCatalog(options: DiscoveryOptions?, legacy: Boolean) {
        initializing = false
        if (options?.source == "google") {
            changes.value = current.copy(options = options, initialized = true, busy = false)
        } else loadPage(0, current.copy(options = options, legacyCatalog = legacy, initialized = true))
    }

    private fun optionsFailed(message: String) {
        initializing = false
        changes.value = current.copy(busy = false, error = message)
    }

    private fun loadPage(page: Int, request: DiscoveryUiState = current) {
        changes.value = request.copy(busy = true, error = null)

        fun completed(items: List<Place>, total: Long, hasMore: Boolean) {
            nextPage = page + 1
            changes.value = current.copy(
                places = if (page == 0) items else (request.places + items).distinctBy(Place::id),
                total = total,
                hasMore = hasMore,
                busy = false
            )
        }

        fun failed(message: String) {
            failedPage = page
            changes.value = current.copy(busy = false, error = message)
        }

        if (request.legacyCatalog) {
            PlaceRepository().search(request.query, object : PlaceCallback {
                override fun onSuccess(places: List<Place>) = completed(places, places.size.toLong(), false)
                override fun onPlace(place: Place) = Unit
                override fun onError(message: String) = failed(message)
            })
        } else {
            val filters = request.filters
            val google = request.options?.source == "google"
            val sort = if (filters.sort == "default") (if (google) "relevance" else "name") else filters.sort
            val call = filters.area?.let { area ->
                ApiClient.service.discoverArea(request.query, filters.category, filters.minRating, filters.priceLevel,
                    page, if (page == 0) null else nextPageToken, area.south, area.west, area.north, area.east)
            } ?: ApiClient.service.discover(
                request.query, filters.city, filters.category, filters.maxPrice, filters.minRating,
                sort, page, if (page == 0) null else nextPageToken, filters.priceLevel, filters.destinationId
            )
            call.deliver({ result: DiscoveryPage ->
                val items = result.places.map { place ->
                    if (place.photoUrl == null) place.copy(photoUrl = ApiClient.photoUrl(place.photoName)) else place
                }
                nextPageToken = result.nextPageToken
                val count = if (google) (request.places + items).distinctBy(Place::id).size.toLong() else result.total
                completed(items, count, result.hasMore)
            }, ::failed)
        }
    }
}
