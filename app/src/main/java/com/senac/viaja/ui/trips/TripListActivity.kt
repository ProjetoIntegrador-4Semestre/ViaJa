package com.senac.viaja.ui.trips

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.senac.viaja.R
import com.senac.viaja.adapter.TripAdapter
import com.senac.viaja.data.model.Trip
import com.senac.viaja.data.repository.AuthRepository
import com.senac.viaja.ui.main.PageTab
import com.senac.viaja.ui.main.TripViewModel
import com.senac.viaja.ui.main.setPageContent

class TripListActivity : AppCompatActivity() {

    private lateinit var viewModel: TripViewModel
    private lateinit var recycler: RecyclerView
    private lateinit var status: TextView
    private lateinit var emptyState: View
    private lateinit var emptyDetail: TextView
    private var trips: List<Trip> = emptyList()
    private var filter = TripFilter.ALL

    private enum class TripFilter {
        ALL,
        UPCOMING,
        COMPLETED
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Viaja_Journey)
        super.onCreate(savedInstanceState)
        setPageContent(R.layout.activity_trip_list, "Minhas viagens", PageTab.TRIPS, topLevel = true)

        viewModel = ViewModelProvider(this).get(TripViewModel::class.java)

        val userId = AuthRepository(this).getUser()?.id ?: run {
            startActivity(Intent(this, com.senac.viaja.ui.auth.LoginActivity::class.java))
            finish()
            return
        }

        recycler = findViewById(R.id.recycler_trips)
        status = findViewById(R.id.tvTripListSubtitle)
        emptyState = findViewById(R.id.tripEmptyState)
        emptyDetail = findViewById(R.id.tripEmptyDetail)
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = tripAdapter(emptyList())
        status.setOnClickListener { viewModel.listByUser(userId) }

        findViewById<ChipGroup>(R.id.tripFilters).setOnCheckedStateChangeListener { _, checkedIds ->
            filter = when (checkedIds.firstOrNull()) {
                R.id.tripFilterUpcoming -> TripFilter.UPCOMING
                R.id.tripFilterCompleted -> TripFilter.COMPLETED
                else -> TripFilter.ALL
            }
            renderTrips()
        }

        viewModel.trips.observe(this) { result ->
            trips = result
            renderTrips()
        }

        viewModel.error.observe(this) { message ->
            if (message != null && message.isNotEmpty()) {
                status.text = "$message Toque para tentar novamente."
            }
        }

        val btnAddTrip: MaterialButton = findViewById(R.id.btnAddTrip)
        viewModel.loading.observe(this) { loading ->
            btnAddTrip.isEnabled = !loading
            if (loading) {
                recycler.visibility = View.GONE
                emptyState.visibility = View.GONE
            }
            if (loading) status.text = "Carregando viagens…"
        }
        btnAddTrip.setOnClickListener {
            openTripEditor()
        }
    }

    private fun renderTrips() {
        val visibleTrips = when (filter) {
            TripFilter.ALL -> trips
            TripFilter.UPCOMING -> trips.filter { it.status == null || it.status == "planned" || it.status == "active" }
            TripFilter.COMPLETED -> trips.filter { it.status == "completed" }
        }
        status.text = when {
            trips.isEmpty() -> "Nenhuma viagem criada ainda"
            visibleTrips.size == trips.size -> "${trips.size} ${if (trips.size == 1) "viagem" else "viagens"} no seu mapa"
            else -> "${visibleTrips.size} de ${trips.size} viagens neste filtro"
        }
        recycler.adapter = tripAdapter(visibleTrips)
        recycler.visibility = if (visibleTrips.isEmpty()) View.GONE else View.VISIBLE
        emptyState.visibility = if (visibleTrips.isEmpty()) View.VISIBLE else View.GONE
        emptyDetail.text = if (trips.isEmpty()) {
            "Planeje um destino e acompanhe cada etapa por aqui."
        } else {
            "Nenhuma viagem combina com este filtro."
        }
    }

    private fun tripAdapter(items: List<Trip>) = TripAdapter(items) { trip ->
        openTripDashboard(trip.id ?: "")
    }

    private val editorResult = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val id = result.data?.getLongExtra(TripEditorActivity.TRIP_ID, -1L) ?: -1L
            if (id > 0) openTripDashboard(id.toString())
        }
    }

    private fun openTripEditor() {
        editorResult.launch(Intent(this, TripEditorActivity::class.java))
    }

    override fun onResume() {
        super.onResume()
        val userId = AuthRepository(this).getUser()?.id ?: run { finish(); return }
        if (::viewModel.isInitialized) viewModel.listByUser(userId)
    }

    private fun openTripDashboard(tripId: String) {
        val placeId = intent.getStringExtra("add_place_id")?.toLongOrNull()
        val selectedTripId = tripId.toLongOrNull() ?: return
        if (placeId != null) {
            startActivity(Intent(this, TripItineraryActivity::class.java)
                .putExtra(TripItineraryActivity.TRIP_ID, selectedTripId)
                .putExtra(TripItineraryActivity.ADD_PLACE_ID, placeId))
            return
        }
        val intent = Intent(this@TripListActivity, TripDashboardActivity::class.java)
        intent.putExtra("trip_id", tripId)
        startActivity(intent)
    }
}
