package org.torproject.android.ui.neblix

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import org.torproject.android.R
import org.torproject.android.databinding.FragmentBridgesBinding
import org.torproject.android.service.circumvention.Transport
import org.torproject.android.ui.connect.ConfigConnectionBottomSheet
import org.torproject.android.ui.connect.CustomBridgeBottomSheet
import org.torproject.android.util.Prefs

/**
 * NeblixVPN bridges tab. Writes the same preferences the existing connection
 * configuration uses (Prefs.transport / Prefs.smartConnect / Prefs.bridgesList);
 * the bridge engine itself is untouched.
 */
class BridgesFragment : Fragment() {

    private lateinit var binding: FragmentBridgesBinding

    private enum class Option { AUTO, SNOWFLAKE, OBFS4, CUSTOM }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentBridgesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.etCustomBridges.setText(Prefs.bridgesList.joinToString("\n"))

        binding.switchBridges.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                if (!bridgesEnabled()) applyOption(Option.AUTO)
            } else {
                Prefs.transport = Transport.NONE
                Prefs.smartConnect = false
            }
            refreshUi()
        }
        binding.optAuto.setOnClickListener { applyOption(Option.AUTO) }
        binding.optSnowflake.setOnClickListener { applyOption(Option.SNOWFLAKE) }
        binding.optObfs4.setOnClickListener { applyOption(Option.OBFS4) }
        binding.optCustom.setOnClickListener { applyOption(Option.CUSTOM) }
        binding.btnSaveBridges.setOnClickListener { saveCustomBridges() }
        binding.btnMoreBridgeOptions.setOnClickListener {
            ConfigConnectionBottomSheet()
                .show(requireActivity().supportFragmentManager, ConfigConnectionBottomSheet.TAG)
        }
        refreshUi()
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized) refreshUi()
    }

    private fun bridgesEnabled(): Boolean =
        Prefs.smartConnect || Prefs.transport != Transport.NONE

    private fun currentOption(): Option = when {
        Prefs.smartConnect -> Option.AUTO
        Prefs.transport == Transport.SNOWFLAKE ||
            Prefs.transport == Transport.SNOWFLAKE_AMP ||
            Prefs.transport == Transport.SNOWFLAKE_SQS -> Option.SNOWFLAKE
        Prefs.transport == Transport.OBFS4 -> Option.OBFS4
        Prefs.transport == Transport.CUSTOM -> Option.CUSTOM
        // Other existing transports (meek, dnstt, webtunnel) keep working and
        // are shown under the automatic/recommended choice in this simple UI;
        // they remain selectable from "Más opciones de conexión".
        Prefs.transport != Transport.NONE -> Option.AUTO
        else -> Option.AUTO
    }

    private fun applyOption(option: Option) {
        when (option) {
            Option.AUTO -> {
                Prefs.transport = Transport.NONE
                Prefs.smartConnect = true
            }
            Option.SNOWFLAKE -> {
                Prefs.transport = Transport.SNOWFLAKE
                Prefs.smartConnect = false
            }
            Option.OBFS4 -> {
                Prefs.transport = Transport.OBFS4
                Prefs.smartConnect = false
            }
            Option.CUSTOM -> {
                Prefs.transport = Transport.CUSTOM
                Prefs.smartConnect = false
            }
        }
        refreshUi()
    }

    private fun saveCustomBridges() {
        val input = binding.etCustomBridges.text?.toString().orEmpty()
        if (input.isBlank() || !CustomBridgeBottomSheet.isValidBridge(input)) {
            binding.etCustomBridges.error = getString(R.string.invalid_bridge_format)
            return
        }
        binding.etCustomBridges.error = null
        Prefs.bridgesList = CustomBridgeBottomSheet.cleanBridgeLines(input)
        Prefs.transport = Transport.CUSTOM
        Prefs.smartConnect = false
        Toast.makeText(requireContext(), R.string.neblix_bridge_saved, Toast.LENGTH_SHORT).show()
        refreshUi()
    }

    private fun refreshUi() {
        if (!::binding.isInitialized) return
        val enabled = bridgesEnabled()
        if (binding.switchBridges.isChecked != enabled) {
            binding.switchBridges.setOnCheckedChangeListener(null)
            binding.switchBridges.isChecked = enabled
            binding.switchBridges.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    if (!bridgesEnabled()) applyOption(Option.AUTO)
                } else {
                    Prefs.transport = Transport.NONE
                    Prefs.smartConnect = false
                }
                refreshUi()
            }
        }
        binding.tvBridgesState.text =
            getString(if (enabled) R.string.neblix_on else R.string.neblix_off)
        binding.bridgeOptions.visibility = if (enabled) View.VISIBLE else View.GONE
        val current = currentOption()
        markOption(binding.optAuto, enabled && current == Option.AUTO)
        markOption(binding.optSnowflake, enabled && current == Option.SNOWFLAKE)
        markOption(binding.optObfs4, enabled && current == Option.OBFS4)
        markOption(binding.optCustom, enabled && current == Option.CUSTOM)
        binding.customBridgesBox.visibility =
            if (enabled && current == Option.CUSTOM) View.VISIBLE else View.GONE
    }

    private fun markOption(view: TextView, selected: Boolean) {
        view.setBackgroundResource(
            if (selected) R.drawable.neblix_option_selected else R.drawable.neblix_option
        )
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(
            if (selected) R.drawable.neblix_radio_on else R.drawable.neblix_radio_off, 0, 0, 0
        )
        view.setTypeface(
            null,
            if (selected) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL
        )
    }
}
