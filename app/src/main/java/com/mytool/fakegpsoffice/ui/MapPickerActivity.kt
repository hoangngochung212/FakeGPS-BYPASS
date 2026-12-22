package com.mytool.fakegpsoffice.ui

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.mytool.fakegpsoffice.R
import com.mytool.fakegpsoffice.databinding.ActivityMapPickerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MapPickerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMapPickerBinding
    private var pickedPoint: GeoPoint? = null
    private var marker: Marker? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMapPickerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        title = getString(R.string.title_map_picker)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val initLat = intent.getDoubleExtra(EXTRA_LAT, DEFAULT_LAT)
        val initLng = intent.getDoubleExtra(EXTRA_LNG, DEFAULT_LNG)
        val initialGeo = GeoPoint(initLat, initLng)

        binding.mapView.apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(16.0)
            controller.setCenter(initialGeo)
        }

        marker = Marker(binding.mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        }
        binding.mapView.overlays.add(marker)

        val tapOverlay = MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                updatePickedPoint(p)
                return true
            }

            override fun longPressHelper(p: GeoPoint): Boolean {
                updatePickedPoint(p)
                return true
            }
        })
        binding.mapView.overlays.add(0, tapOverlay)

        if (intent.hasExtra(EXTRA_LAT) && intent.hasExtra(EXTRA_LNG)) {
            updatePickedPoint(initialGeo)
        } else {
            binding.tvPickedCoords.text = getString(R.string.hint_tap_map)
        }

        binding.btnSearch.setOnClickListener { performSearch() }
        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performSearch()
                true
            } else {
                false
            }
        }

        binding.btnConfirmPoint.setOnClickListener {
            val point = pickedPoint ?: return@setOnClickListener
            val result = Intent().apply {
                putExtra(EXTRA_LAT, point.latitude)
                putExtra(EXTRA_LNG, point.longitude)
            }
            setResult(RESULT_OK, result)
            finish()
        }
    }

    private fun performSearch() {
        val query = binding.etSearch.text.toString().trim()
        if (query.isEmpty()) return

        hideKeyboard()
        parseCoordinates(query)?.let { point ->
            moveToAndPick(point)
            return
        }

        binding.btnSearch.isEnabled = false
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { queryNominatim(query) }
            binding.btnSearch.isEnabled = true
            result.onSuccess { point ->
                if (point != null) {
                    moveToAndPick(point)
                } else {
                    Toast.makeText(this@MapPickerActivity, R.string.error_search_not_found, Toast.LENGTH_SHORT).show()
                }
            }.onFailure {
                Toast.makeText(this@MapPickerActivity, R.string.error_search_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun parseCoordinates(text: String): GeoPoint? {
        val parts = text.split(",").map { it.trim() }
        if (parts.size != 2) return null
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lng = parts[1].toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
        return GeoPoint(lat, lng)
    }

    private fun queryNominatim(query: String): Result<GeoPoint?> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = URL("https://nominatim.openstreetmap.org/search?format=json&limit=1&q=$encoded")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            // Nominatim requires a descriptive User-Agent header.
            setRequestProperty("User-Agent", "$packageName/1.0")
        }
        try {
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            if (arr.length() == 0) return@runCatching null
            val obj = arr.getJSONObject(0)
            GeoPoint(obj.getDouble("lat"), obj.getDouble("lon"))
        } finally {
            conn.disconnect()
        }
    }

    private fun moveToAndPick(point: GeoPoint) {
        updatePickedPoint(point)
        binding.mapView.controller.animateTo(point)
        if (binding.mapView.zoomLevelDouble < 16.0) {
            binding.mapView.controller.setZoom(16.0)
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(InputMethodManager::class.java)
        imm?.hideSoftInputFromWindow(binding.etSearch.windowToken, 0)
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        binding.mapView.onPause()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun updatePickedPoint(point: GeoPoint) {
        pickedPoint = point
        marker?.position = point
        binding.tvPickedCoords.text = String.format("%.6f, %.6f", point.latitude, point.longitude)
        binding.btnConfirmPoint.isEnabled = true
        binding.mapView.invalidate()
    }

    companion object {
        const val EXTRA_LAT = "extra_lat"
        const val EXTRA_LNG = "extra_lng"
        private const val DEFAULT_LAT = 21.028511
        private const val DEFAULT_LNG = 105.804817
    }
}
