package org.torproject.android.ui.neblix

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import org.torproject.android.R
import org.torproject.android.databinding.FragmentNeblixSettingsBinding
import org.torproject.android.ui.more.AboutDialogFragment
import org.torproject.android.util.Prefs

/**
 * NeblixVPN settings tab. The switches write the same preference keys the
 * existing settings screen uses: pref_power_user (inverse of VPN mode) and
 * pref_start_boot. Advanced settings and the rest of the original functions
 * stay reachable from here.
 */
class NeblixSettingsFragment : Fragment() {

    private lateinit var binding: FragmentNeblixSettingsBinding

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentNeblixSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Spanish UI: keep the stored locale in Spanish.
        if (!Prefs.defaultLocale.startsWith("es")) {
            Prefs.defaultLocale = "es"
        }

        val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
        fun setPowerUser(powerUser: Boolean) {
            prefs.edit().putBoolean(KEY_POWER_USER, powerUser).apply()
            refreshSwitches()
        }

        binding.switchVpn.setOnCheckedChangeListener { _, isChecked ->
            setPowerUser(!isChecked)
        }
        binding.switchSocks.setOnCheckedChangeListener { _, isChecked ->
            setPowerUser(isChecked)
        }
        binding.switchBoot.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_START_BOOT, isChecked).apply()
        }
        binding.btnAdvancedSettings.setOnClickListener {
            findNavController().navigate(R.id.settingsFragment)
        }
        binding.btnMoreFunctions.setOnClickListener {
            findNavController().navigate(R.id.moreFragment)
        }
        binding.btnAboutFull.setOnClickListener {
            AboutDialogFragment().show(
                requireActivity().supportFragmentManager,
                AboutDialogFragment.TAG
            )
        }

        val versionName = try {
            requireContext().packageManager
                .getPackageInfo(requireContext().packageName, 0).versionName
        } catch (_: Throwable) {
            null
        }
        binding.tvAboutVersion.text = versionName?.let { "NeblixVPN $it" } ?: "NeblixVPN"
        refreshSwitches()
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized) refreshSwitches()
    }

    private fun refreshSwitches() {
        if (!::binding.isInitialized) return
        val powerUser = Prefs.isPowerUserMode
        binding.switchVpn.setOnCheckedChangeListener(null)
        binding.switchSocks.setOnCheckedChangeListener(null)
        binding.switchBoot.setOnCheckedChangeListener(null)
        binding.switchVpn.isChecked = !powerUser
        binding.switchSocks.isChecked = powerUser
        binding.switchBoot.isChecked = Prefs.startOnBoot()
        val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
        binding.switchVpn.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_POWER_USER, !isChecked).apply()
            refreshSwitches()
        }
        binding.switchSocks.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_POWER_USER, isChecked).apply()
            refreshSwitches()
        }
        binding.switchBoot.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_START_BOOT, isChecked).apply()
        }
    }

    companion object {
        private const val KEY_POWER_USER = "pref_power_user"
        private const val KEY_START_BOOT = "pref_start_boot"
    }
}
