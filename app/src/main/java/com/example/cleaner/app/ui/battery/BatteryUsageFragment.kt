package com.example.cleaner.app.ui.battery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.cleaner.app.databinding.FragmentBatteryUsageBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BatteryUsageFragment : Fragment() {

    private var _binding: FragmentBatteryUsageBinding? = null
    private val binding get() = _binding!!

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateBatteryInfo()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBatteryUsageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        updateBatteryInfo()
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        requireContext().registerReceiver(batteryReceiver, filter)
    }

    override fun onPause() {
        super.onPause()
        try {
            requireContext().unregisterReceiver(batteryReceiver)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun updateBatteryInfo() {
        val batteryIntent = requireContext().registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

        if (batteryIntent != null) {
            val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val percentage = (level * 100.0 / scale).toInt()

            val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val statusText = getBatteryStatus(status)

            val health = batteryIntent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)
            val healthText = getBatteryHealth(health)

            val plugged = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
            val pluggedText = getPluggedType(plugged)

            val voltage = batteryIntent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
            val temperature = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) / 10.0

            val technology = batteryIntent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Unknown"

            updateUI(
                percentage = percentage,
                status = statusText,
                health = healthText,
                plugged = pluggedText,
                voltage = voltage,
                temperature = temperature,
                technology = technology
            )
        }
    }

    private fun getBatteryStatus(status: Int): String {
        return when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            else -> "Unknown"
        }
    }

    private fun getBatteryHealth(health: Int): String {
        return when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
            else -> "Unknown"
        }
    }

    private fun getPluggedType(plugged: Int): String {
        return when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Charger"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Not Plugged"
        }
    }

    private fun updateUI(
        percentage: Int,
        status: String,
        health: String,
        plugged: String,
        voltage: Int,
        temperature: Double,
        technology: String
    ) {
        binding.progressBar.progress = percentage
        binding.tvPercentage.text = "$percentage%"
        binding.tvStatus.text = status
        binding.tvHealth.text = health
        binding.tvPlugged.text = plugged
        binding.tvVoltage.text = if (voltage > 0) "${voltage / 1000.0}V" else "N/A"
        binding.tvTemperature.text = String.format("%.1f°C", temperature)
        binding.tvTechnology.text = technology

        // Battery tips based on percentage
        val tip = when {
            percentage < 15 -> "⚠️ Low battery! Please charge your device."
            percentage < 30 -> "Battery is running low. Consider charging soon."
            percentage > 90 -> "Battery is fully charged! Unplug to preserve battery life."
            temperature > 45 -> "⚠️ Device is overheating! Close unused apps."
            else -> "Battery is healthy. ✓"
        }
        binding.tvTip.text = tip
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}