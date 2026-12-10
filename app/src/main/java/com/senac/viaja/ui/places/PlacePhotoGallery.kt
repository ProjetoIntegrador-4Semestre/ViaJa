package com.senac.viaja.ui.places

import android.content.Intent
import android.net.Uri
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.senac.viaja.R
import com.senac.viaja.data.model.Place
import com.senac.viaja.data.model.PhotoAuthor
import com.senac.viaja.data.remote.ApiClient

internal object PlacePhotoGallery {
    fun bind(activity: AppCompatActivity, place: Place) {
        val photos = place.photos.orEmpty().map { ApiClient.photoUrl(it.name) to it.authors.orEmpty() }
            .ifEmpty { listOfNotNull(place.photoUrl?.let { it to listOf(PhotoAuthor(place.photoAttribution, place.photoAttributionUri)) }) }
        val gallery = activity.findViewById<RecyclerView>(R.id.placePhotoGallery)
        val manager = gallery.layoutManager as LinearLayoutManager
        val counter = activity.findViewById<TextView>(R.id.tvImageCounter)
        val authors = activity.findViewById<TextView>(R.id.placePhotoAuthors)
        val previous = activity.findViewById<View>(R.id.placePreviousPhoto)
        val next = activity.findViewById<View>(R.id.placeNextPhoto)
        activity.findViewById<View>(R.id.placeNoPhotos).isVisible = photos.isEmpty()
        gallery.isVisible = photos.isNotEmpty()
        counter.isVisible = photos.isNotEmpty()
        previous.isVisible = photos.size > 1
        next.isVisible = photos.size > 1
        val snap = PagerSnapHelper()
        gallery.onFlingListener = null
        gallery.clearOnScrollListeners()
        snap.attachToRecyclerView(gallery)
        fun update(index: Int) {
            counter.text = "${index + 1} / ${photos.size}"
            previous.isEnabled = index > 0
            next.isEnabled = index < photos.lastIndex
            val text = SpannableStringBuilder()
            photos.getOrNull(index)?.second.orEmpty().filter { !it.displayName.isNullOrBlank() }.forEach { author ->
                if (text.isNotEmpty()) text.append(" · ")
                val start = text.length
                text.append(author.displayName)
                val uri = author.uri?.let(Uri::parse)
                if (uri?.scheme == "https") text.setSpan(object : ClickableSpan() {
                    override fun onClick(widget: View) {
                        runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    }
                }, start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (text.isNotEmpty()) text.insert(0, "Fotos: ")
            val source = place.photos?.getOrNull(index)?.googleMapsUri?.let(Uri::parse)
            if (source?.scheme == "https") {
                if (text.isNotEmpty()) text.append("\n")
                val start = text.length
                text.append("Ver foto no Google Maps")
                text.setSpan(object : ClickableSpan() {
                    override fun onClick(widget: View) { runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, source)) } }
                }, start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            authors.text = text
            authors.isVisible = text.isNotEmpty()
            authors.setLinkTextColor(activity.getColor(R.color.redesign_forest))
            authors.movementMethod = LinkMovementMethod.getInstance()
        }
        gallery.adapter = object : RecyclerView.Adapter<PhotoHolder>() {
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PhotoHolder {
                val frame = android.widget.FrameLayout(parent.context).apply { layoutParams = RecyclerView.LayoutParams(-1, -1) }
                val image = ImageView(parent.context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
                val status = TextView(parent.context).apply {
                    gravity = android.view.Gravity.CENTER
                    setTextColor(parent.context.getColor(R.color.redesign_forest))
                }
                frame.addView(image, android.widget.FrameLayout.LayoutParams(-1, -1))
                frame.addView(status, android.widget.FrameLayout.LayoutParams(-1, -1))
                return PhotoHolder(frame, image, status)
            }
            override fun getItemCount() = photos.size
            override fun onBindViewHolder(holder: PhotoHolder, position: Int) {
                holder.image.contentDescription = "${place.name}, foto ${position + 1} de ${photos.size}"
                fun load() {
                    holder.status.text = "Carregando foto…"
                    holder.status.isVisible = true
                    holder.status.isClickable = false
                    CatalogImages.show(holder.image, photos[position].first) { loaded ->
                        holder.status.isVisible = !loaded
                        holder.status.text = "Não foi possível carregar a foto. Toque para tentar novamente."
                        holder.status.isClickable = !loaded
                    }
                }
                holder.status.setOnClickListener { load() }
                load()
            }
        }
        gallery.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) snap.findSnapView(manager)?.let { update(manager.getPosition(it)) }
            }
        })
        previous.setOnClickListener { gallery.smoothScrollToPosition((manager.findFirstVisibleItemPosition() - 1).coerceAtLeast(0)) }
        next.setOnClickListener { gallery.smoothScrollToPosition((manager.findFirstVisibleItemPosition() + 1).coerceAtMost(photos.lastIndex)) }
        update(0)
    }
    private class PhotoHolder(frame: View, val image: ImageView, val status: TextView) : RecyclerView.ViewHolder(frame)
}
