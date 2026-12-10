package com.senac.viaja.ui.main

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.senac.viaja.R
import com.senac.viaja.adapter.PlaceAdapter
import com.senac.viaja.adapter.placeTypeLabel
import com.senac.viaja.data.model.DiscoveryOptions
import com.senac.viaja.ui.places.PlaceDetailsActivity
import com.senac.viaja.ui.trips.TripFormRules

class ExploreActivity : AppCompatActivity() {
    private lateinit var state: DiscoveryState
    private lateinit var query: TextInputEditText
    private lateinit var results: RecyclerView
    private lateinit var adapter: PlaceAdapter

    private lateinit var mapView: com.google.android.gms.maps.MapView
    private var map: com.google.android.gms.maps.GoogleMap? = null
    private var mapVisible = false
    private var mappedPlaces = emptyList<com.senac.viaja.data.model.Place>()
    private var mappedFilters: DiscoveryFilters? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPageContent(R.layout.activity_explore, getString(R.string.explore_title), PageTab.EXPLORE, topLevel = true)
        setPageRefresh { state.refresh() }

        state = ViewModelProvider(this)[DiscoveryState::class.java]
        query = findViewById(R.id.exploreQuery)
        query.setText(state.current.query)
        query.setOnEditorActionListener { _, action, _ ->
            if (action != EditorInfo.IME_ACTION_SEARCH) return@setOnEditorActionListener false
            submitSearch()
            true
        }
        findViewById<Chip>(R.id.exploreSearch).setOnClickListener { submitSearch() }
        findViewById<Chip>(R.id.exploreFilters).setOnClickListener {
            state.current.options?.let(::showFilters)
        }

        results = findViewById(R.id.exploreResults)
        adapter = PlaceAdapter(emptyList()) { place ->
            startActivity(Intent(this, PlaceDetailsActivity::class.java)
                .putExtra("place_id", place.id)
                .putExtra(PAGE_TAB_EXTRA, R.id.nav_explore))
        }.apply {
            stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        }
        results.adapter = adapter

