package com.mytool.fakegpsoffice.ui

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.mytool.fakegpsoffice.R
import com.mytool.fakegpsoffice.data.Preferences
import com.mytool.fakegpsoffice.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: Preferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        title = getString(R.string.title_settings)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        prefs = Preferences(this)

        binding.etAccuracy.setText(prefs.accuracyMeters.toString())
        binding.etAltitude.setText(prefs.altitudeMeters.toString())
        binding.etInterval.setText(prefs.intervalSeconds.toString())
        binding.switchJitter.isChecked = prefs.jitterEnabled

        binding.btnSaveSettings.setOnClickListener {
            saveSettings()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun saveSettings() {
        val accuracy = binding.etAccuracy.text.toString().toFloatOrNull()
        val altitude = binding.etAltitude.text.toString().toDoubleOrNull()
        val interval = binding.etInterval.text.toString().toIntOrNull()

        if (accuracy == null || accuracy < 1f || altitude == null || interval == null || interval < 1) {
            Toast.makeText(this, R.string.error_invalid_settings, Toast.LENGTH_SHORT).show()
            return
        }

        prefs.accuracyMeters = accuracy
        prefs.altitudeMeters = altitude
        prefs.intervalSeconds = interval
        prefs.jitterEnabled = binding.switchJitter.isChecked

        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show()
        finish()
    }
}
