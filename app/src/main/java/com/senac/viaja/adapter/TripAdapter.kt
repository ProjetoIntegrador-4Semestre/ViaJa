package com.senac.viaja.adapter

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.senac.viaja.R
import com.senac.viaja.ui.trips.TripFormRules
import com.senac.viaja.data.model.Trip

class TripAdapter(
    private val items: List<Trip>,
    private val onClick: (Trip) -> Unit
) : RecyclerView.Adapter<TripAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.tv_trip_name)
        val mode: TextView = view.findViewById(R.id.chipTripMode)
        val dates: TextView = view.findViewById(R.id.tvTripDates)
        val budget: TextView = view.findViewById(R.id.tvTripBudget)
        val status: TextView = view.findViewById(R.id.tripCardStatus)
        val accent: View = view.findViewById(R.id.tripAccent)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_trip_card, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val trip = items[position]
        holder.name.text = trip.name ?: "Viagem"
        holder.mode.text = if (trip.mode == "work") "TRABALHO" else "TURISMO"
        holder.dates.text = TripFormRules.datesLabel(trip.startDate, trip.endDate)
        holder.budget.text = trip.totalBudgetCents?.let {
            java.text.NumberFormat.getCurrencyInstance(java.util.Locale.forLanguageTag("pt-BR")).format(it / 100.0)
        } ?: "Orçamento a definir"
        holder.status.text = when (trip.status) {
            "active" -> "Em andamento"
            "completed" -> "Concluída"
            "cancelled" -> "Cancelada"
            else -> "Planejada"
        }
        val accentColor = when (trip.status) {
            "active" -> R.color.redesign_coral
            "completed" -> R.color.redesign_forest
            "cancelled" -> R.color.redesign_disabled
            else -> R.color.redesign_ocean
        }
        holder.accent.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(holder.itemView.context, accentColor)
        )
        holder.itemView.setOnClickListener { onClick(trip) }
    }

    override fun getItemCount(): Int = items.size
}