        findViewById<MaterialButton>(R.id.exploreDestination).setOnClickListener {
            chooseDestination { destination ->
                submitSearch(state.current.filters.copy(area = null, city = null, destinationId = destination.id, destinationLabel = destination.label))
            }
        }
        setupMap(savedInstanceState)
        state.ui.observe(this, ::render)
        state.initialize()
    }

    private fun submitSearch(filters: DiscoveryFilters = state.current.filters) {
        if (!state.current.initialized || state.current.busy) return
        WindowInsetsControllerCompat(window, query).hide(WindowInsetsCompat.Type.ime())
        query.clearFocus()
        results.scrollToPosition(0)
        state.search(query.text.toString(), filters)
    }

    private fun render(ui: DiscoveryUiState) {
        if (!ui.busy) finishPageRefresh()
        findViewById<MaterialButton>(R.id.exploreDestination).apply {
            text = if (ui.filters.area != null) "Área do mapa · trocar destino" else ui.filters.destinationLabel ?: "Escolher destino"
            isEnabled = !ui.busy
        }
        adapter.submitList(ui.places)
        renderMap(ui)
        renderActiveFilters(ui)
        findViewById<Chip>(R.id.exploreMapToggle).isVisible = ui.options?.source == "google"
        findViewById<LinearProgressIndicator>(R.id.exploreProgress).isVisible = ui.busy
        findViewById<Chip>(R.id.exploreSearch).isEnabled = ui.initialized && !ui.busy
        findViewById<Chip>(R.id.exploreFilters).apply {
            isVisible = ui.options != null
            isEnabled = !ui.busy
            val active = listOf(ui.filters.city, ui.filters.category, ui.filters.maxPrice, ui.filters.minRating, ui.filters.priceLevel)
                .count { it != null } + if (ui.filters.sort != "default") 1 else 0
            text = if (active == 0) getString(R.string.explore_filters) else getString(R.string.explore_filters_active, active)
        }

        val summary = when {
            ui.error != null -> ui.error
            ui.busy && ui.options == null -> "Conectando ao catálogo… O primeiro acesso pode levar até 3 minutos."
            ui.busy -> getString(R.string.explore_loading)
            ui.places.isEmpty() && ui.query.isBlank() && ui.filters.destinationId == null && ui.filters.area == null -> "Escolha uma cidade ou busque um lugar para começar."
            ui.places.isEmpty() -> getString(R.string.explore_empty)
            else -> resources.getQuantityString(R.plurals.explore_result_count, if (ui.total == 1L) 1 else 2, ui.total)
        }
        findViewById<TextView>(R.id.exploreStatus).text = if (ui.legacyCatalog) {
            getString(R.string.explore_legacy_status, summary)
        } else if (ui.options?.source == "mock") {
            getString(R.string.explore_demo_status, summary)
        } else if (ui.options?.source == "google") {
            getString(R.string.explore_google_status, summary)
        } else summary

        findViewById<MaterialButton>(R.id.exploreResultsAction).apply {
            isVisible = !ui.busy && (ui.hasMore || ui.error != null)
            text = if (ui.error != null) "Tentar novamente" else getString(R.string.explore_more)
            setOnClickListener { if (ui.error != null) state.retry() else state.loadMore() }
        }
    }

    private fun setupMap(saved: Bundle?) {
        mapVisible = saved?.getBoolean("explore_map_visible") ?: false
        mapView = findViewById(R.id.exploreMap)
        mapView.onCreate(saved?.getBundle("explore_map_state"))
        val toggle = findViewById<Chip>(R.id.exploreMapToggle)
        fun showMap(visible: Boolean) {
            mapVisible = visible
            findViewById<androidx.swiperefreshlayout.widget.SwipeRefreshLayout>(R.id.pageRefresh).isEnabled = !visible
            results.isVisible = !visible
            findViewById<android.view.View>(R.id.exploreMapContainer).isVisible = visible
            toggle.text = if (visible) "Lista" else "Mapa"
        }
        toggle.isChecked = mapVisible
        showMap(mapVisible)
        toggle.setOnCheckedChangeListener { _, checked -> showMap(checked) }
        mapView.getMapAsync { ready ->
            map = ready
            ready.uiSettings.isMapToolbarEnabled = false
            ready.uiSettings.isZoomControlsEnabled = true
            ready.moveCamera(com.google.android.gms.maps.CameraUpdateFactory.newLatLngZoom(
                com.google.android.gms.maps.model.LatLng(-14.2, -51.9), 3f))
            ready.setOnCameraMoveStartedListener { reason ->
                if (reason != com.google.android.gms.maps.GoogleMap.OnCameraMoveStartedListener.REASON_DEVELOPER_ANIMATION) {
                    findViewById<android.view.View>(R.id.exploreSearchArea).isVisible = true
                }
            }
            ready.setOnMarkerClickListener { marker ->
                val place = marker.tag as? com.senac.viaja.data.model.Place
                if (place != null) findViewById<MaterialButton>(R.id.exploreMapPlace).apply {
                    text = listOfNotNull(place.name, place.rating?.let { "★ $it" }, "Ver detalhes →").joinToString("\n")
                    isVisible = true
                    setOnClickListener {
                        startActivity(Intent(this@ExploreActivity, PlaceDetailsActivity::class.java)
                            .putExtra("place_id", place.id).putExtra(PAGE_TAB_EXTRA, R.id.nav_explore))
                    }
                }
                true
            }
            ready.setOnMapClickListener { findViewById<android.view.View>(R.id.exploreMapPlace).isVisible = false }
            renderMap(state.current)
        }
        findViewById<MaterialButton>(R.id.exploreSearchArea).setOnClickListener {
            val bounds = map?.projection?.visibleRegion?.latLngBounds ?: return@setOnClickListener
            if (!state.current.busy) {
                submitSearch(state.current.filters.copy(area = DiscoveryArea(bounds.southwest.latitude,
                    bounds.southwest.longitude, bounds.northeast.latitude, bounds.northeast.longitude)))
                it.isVisible = false
            }
        }
    }

    private fun renderMap(ui: DiscoveryUiState) {
        findViewById<MaterialButton>(R.id.exploreSearchArea).isEnabled = !ui.busy && ui.initialized
        val ready = map ?: return
        if (mappedPlaces == ui.places && mappedFilters == ui.filters) return
        val fit = mappedFilters != ui.filters || mappedPlaces.isEmpty()
        mappedPlaces = ui.places
        mappedFilters = ui.filters
        ready.clear()
        findViewById<android.view.View>(R.id.exploreMapPlace).isVisible = false
        val positions = ui.places.mapNotNull { place ->
            if (place.lat == null || place.lng == null) null else {
                val position = com.google.android.gms.maps.model.LatLng(place.lat, place.lng)
                ready.addMarker(com.google.android.gms.maps.model.MarkerOptions().position(position).title(place.name))?.tag = place
                position
            }
        }
        if (fit && positions.isNotEmpty() && ui.filters.area == null) mapView.post {
            if (positions.size == 1) ready.moveCamera(com.google.android.gms.maps.CameraUpdateFactory.newLatLngZoom(positions.first(), 13f))
            else {
                val bounds = com.google.android.gms.maps.model.LatLngBounds.builder()
                positions.forEach(bounds::include)
                ready.moveCamera(com.google.android.gms.maps.CameraUpdateFactory.newLatLngBounds(bounds.build(),
                    resources.displayMetrics.widthPixels, (300 * resources.displayMetrics.density).toInt(), 60))
            }
        }
    }

    private fun renderActiveFilters(ui: DiscoveryUiState) {
        val group = findViewById<com.google.android.material.chip.ChipGroup>(R.id.exploreActiveFilters)
        group.removeAllViews()
        fun filter(label: String, cleared: DiscoveryFilters) {
            group.addView(Chip(this).apply {
                text = label
                setTextColor(getColor(R.color.redesign_forest))
                setChipBackgroundColorResource(R.color.redesign_line)
                closeIconTint = android.content.res.ColorStateList.valueOf(getColor(R.color.redesign_forest))
                isCloseIconVisible = true
                isEnabled = !ui.busy
                closeIconContentDescription = "Remover filtro $label"
                setOnCloseIconClickListener { submitSearch(cleared) }
            })
        }
        val filters = ui.filters
        filters.category?.let { filter(placeTypeLabel(listOf(it)) ?: it, filters.copy(category = null)) }
        filters.minRating?.let { filter("★ $it ou mais", filters.copy(minRating = null)) }
        filters.priceLevel?.let {
            val label = when (it) {
                "PRICE_LEVEL_FREE" -> "Grátis"
                "PRICE_LEVEL_INEXPENSIVE" -> "$"
                "PRICE_LEVEL_MODERATE" -> "$$"
                "PRICE_LEVEL_EXPENSIVE" -> "$$$"
                else -> "$$$$"
            }
            filter(label, filters.copy(priceLevel = null))
        }
        group.isVisible = group.childCount > 0
    }

    override fun onStart() { super.onStart(); mapView.onStart() }
    override fun onResume() { super.onResume(); if (::mapView.isInitialized) mapView.onResume() }
    override fun onPause() { mapView.onPause(); super.onPause() }
    override fun onStop() { mapView.onStop(); super.onStop() }
    override fun onDestroy() { mapView.onDestroy(); super.onDestroy() }
    override fun onLowMemory() { super.onLowMemory(); mapView.onLowMemory() }
    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putBoolean("explore_map_visible", mapVisible)
        val mapState = Bundle()
        mapView.onSaveInstanceState(mapState)
        out.putBundle("explore_map_state", mapState)
    }

    private fun showFilters(options: DiscoveryOptions) {
        val filters = state.current.filters
        val content = layoutInflater.inflate(R.layout.dialog_explore_filters, null)
        val cities = options.cities.filter { it.id != null && !it.name.isNullOrBlank() }
        val city = content.findViewById<Spinner>(R.id.filterCity)
        city.bind(listOf(getString(R.string.explore_all_cities)) + cities.map { it.name.orEmpty() },
            cities.indexOfFirst { it.id == filters.city } + 1)

        city.isVisible = options.source != "google"
        content.findViewById<android.view.View>(R.id.filterCityLabel).isVisible = city.isVisible

        val category = content.findViewById<Spinner>(R.id.filterCategory)
        category.bind(listOf(getString(R.string.explore_all_categories)) +
            options.types.map { placeTypeLabel(listOf(it)) ?: it },
            options.types.indexOf(filters.category) + 1)

        val ratings = listOf(null, 3f, 4f, 4.5f)
        val rating = content.findViewById<Spinner>(R.id.filterRating)
        rating.bind(resources.getStringArray(R.array.explore_rating_choices).toList(), ratings.indexOf(filters.minRating))

        val google = options.source == "google"
        val sorts = if (google) listOf("default") else listOf("default", "rating", "price")
        val sort = content.findViewById<Spinner>(R.id.filterSort)
        val sortLabels = if (google) listOf("Relevância")
            else resources.getStringArray(R.array.explore_sort_choices).toList()
        sort.bind(sortLabels, sorts.indexOf(filters.sort))
        sort.isVisible = !google
        content.findViewById<android.view.View>(R.id.filterSortLabel).isVisible = !google

        val priceLevels = listOf(null, "PRICE_LEVEL_FREE", "PRICE_LEVEL_INEXPENSIVE", "PRICE_LEVEL_MODERATE",
            "PRICE_LEVEL_EXPENSIVE", "PRICE_LEVEL_VERY_EXPENSIVE")
        val priceLevel = content.findViewById<Spinner>(R.id.filterPriceLevel)
        content.findViewById<android.view.View>(R.id.filterPriceLevelGroup).isVisible = google
        priceLevel.bind(listOf("Qualquer faixa", "Grátis", "$", "$$", "$$$", "$$$$"), priceLevels.indexOf(filters.priceLevel))

        val price = content.findViewById<TextInputLayout>(R.id.filterPrice).apply { isVisible = !google }
        val priceInput = content.findViewById<TextInputEditText>(R.id.filterPriceInput)
        priceInput.keyListener = DigitsKeyListener.getInstance("0123456789,.")
        priceInput.setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        priceInput.setText(TripFormRules.budgetInput(filters.maxPrice))

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.explore_filters)
            .setView(content)
            .setNegativeButton("Cancelar", null)
            .setNeutralButton(R.string.explore_clear_filters) { _, _ -> submitSearch(DiscoveryFilters(area = filters.area, destinationId = filters.destinationId, destinationLabel = filters.destinationLabel)) }
            .setPositiveButton(R.string.explore_apply_filters, null)
            .show()

        listOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL).forEach {
            dialog.getButton(it).setTextColor(getColor(R.color.redesign_forest))
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val rawPrice = priceInput.text.toString().trim()
            val priceInReais = if (decimalPointPrice.matches(rawPrice)) rawPrice.replace('.', ',') else rawPrice
            val maxPrice = if (google) null else try {
                TripFormRules.validate("Filtro", "", "", priceInReais).budgetCents
            } catch (_: IllegalArgumentException) {
                price.error = getString(R.string.explore_price_error)
                priceInput.requestFocus()
                return@setOnClickListener
            }
            dialog.dismiss()
            submitSearch(DiscoveryFilters(
                area = filters.area,
                city = if (google) null else cities.getOrNull(city.selectedItemPosition - 1)?.id,
                destinationId = filters.destinationId,
                destinationLabel = filters.destinationLabel,
                category = options.types.getOrNull(category.selectedItemPosition - 1),
                maxPrice = maxPrice,
                minRating = ratings[rating.selectedItemPosition],
                sort = sorts[sort.selectedItemPosition],
                priceLevel = if (google) priceLevels[priceLevel.selectedItemPosition] else null
            ))
        }
    }

    private fun Spinner.bind(labels: List<String>, selected: Int) {
        adapter = ArrayAdapter(context, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        setSelection(selected.coerceAtLeast(0))
    }

    private companion object {
        val decimalPointPrice = Regex("[0-9]+\\.[0-9]{1,2}")
    }
}
