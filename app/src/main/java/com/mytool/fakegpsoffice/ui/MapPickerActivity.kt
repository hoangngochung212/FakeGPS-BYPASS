package com.mytool.fakegpsoffice.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.mytool.fakegpsoffice.R
import com.mytool.fakegpsoffice.databinding.ActivityMapPickerBinding
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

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
