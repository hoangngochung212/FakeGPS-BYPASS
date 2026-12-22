package com.mytool.fakegpsoffice.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.mytool.fakegpsoffice.R
import com.mytool.fakegpsoffice.data.Point
import com.mytool.fakegpsoffice.data.PointRepository
import com.mytool.fakegpsoffice.data.Preferences
import com.mytool.fakegpsoffice.databinding.ActivityMainBinding
import com.mytool.fakegpsoffice.mock.LocationMockController
import com.mytool.fakegpsoffice.service.FakeGpsService

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: Preferences
    private lateinit var repository: PointRepository
    private lateinit var adapter: PointAdapter

    private var points = mutableListOf<Point>()
    private var selectedPoint: Point? = null

    private val mapPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val data = result.data ?: return@registerForActivityResult
        val lat = data.getDoubleExtra(MapPickerActivity.EXTRA_LAT, Double.NaN)
        val lng = data.getDoubleExtra(MapPickerActivity.EXTRA_LNG, Double.NaN)
        if (!lat.isNaN() && !lng.isNaN()) {
            showSavePointDialog(lat, lng)
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val fineGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
        if (fineGranted) {
            startMockingSelected()
        } else {
            Toast.makeText(this, R.string.error_location_permission, Toast.LENGTH_LONG).show()
        }
    }

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val error = intent?.getStringExtra(FakeGpsService.EXTRA_ERROR)
            if (error != null) {
                Toast.makeText(this@MainActivity, error, Toast.LENGTH_LONG).show()
            }
            updateUiState()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = Preferences(this)
        repository = PointRepository(this)

        adapter = PointAdapter(
            onSelect = { point -> selectPoint(point) },
            onRename = { point -> showRenameDialog(point) },
            onDelete = { point -> confirmDelete(point) }
        )

        binding.rvPoints.layoutManager = LinearLayoutManager(this)
        binding.rvPoints.adapter = adapter

        binding.btnPickOnMap.setOnClickListener {
            val intent = Intent(this, MapPickerActivity::class.java).apply {
                selectedPoint?.let {
                    putExtra(MapPickerActivity.EXTRA_LAT, it.latitude)
                    putExtra(MapPickerActivity.EXTRA_LNG, it.longitude)
                }
            }
            mapPickerLauncher.launch(intent)
        }

        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        binding.btnToggleMock.setOnClickListener {
            if (prefs.isMockRunning) {
                FakeGpsService.stop(this)
            } else {
                ensurePermissionsAndStart()
            }
        }

        binding.btnOpenDevOptions.setOnClickListener {
            openDeveloperOptions()
        }

        binding.btnBatteryOptimization.setOnClickListener {
            requestIgnoreBatteryOptimizations()
        }

        loadPoints()
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(FakeGpsService.ACTION_STATE_CHANGED)
        ContextCompat.registerReceiver(
            this,
            stateReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        updateUiState()
    }

    override fun onPause() {
        super.onPause()
        runCatching { unregisterReceiver(stateReceiver) }
    }

    private fun loadPoints() {
        points = repository.loadAll()
        val savedId = prefs.selectedPointId
        selectedPoint = points.firstOrNull { it.id == savedId } ?: points.firstOrNull()
        prefs.selectedPointId = selectedPoint?.id
        adapter.submitList(points, selectedPoint?.id)
        binding.tvEmptyState.visibility = if (points.isEmpty()) View.VISIBLE else View.GONE
        updateUiState()
    }

    private fun selectPoint(point: Point) {
        selectedPoint = point
        prefs.selectedPointId = point.id
        adapter.submitList(points, point.id)
        updateUiState()
    }

    private fun updateUiState() {
        val running = prefs.isMockRunning
        val mockSelected = LocationMockController.isMockLocationSelected(this)

        binding.cardMockWarning.visibility = if (mockSelected) View.GONE else View.VISIBLE
        binding.tvStatus.text = if (running) {
            getString(R.string.status_running)
        } else {
            getString(R.string.status_stopped)
        }
        binding.tvStatus.setTextColor(
            getColor(if (running) R.color.status_on else R.color.status_off)
        )

        val point = selectedPoint
        binding.tvSelectedPoint.text = if (point != null) {
            String.format("%s (%.6f, %.6f)", point.name, point.latitude, point.longitude)
        } else {
            getString(R.string.no_point_selected)
        }

        binding.btnToggleMock.text = if (running) {
            getString(R.string.action_stop)
        } else {
            getString(R.string.action_start)
        }
        binding.btnToggleMock.setBackgroundColor(
            getColor(if (running) R.color.danger else R.color.primary)
        )
    }

    private fun ensurePermissionsAndStart() {
        if (selectedPoint == null) {
            Toast.makeText(this, R.string.error_no_point_selected, Toast.LENGTH_SHORT).show()
            return
        }
        if (!LocationMockController.isMockLocationSelected(this)) {
            Toast.makeText(this, R.string.error_mock_not_allowed, Toast.LENGTH_LONG).show()
            openDeveloperOptions()
            return
        }

        val needed = mutableListOf<String>()
        if (!hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (!hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            needed.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        } else {
            startMockingSelected()
        }
    }

    private fun startMockingSelected() {
        val point = selectedPoint ?: return
        FakeGpsService.start(this, point.name, point.latitude, point.longitude)
        binding.tvStatus.text = getString(R.string.status_starting)
    }

    private fun showSavePointDialog(lat: Double, lng: Double) {
        val input = EditText(this).apply {
            hint = getString(R.string.hint_point_name)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_save_point_title)
            .setMessage(String.format("%.6f, %.6f", lat, lng))
            .setView(input)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val name = input.text.toString().trim()
                    .ifEmpty { getString(R.string.unnamed_point) }
                val added = repository.add(name, lat, lng)
                prefs.selectedPointId = added.id
                loadPoints()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun showRenameDialog(point: Point) {
        val input = EditText(this).apply {
            setText(point.name)
            setSelection(point.name.length)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_rename_title)
            .setView(input)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val newName = input.text.toString().trim()
                if (newName.isNotEmpty()) {
                    repository.rename(point.id, newName)
                    loadPoints()
                }
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun confirmDelete(point: Point) {
        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_delete_title)
            .setMessage(getString(R.string.dialog_delete_message, point.name))
            .setPositiveButton(R.string.action_delete) { _, _ ->
                repository.delete(point.id)
                if (selectedPoint?.id == point.id) {
                    prefs.selectedPointId = null
                }
                loadPoints()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    private fun openDeveloperOptions() {
        val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        runCatching { startActivity(intent) }.onFailure {
            Toast.makeText(this, R.string.error_dev_options_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimizations() {
        val pm = getSystemService(PowerManager::class.java)
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, R.string.battery_already_unrestricted, Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:$packageName")
        }
        runCatching { startActivity(intent) }.onFailure {
            Toast.makeText(this, R.string.error_battery_settings_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }
}
