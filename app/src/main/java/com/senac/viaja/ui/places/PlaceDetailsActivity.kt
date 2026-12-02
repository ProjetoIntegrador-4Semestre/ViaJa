package com.senac.viaja.ui.places

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions
import com.senac.viaja.R
import com.senac.viaja.adapter.placeTypeLabel
import com.senac.viaja.data.model.MapCoordinate
import com.senac.viaja.data.model.Place
import com.senac.viaja.data.model.RouteResponse
import com.senac.viaja.data.repository.AuthRepository
import com.senac.viaja.data.repository.MapsRepository
import com.senac.viaja.data.repository.PlaceRepository
import com.senac.viaja.data.repository.SavedRepository
import com.senac.viaja.ui.main.NearbyPlaces
import com.senac.viaja.ui.main.PAGE_TAB_EXTRA
import com.senac.viaja.ui.main.PageTab
import com.senac.viaja.ui.main.PlaceViewModel
import com.senac.viaja.ui.main.setPageContent
import com.senac.viaja.ui.trips.TripListActivity

class PlaceDetailsActivity : AppCompatActivity() {

    private lateinit var placeViewModel: PlaceViewModel

    private var currentPlace: Place? = null
    private var isSaved = false
    private var googleMap: GoogleMap? = null
    private var mapPosition: LatLng? = null
    private var geocodingAddress: String? = null
    private val mapsRepository = MapsRepository()
    private var nearby: NearbyPlaces? = null
    private lateinit var routeButton: MaterialButton
    private val locationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) traceRoute() else Toast.makeText(this, "Permita o acesso à localização para calcular a rota.", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tabId = intent.getIntExtra(PAGE_TAB_EXTRA, R.id.nav_explore)
        val tab = PageTab.entries.firstOrNull { it.menuId == tabId } ?: PageTab.EXPLORE
        val headerTitle = setPageContent(R.layout.activity_place_details, "Lugar", tab) { finish() }

        placeViewModel = ViewModelProvider(this).get(PlaceViewModel::class.java)

        val placeId = intent.getStringExtra("place_id") ?: ""

        val ivBookmark: ImageView = findViewById(R.id.ivBookmark)
        val btnAddToTrip: MaterialButton = findViewById(R.id.btnAddToTrip)
        val btnConsultSite: MaterialButton = findViewById(R.id.btnConsultSite)
        val btnStreetView: MaterialButton = findViewById(R.id.btnStreetView)
        routeButton = findViewById(R.id.btnRoute)

        val tvPlaceName = findViewById<android.widget.TextView>(R.id.tvPlaceName)
        val tvPlaceRating = findViewById<android.widget.TextView>(R.id.tvPlaceRating)
        val tvPlaceRatingCount = findViewById<android.widget.TextView>(R.id.tvPlaceRatingCount)
        val tvPlaceCity = findViewById<android.widget.TextView>(R.id.tvPlaceCity)
        val tvPlaceDescription = findViewById<android.widget.TextView>(R.id.tvPlaceDescription)
        val tvPlacePrice = findViewById<android.widget.TextView>(R.id.tvPlacePrice)
        val chipType = findViewById<Chip>(R.id.chipType)
        val chipRating = findViewById<Chip>(R.id.chipRating)

        val mapFragment = supportFragmentManager.findFragmentByTag("place-map") as? SupportMapFragment
            ?: SupportMapFragment.newInstance().also {
                supportFragmentManager.beginTransaction().replace(R.id.imgPlaceMap, it, "place-map").commit()
            }
        mapFragment.getMapAsync {
            googleMap = it
            renderMap()
        }

        val user = AuthRepository(this).getUser()
        val localId = placeId.toLongOrNull()
        var persistedLocalId = localId
        val savedRepository = SavedRepository()
        val placeRepository = PlaceRepository()
        fun withPersistedLocal(onReady: (Long) -> Unit) {
            val existingId = persistedLocalId
            if (existingId != null) {
                onReady(existingId)
                return
            }
            placeRepository.importPlace(placeId, { imported ->
                val importedId = imported.id.toLongOrNull()
                if (importedId == null) {
                    ivBookmark.isEnabled = true
                    Toast.makeText(this, "A API não devolveu um lugar válido.", Toast.LENGTH_LONG).show()
                } else {
                    persistedLocalId = importedId
                    onReady(importedId)
                }
            }, { message ->
                ivBookmark.isEnabled = true
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            })
        }
        updateBookmarkIcon(ivBookmark)
        ivBookmark.visibility = View.VISIBLE
        btnAddToTrip.visibility = View.VISIBLE
        chipRating.visibility = if (localId == null) View.GONE else View.VISIBLE
        ivBookmark.isEnabled = user == null || localId == null
        if (user != null && localId != null) {
            savedRepository.isSaved(user.id, localId, { saved ->
                isSaved = saved
                updateBookmarkIcon(ivBookmark)
                ivBookmark.isEnabled = true
            }, { message ->
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            })
        }
        ivBookmark.setOnClickListener {
            if (user == null || AuthRepository(this).getUser() == null) {
                startActivity(Intent(this, com.senac.viaja.ui.auth.LoginActivity::class.java))
                finish()
                return@setOnClickListener
            }
            ivBookmark.isEnabled = false
            withPersistedLocal { resolvedId ->
                savedRepository.isSaved(user.id, resolvedId, { saved ->
                    isSaved = saved
                    val onSuccess = {
                        isSaved = !isSaved
                        updateBookmarkIcon(ivBookmark)
                        ivBookmark.isEnabled = true
                        Toast.makeText(this, if (isSaved) "Lugar salvo" else "Lugar removido dos salvos", Toast.LENGTH_SHORT).show()
                    }
                    val onError: (String) -> Unit = { message ->
                        ivBookmark.isEnabled = true
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    }
                    if (isSaved) savedRepository.unsave(user.id, resolvedId, onSuccess, onError)
                    else savedRepository.save(user.id, resolvedId, onSuccess, onError)
                }, { message ->
                    ivBookmark.isEnabled = true
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                })
            }
        }

        btnAddToTrip.setOnClickListener {
            withPersistedLocal { resolvedId ->
                val intent = Intent(this@PlaceDetailsActivity, TripListActivity::class.java)
                intent.putExtra("add_place_id", resolvedId.toString())
                startActivity(intent)
            }
        }

        btnConsultSite.visibility = View.GONE
        btnConsultSite.setOnClickListener {
            val url = currentPlace?.website ?: currentPlace?.googleMapsUri ?: return@setOnClickListener
            try {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
            } catch (_: android.content.ActivityNotFoundException) {
                Toast.makeText(this, "Nenhum navegador disponível.", Toast.LENGTH_SHORT).show()
            }
        }
        btnStreetView.visibility = View.GONE
        routeButton.visibility = View.GONE
        routeButton.setOnClickListener { traceRoute() }
        btnStreetView.setOnClickListener {
            val place = currentPlace ?: return@setOnClickListener
            val position = mapPosition ?: return@setOnClickListener
            startActivity(Intent(this, StreetViewActivity::class.java)
                .putExtra(StreetViewActivity.EXTRA_LATITUDE, position.latitude)
                .putExtra(StreetViewActivity.EXTRA_LONGITUDE, position.longitude)
                .putExtra(StreetViewActivity.EXTRA_NAME, place.name)
                .putExtra(PAGE_TAB_EXTRA, tab.menuId))
        }

        findViewById<View>(R.id.imgHero).visibility=View.GONE
        placeViewModel.place.observe(this) { place ->
            CatalogImages.show(findViewById(R.id.imgHero),place.photoUrl)
            chipRating.text="Avaliar"
            currentPlace = place
            if (persistedLocalId == null && place.localId != null) {
                persistedLocalId = place.localId
                if (user != null) savedRepository.isSaved(user.id, place.localId, { saved ->
                    isSaved = saved
                    updateBookmarkIcon(ivBookmark)
                }, {})
            }
            if (place.source == "google") chipRating.visibility = View.GONE
            val source = when(place.source){"mock","demo"->"catálogo demonstrativo; confirme os dados antes de viajar";"google"->"Google Places";null->"catálogo do Viajá";else->place.source}
            val hours = place.openingHours?.takeIf { it.isNotBlank() }?.let { "\n\nHorários\n$it" }.orEmpty()
            tvPlaceDescription.text = place.description.orEmpty()+hours+"\n\nFonte: "+source
            val externalUrl = place.website ?: place.googleMapsUri
            val website = externalUrl?.let(android.net.Uri::parse)
            btnConsultSite.visibility = if (website?.scheme == "https" && !website.host.isNullOrBlank()) View.VISIBLE else View.GONE
            btnConsultSite.text = if (place.website == null && place.googleMapsUri != null) "Abrir no Maps" else "Consultar site"
            headerTitle.text = place.name
            tvPlaceName.text = place.name
            tvPlaceRating.text = place.rating?.toString() ?: "Sem avaliações"
            tvPlaceRatingCount.text = if (place.ratingCount != null) "(${place.ratingCount})" else "(0)"
            tvPlaceCity.text = place.address ?: ""
            chipType.text = placeTypeLabel(place.categories) ?: "Local"
            chipRating.text = "Avaliar"
            findViewById<android.widget.TextView>(R.id.tvPriceLabel).text =
                if (place.source == "google") "Faixa de preço do Google" else "Valor do catálogo · confira a unidade"
            tvPlacePrice.text = if (place.price != null) {
                java.text.NumberFormat.getCurrencyInstance(java.util.Locale.forLanguageTag("pt-BR")).format(place.price / 100.0)
            } else if (!place.priceHint.isNullOrBlank()) {
                "Faixa de preço: ${place.priceHint}"
            } else {
                "Preço sob consulta"
            }
            resolveMapPosition(place)
        }

        placeViewModel.error.observe(this) { message ->
            if (message != null && message.isNotEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }

        findViewById<View>(R.id.tvPlaceName).setOnLongClickListener {
            if (localId == null || currentPlace?.source == "google") return@setOnLongClickListener false
            if(AuthRepository(this).getUser()==null){startActivity(Intent(this,com.senac.viaja.ui.auth.LoginActivity::class.java))}
            else com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle("Avaliar este lugar")
                .setItems(arrayOf("1 estrela","2 estrelas","3 estrelas","4 estrelas","5 estrelas")){_,index->
                    com.senac.viaja.data.remote.ApiClient.service.rate(placeId,com.senac.viaja.data.model.RatingWrite(index+1)).enqueue(object:retrofit2.Callback<com.senac.viaja.data.model.RatingResult>{
                        override fun onResponse(call:retrofit2.Call<com.senac.viaja.data.model.RatingResult>,response:retrofit2.Response<com.senac.viaja.data.model.RatingResult>){Toast.makeText(this@PlaceDetailsActivity,if(response.isSuccessful)"Avaliação salva" else "Não foi possível salvar a avaliação",Toast.LENGTH_SHORT).show();if(response.isSuccessful)placeViewModel.getPlace(placeId)}
                        override fun onFailure(call:retrofit2.Call<com.senac.viaja.data.model.RatingResult>,failure:Throwable){Toast.makeText(this@PlaceDetailsActivity,"Não foi possível confirmar a avaliação",Toast.LENGTH_SHORT).show()}
                    })
                }.show()
            true
        }
        chipRating.text="Avaliar"
        chipRating.setOnClickListener {findViewById<View>(R.id.tvPlaceName).performLongClick()}
        listOf(R.id.tvAmenitiesTitle,R.id.amenitiesRow1,R.id.amenitiesRow2).forEach{findViewById<View>(it).visibility=View.GONE}
        findViewById<android.widget.TextView>(R.id.tvPriceLabel).text="Valor do catálogo · confira a unidade"
        if (localId != null) {
            tvPlaceRatingCount.contentDescription = "Segure o nome do lugar para avaliar"
        }
        placeViewModel.getPlace(placeId)
    }

    private fun updateBookmarkIcon(ivBookmark: ImageView) {
        ivBookmark.setImageResource(R.drawable.ic_bookmark)
        ivBookmark.alpha = if (isSaved) 1f else 0.55f
        ivBookmark.contentDescription = if (isSaved) "Remover dos salvos" else "Salvar lugar"
        ivBookmark.isSelected = isSaved
        ivBookmark.alpha = if (isSaved) 1f else 0.5f
        ivBookmark.contentDescription = if (isSaved) "Remover dos salvos" else "Salvar lugar"
    }

    private fun renderMap() {
        val map = googleMap ?: return
        val place = currentPlace ?: return
        val position = mapPosition
        val container = findViewById<View>(R.id.imgPlaceMap)
        if (position == null) {
            container.visibility = View.GONE
            return
        }
        container.visibility = View.VISIBLE
        map.clear()
        map.addMarker(MarkerOptions().position(position).title(place.name).snippet(place.address))
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(position, 15f))
        map.uiSettings.isMapToolbarEnabled = true
    }

    private fun resolveMapPosition(place: Place) {
        val latitude = place.lat
        val longitude = place.lng
        if (latitude != null && longitude != null && latitude in -90.0..90.0 && longitude in -180.0..180.0) {
            updateMapPosition(LatLng(latitude, longitude))
            return
        }
        val address = place.address?.takeIf { it.isNotBlank() }
        if (address == null || geocodingAddress == address) {
            updateMapPosition(null)
            return
        }
        geocodingAddress = address
        mapsRepository.geocode(address, { result ->
            if (currentPlace == place) updateMapPosition(result?.let { LatLng(it.latitude, it.longitude) })
        }, {
            if (currentPlace == place) updateMapPosition(null)
        })
    }

    private fun updateMapPosition(position: LatLng?) {
        mapPosition = position
        val visibility = if (position == null) View.GONE else View.VISIBLE
        findViewById<View>(R.id.btnStreetView).visibility = visibility
        routeButton.visibility = visibility
        renderMap()
    }

    private fun traceRoute() {
        val destination = mapPosition ?: return
        if (AuthRepository(this).getUser() == null) {
            Toast.makeText(this, "Entre na sua conta para calcular rotas.", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, com.senac.viaja.ui.auth.LoginActivity::class.java))
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            return
        }
        routeButton.isEnabled = false
        routeButton.text = "Calculando…"
        val locator = nearby ?: NearbyPlaces(this).also { nearby = it }
        locator.locate { location ->
            if (location == null) {
                restoreRouteButton()
                Toast.makeText(this, "Não foi possível obter sua localização.", Toast.LENGTH_LONG).show()
            } else {
                mapsRepository.route(
                    MapCoordinate(location.latitude, location.longitude),
                    MapCoordinate(destination.latitude, destination.longitude),
                    { route -> showRoute(route, LatLng(location.latitude, location.longitude), destination) },
                    { message ->
                        restoreRouteButton()
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    }
                )
            }
        }
    }

    private fun showRoute(route: RouteResponse, origin: LatLng, destination: LatLng) {
        val map = googleMap
        val points = runCatching { decodePolyline(route.encodedPolyline.orEmpty()) }.getOrDefault(emptyList())
            .map { LatLng(it.latitude, it.longitude) }
        if (map != null && points.isNotEmpty()) {
            map.clear()
            map.addMarker(MarkerOptions().position(origin).title("Sua localização"))
            map.addMarker(MarkerOptions().position(destination).title(currentPlace?.name))
            map.addPolyline(PolylineOptions().addAll(points)
                .color(ContextCompat.getColor(this, R.color.redesign_ocean)).width(10f))
            val bounds = LatLngBounds.builder().include(origin).include(destination).also { builder ->
                points.forEach(builder::include)
            }.build()
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 64))
        }
        restoreRouteButton()
        val distance = if (route.distanceMeters < 1000) "${route.distanceMeters} m"
            else String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f km", route.distanceMeters / 1000.0)
        val seconds = route.duration?.removeSuffix("s")?.toDoubleOrNull()
        val duration = seconds?.let { " · ${maxOf(1, kotlin.math.ceil(it / 60).toInt())} min" }.orEmpty()
        Toast.makeText(this, "Rota: $distance$duration", Toast.LENGTH_LONG).show()
    }

    private fun restoreRouteButton() {
        routeButton.isEnabled = true
        routeButton.text = "Traçar rota"
    }

    override fun onDestroy() {
        nearby?.cancel()
        super.onDestroy()
    }
}
