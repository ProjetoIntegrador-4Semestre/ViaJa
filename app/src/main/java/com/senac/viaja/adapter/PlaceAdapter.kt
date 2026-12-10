package com.senac.viaja.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.senac.viaja.R
import com.senac.viaja.data.model.Place
import com.senac.viaja.ui.places.CatalogImages
import java.text.NumberFormat
import java.util.Locale

class PlaceAdapter(
    items: List<Place>,
    private val onClick: (Place) -> Unit
) : ListAdapter<Place, PlaceAdapter.ViewHolder>(PlaceDiff) {
    private val currency = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"))

    init {
        submitList(items)
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.imgPlace)
        val rating: TextView = view.findViewById(R.id.tvRating)
        val category: TextView = view.findViewById(R.id.tvPlaceType)
        val name: TextView = view.findViewById(R.id.tvPlaceName)
        val address: TextView = view.findViewById(R.id.tvPlaceLocation)
        val price: TextView = view.findViewById(R.id.tvPrice)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_place_card, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val place = getItem(position)
        val context = holder.itemView.context
        holder.itemView.findViewById<TextView>(R.id.tvPhotoAttribution).apply {
            text = place.photoAttribution?.let { "Foto: $it" }
            isVisible = false
        }
        CatalogImages.show(holder.image, place.photoUrl) { loaded ->
            holder.itemView.findViewById<TextView>(R.id.tvPhotoAttribution).isVisible = loaded && !place.photoAttribution.isNullOrBlank()
        }
        holder.name.text = place.name
        holder.address.text = place.address
        holder.address.isVisible = !place.address.isNullOrBlank()
        val region = listOfNotNull(place.city, place.state, place.country).filter { it.isNotBlank() }.distinct().joinToString(" · ")
        holder.itemView.findViewById<TextView>(R.id.tvPlaceRegion).apply {
            text = region
            isVisible = region.isNotBlank()
        }
        val category = placeTypeLabel(place.categories)
        holder.category.text = category
        holder.category.isVisible = category != null
        holder.rating.text = place.rating?.let { "★ " + it.toString().replace('.', ',') }
            ?: context.getString(R.string.catalog_no_ratings)
        holder.price.text = place.price?.let {
            context.getString(R.string.catalog_price, currency.format(it / 100.0))
        }
        holder.price.isVisible = place.price != null
        holder.itemView.findViewById<TextView>(R.id.tvPlaceDetails).apply {
            val details = buildList {
                place.ratingCount?.takeIf { it > 0 }?.let { add("$it avaliações") }
                place.openNow?.let { add(if (it) "Aberto agora" else "Fechado agora") }
                place.priceHint?.takeIf { it.isNotBlank() }?.let(::add)
            }
            text = details.joinToString(" · ")
            isVisible = details.isNotEmpty()
            setTextColor(context.getColor(if (place.openNow == true) R.color.redesign_ocean else R.color.redesign_muted))
        }
        holder.itemView.setOnClickListener { onClick(place) }
    }

    private object PlaceDiff : DiffUtil.ItemCallback<Place>() {
        override fun areItemsTheSame(oldItem: Place, newItem: Place) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Place, newItem: Place) = oldItem == newItem
    }
}
