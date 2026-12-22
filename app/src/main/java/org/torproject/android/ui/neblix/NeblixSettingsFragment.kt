package org.torproject.android.ui.neblix

import android.os.Bundle
import android.provider.Settings
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.torproject.android.OrbotActivity
import org.torproject.android.R
import org.torproject.android.service.AdBlockListManager
import org.torproject.android.service.OrbotConstants
import org.torproject.android.service.TProxyService
import org.torproject.android.databinding.FragmentNeblixSettingsBinding
import org.torproject.android.ui.more.AboutDialogFragment
import org.torproject.android.util.Prefs
import org.torproject.android.util.sendIntentToService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
        binding.switchUpdates.setOnCheckedChangeListener { _, isChecked ->
            onUpdatesToggled(isChecked)
        }
        binding.switchBlockAds.setOnCheckedChangeListener { _, isChecked ->
            Prefs.blockAds = isChecked
            onAdsSettingChanged()
        }
        binding.btnAdsAllowDomain.setOnClickListener { showAllowDomainDialog() }
        binding.btnAdsReconnect.setOnClickListener {
            requireActivity().sendIntentToService(
                OrbotConstants.ACTION_RESTART_VPN_IF_RUNNING
            )
            binding.btnAdsReconnect.visibility = View.GONE
            binding.tvAdsReconnectHint.visibility = View.GONE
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
        if (::binding.isInitialized) {
            refreshSwitches()
            refreshAdsCard()
            // Weekly list refresh, through Tor when it is running.
            val socksPort = (activity as? OrbotActivity)?.portSocks ?: -1
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                AdBlockListManager.maybeUpdate(requireContext(), socksPort)
            }
        }
    }

    private fun onAdsSettingChanged() {
        refreshAdsCard()
        val tunnelRunning = try {
            TProxyService.TProxyIsRunning()
        } catch (_: Throwable) {
            false
        }
        if (tunnelRunning) {
            binding.tvAdsReconnectHint.visibility = View.VISIBLE
            binding.btnAdsReconnect.visibility = View.VISIBLE
        }
    }

    private fun refreshAdsCard() {
        if (!::binding.isInitialized) return
        binding.switchBlockAds.setOnCheckedChangeListener(null)
        binding.switchBlockAds.isChecked = Prefs.blockAds
        binding.switchUpdates.setOnCheckedChangeListener { _, isChecked ->
            onUpdatesToggled(isChecked)
        }
        binding.switchBlockAds.setOnCheckedChangeListener { _, isChecked ->
            Prefs.blockAds = isChecked
            onAdsSettingChanged()
        }
        binding.tvAdsBlockedToday.text = getString(
            R.string.neblix_ads_blocked_today, AdBlockListManager.blockedToday()
        )
        val date = SimpleDateFormat("d MMM yyyy", Locale("es"))
            .format(Date(AdBlockListManager.listDateMillis()))
        binding.tvAdsListDate.text =
            getString(R.string.neblix_ads_list_date, date)
        val allowed = Prefs.adBlockAllowlist
        if (allowed.isEmpty()) {
            binding.tvAdsAllowed.visibility = View.GONE
        } else {
            binding.tvAdsAllowed.visibility = View.VISIBLE
            binding.tvAdsAllowed.text = getString(
                R.string.neblix_ads_allowed_list, allowed.joinToString(", ")
            )
        }
        val privateDnsMode = try {
            Settings.Global.getString(
                requireContext().contentResolver, "private_dns_mode"
            )
        } catch (_: Throwable) {
            null
        }
        binding.tvAdsPrivateDnsWarning.visibility =
            if (privateDnsMode == "hostname") View.VISIBLE else View.GONE
    }

    private fun showAllowDomainDialog() {
        val input = EditText(requireContext()).apply {
            hint = getString(R.string.neblix_ads_allow_domain_hint)
            setSingleLine(true)
        }
        val builder = AlertDialog.Builder(requireContext())
            .setTitle(R.string.neblix_ads_allow_domain)
            .setMessage(R.string.neblix_ads_allow_domain_msg)
            .setView(input)
            .setPositiveButton(R.string.neblix_ads_add) { _, _ ->
                val domain = input.text.toString().trim().lowercase(Locale.ROOT)
                    .removePrefix("https://").removePrefix("http://")
                    .substringBefore('/').trimEnd('.')
                if (!domain.contains('.') || domain.contains(' ')) {
                    Toast.makeText(
                        requireContext(),
                        R.string.neblix_ads_invalid_domain,
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Prefs.adBlockAllowlist =
                        (Prefs.adBlockAllowlist + domain).distinct()
                    onAdsSettingChanged()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
        if (Prefs.adBlockAllowlist.isNotEmpty()) {
            builder.setNeutralButton(R.string.neblix_ads_remove_all) { _, _ ->
                Prefs.adBlockAllowlist = emptyList()
                onAdsSettingChanged()
            }
        }
        builder.show()
    }

    private fun onUpdatesToggled(isChecked: Boolean) {
        Prefs.notifyUpdates = isChecked
        if (isChecked) {
            org.torproject.android.util.UpdateChecker
                .schedulePeriodicCheck(requireContext())
            val appContext = requireContext().applicationContext
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                org.torproject.android.util.UpdateChecker.checkNow(appContext, force = true)
            }
        } else {
            org.torproject.android.util.UpdateChecker
                .cancelPeriodicCheck(requireContext())
        }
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
        binding.switchUpdates.setOnCheckedChangeListener(null)
        binding.switchUpdates.isChecked = Prefs.notifyUpdates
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
