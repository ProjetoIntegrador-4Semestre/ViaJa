package com.senac.viaja.ui.main

import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.senac.viaja.data.model.DestinationSuggestion
import com.senac.viaja.data.remote.ApiClient
import com.senac.viaja.data.remote.deliver
import retrofit2.Call

fun AppCompatActivity.chooseDestination(onSelected: (DestinationSuggestion) -> Unit) {
    val spacing = (16 * resources.displayMetrics.density).toInt()
    val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(spacing, spacing, spacing, spacing) }
    val country = Spinner(this).apply { isEnabled = false; contentDescription = "País"; minimumHeight = spacing * 3 }
    val query = EditText(this).apply { isEnabled = false; hint = "Nome da cidade"; maxLines = 1; inputType = android.text.InputType.TYPE_CLASS_TEXT }
    val search = Button(this).apply { text = "Buscar cidades"; isEnabled = false }
    val status = TextView(this).apply { text = "Carregando países…"; accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE }
    val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    listOf(country, query, search, status, results).forEach { content.addView(it) }
    content.addView(TextView(this).apply {
        text = "Resultados do Google Maps"
        setCompoundDrawablesWithIntrinsicBounds(com.senac.viaja.R.drawable.ic_google_g, 0, 0, 0)
        compoundDrawablePadding = spacing / 2
    })
    val scroll = ScrollView(this).apply { addView(content) }
    val dialog = MaterialAlertDialogBuilder(this).setTitle("Escolher destino").setView(scroll)
        .setNegativeButton("Fechar", null).create()
    var request: Call<*>? = null
    var generation = 0
    var countries = emptyList<com.senac.viaja.data.model.DestinationCountry>()
    fun invalidate() { generation++; request?.cancel(); results.removeAllViews(); status.text = "Digite pelo menos duas letras da cidade."; search.isEnabled = countries.isNotEmpty() }
    query.doAfterTextChanged { invalidate() }
    country.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, position: Int, id: Long) { invalidate() }
        override fun onNothingSelected(parent: AdapterView<*>?) = Unit
    }
    dialog.setOnDismissListener { generation++; request?.cancel() }
    dialog.show()
    fun loadCountries() {
        status.text = "Carregando países…"
        request = ApiClient.service.destinationCountries().also { call -> call.deliver({ loaded ->
            if (dialog.isShowing) {
                countries = loaded
                query.isEnabled = true
                country.isEnabled = true
                search.text = "Buscar cidades"
                country.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, loaded.map { it.name })
                country.setSelection(loaded.indexOfFirst { it.code == java.util.Locale.getDefault().country }.coerceAtLeast(0))
                search.isEnabled = true
                status.text = "Escolha o país e busque uma cidade."
            }
        }, { if (dialog.isShowing) { status.text = it; search.text = "Tentar novamente"; search.isEnabled = true } }) }
    }
    search.setOnClickListener {
        if (countries.isEmpty()) { loadCountries(); return@setOnClickListener }
        val text = query.text.toString().trim()
        if (text.length < 2) { query.error = "Digite pelo menos duas letras"; return@setOnClickListener }
        val selected = countries.getOrNull(country.selectedItemPosition) ?: return@setOnClickListener
        val version = ++generation
        request?.cancel(); results.removeAllViews(); search.isEnabled = false; status.text = "Buscando cidades…"
        request = ApiClient.service.destinationCities(text, selected.code).also { call -> call.deliver({ loaded ->
            if (dialog.isShowing && version == generation) {
                search.isEnabled = true; status.text = if (loaded.isEmpty()) "Nenhuma cidade encontrada. Revise o nome ou o país." else "Selecione a cidade:"
                loaded.forEach { destination -> results.addView(Button(this).apply {
                    this.text = destination.label
                    setOnClickListener { dialog.dismiss(); onSelected(destination) }
                }) }
            }
        }, { if (dialog.isShowing && version == generation) { search.isEnabled = true; status.text = it } }) }
    }
    loadCountries()
}
