package com.senac.viaja.ui.main

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.textfield.TextInputEditText
import com.senac.viaja.data.model.DestinationSuggestion
import com.senac.viaja.data.remote.ApiClient
import com.senac.viaja.data.remote.deliver
import retrofit2.Call

fun AppCompatActivity.chooseDestination(onSelected: (DestinationSuggestion) -> Unit) {
    val spacing = (20 * resources.displayMetrics.density).toInt()
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(spacing, spacing, spacing, spacing)
    }
    fun label(text: String, size: Float) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(getColor(com.senac.viaja.R.color.redesign_ink))
        setPadding(0, spacing / 2, 0, spacing / 2)
    }
    content.addView(label("Para onde vamos?", 24f))
    content.addView(label("Busque uma cidade. O país é opcional para refinar os resultados.", 14f))
    val query = TextInputEditText(this).apply {
        setTextColor(getColor(com.senac.viaja.R.color.redesign_ink))
        maxLines = 1
        inputType = android.text.InputType.TYPE_CLASS_TEXT
        imeOptions = EditorInfo.IME_ACTION_SEARCH
    }
    content.addView(TextInputLayout(this).apply {
        hint = "Busque uma cidade"
        hintTextColor = android.content.res.ColorStateList.valueOf(getColor(com.senac.viaja.R.color.redesign_muted))
        endIconContentDescription = "Limpar busca"
        endIconMode = TextInputLayout.END_ICON_CLEAR_TEXT
        addView(query)
    }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = spacing / 2 })
    var countries = emptyList<com.senac.viaja.data.model.DestinationCountry>()
    var countryCode: String? = null
    val country = AutoCompleteTextView(this).apply {
        hint = "Todos os países · digite para filtrar"
        setTextColor(getColor(com.senac.viaja.R.color.redesign_ink))
        setHintTextColor(getColor(com.senac.viaja.R.color.redesign_muted))
        threshold = 0
        minHeight = spacing * 3
        setOnClickListener { showDropDown() }
    }
    content.addView(country, LinearLayout.LayoutParams(-1, -2).apply { topMargin = spacing / 2 })
    val status = label("Digite pelo menos duas letras para começar.", 14f).apply {
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    content.addView(status)
    val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    content.addView(ScrollView(this).apply { addView(results) }, LinearLayout.LayoutParams(-1, 0, 1f))
    val retry = MaterialButton(this).apply { text = "Tentar novamente"; visibility = View.GONE }
    content.addView(retry)
    content.addView(label("Resultados do Google Maps", 12f).apply {
        setCompoundDrawablesWithIntrinsicBounds(com.senac.viaja.R.drawable.ic_google_g, 0, 0, 0)
        compoundDrawablePadding = spacing / 2
    })
    val close = MaterialButton(this, null, com.google.android.material.R.attr.borderlessButtonStyle).apply { text = "Fechar"; setTextColor(getColor(com.senac.viaja.R.color.redesign_forest)) }
    content.addView(close)
    val dialog = BottomSheetDialog(this)
    dialog.setContentView(content)
    content.layoutParams.height = (resources.displayMetrics.heightPixels * .85f).toInt()
    val handler = Handler(Looper.getMainLooper())
    var request: Call<*>? = null
    var generation = 0
    fun search() {
        val text = query.text.toString().trim()
        request?.cancel()
        val version = ++generation
        results.removeAllViews()
        retry.visibility = View.GONE
        if (text.length < 2) { status.text = "Digite pelo menos duas letras para começar."; return }
        status.text = "Buscando cidades…"
        request = ApiClient.service.destinationCities(text, countryCode).also { call ->
            call.deliver({ loaded ->
                if (dialog.isShowing && version == generation) {
                    status.text = if (loaded.isEmpty()) "Nenhuma cidade encontrada. Tente outro nome ou remova o país." else "Escolha seu destino"
                    loaded.forEach { destination ->
                        results.addView(MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                            this.text = destination.label
                            setTextColor(getColor(com.senac.viaja.R.color.redesign_forest))
                            cornerRadius = spacing / 2
                            gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
                            minHeight = spacing * 3
                            setPadding(spacing, spacing / 2, spacing, spacing / 2)
                            setOnClickListener { dialog.dismiss(); onSelected(destination) }
                        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = spacing / 2 })
                    }
                }
            }, { if (dialog.isShowing && version == generation) { status.text = it; retry.visibility = View.VISIBLE } })
        }
    }
    val pending = Runnable { search() }
    fun schedule() {
        generation++
        request?.cancel()
        results.removeAllViews()
        handler.removeCallbacks(pending)
        handler.postDelayed(pending, 450)
    }
    query.doAfterTextChanged { schedule() }
    query.setOnEditorActionListener { _, action, _ ->
        if (action == EditorInfo.IME_ACTION_SEARCH) { handler.removeCallbacks(pending); search(); true } else false
    }
    country.doAfterTextChanged {
        val selected = countries.firstOrNull { item -> item.name == it.toString() }?.code
        if (selected != countryCode) { countryCode = selected; schedule() }
    }
    retry.setOnClickListener { search() }
    close.setOnClickListener { dialog.dismiss() }
    val countryRequest = ApiClient.service.destinationCountries()
    countryRequest.deliver({ loaded ->
        if (dialog.isShowing) {
            countries = loaded
            country.setAdapter(ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, loaded.map { it.name }))
        }
    }, { country.hint = "País indisponível · busca mundial ativa" })
    dialog.setOnDismissListener { generation++; handler.removeCallbacks(pending); request?.cancel(); countryRequest.cancel() }
    dialog.show()
    dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)?.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(com.senac.viaja.R.color.white))
    dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
    dialog.behavior.skipCollapsed = true
}
