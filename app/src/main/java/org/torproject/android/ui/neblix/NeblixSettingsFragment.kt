package org.torproject.android.ui.neblix

import android.os.Bundle
import android.provider.Settings
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONArray
import org.json.JSONObject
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

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                requireContext().contentResolver.openOutputStream(uri)?.use {
                    it.write(buildSettingsJson().toString(2).toByteArray())
                }
                Toast.makeText(
                    requireContext(), R.string.neblix_backup_exported,
                    Toast.LENGTH_SHORT
                ).show()
            } catch (_: Throwable) {
                Toast.makeText(
                    requireContext(), R.string.neblix_backup_invalid,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) importSettings(uri)
    }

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
        binding.switchShowNotification.setOnCheckedChangeListener { _, isChecked ->
            onShowNotificationToggled(isChecked)
        }
        binding.switchBlockAds.setOnCheckedChangeListener { _, isChecked ->
            Prefs.blockAds = isChecked
            onAdsSettingChanged()
        }
        binding.switchPublicWifi.setOnCheckedChangeListener { _, isChecked ->
            Prefs.publicWifiOnly = isChecked
            if (isChecked) {
                org.torproject.android.service.NeblixPublicWifi
                    .evaluate(requireContext())
            } else {
                Prefs.publicWifiAutoStarted = false
            }
        }
        binding.switchBlockStrong.setOnCheckedChangeListener { _, isChecked ->
            onStrongToggled(isChecked)
        }
        binding.btnThemeDark.setOnClickListener {
            onThemeChosen(org.torproject.android.util.NeblixTheme.DARK)
        }
        binding.btnThemeLight.setOnClickListener {
            onThemeChosen(org.torproject.android.util.NeblixTheme.LIGHT)
        }
        binding.btnThemeGlass.setOnClickListener {
            onThemeChosen(org.torproject.android.util.NeblixTheme.GLASS)
        }
        refreshThemeButtons()
        binding.btnExportSettings.setOnClickListener {
            exportLauncher.launch("neblixvpn-ajustes.json")
        }
        binding.btnImportSettings.setOnClickListener {
            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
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
        binding.switchBlockStrong.setOnCheckedChangeListener(null)
        binding.switchBlockStrong.isChecked = Prefs.blockAdsStrong
        binding.switchBlockStrong.setOnCheckedChangeListener { _, isChecked ->
            onStrongToggled(isChecked)
        }
        val history = AdBlockListManager.blockedHistoryToday()
        binding.tvAdsHistory.text = if (history.isEmpty()) {
            getString(R.string.neblix_ads_history_empty)
        } else {
            history.take(20).joinToString("\n") { "${it.first} · ${it.second}" }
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

    private fun onStrongToggled(isChecked: Boolean) {
        Prefs.blockAdsStrong = isChecked
        if (!isChecked) {
            onAdsSettingChanged()
            return
        }
        if (AdBlockListManager.strongListReady(requireContext())) {
            Toast.makeText(
                requireContext(), R.string.neblix_ads_strong_ready,
                Toast.LENGTH_SHORT
            ).show()
            onAdsSettingChanged()
            return
        }
        Toast.makeText(
            requireContext(), R.string.neblix_ads_strong_downloading,
            Toast.LENGTH_SHORT
        ).show()
        val socksPort = (activity as? OrbotActivity)?.portSocks ?: -1
        val appContext = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val ok = kotlinx.coroutines.withContext(Dispatchers.IO) {
                AdBlockListManager.downloadStrongList(appContext, socksPort)
            }
            if (!::binding.isInitialized) return@launch
            Toast.makeText(
                requireContext(),
                if (ok) R.string.neblix_ads_strong_ready
                else R.string.neblix_ads_strong_fail,
                Toast.LENGTH_LONG
            ).show()
            if (!ok) {
                Prefs.blockAdsStrong = false
                refreshAdsCard()
            } else {
                onAdsSettingChanged()
            }
        }
    }

    /** NeblixVPN settings only: no secrets, no keys, no credentials. */
    private fun buildSettingsJson(): JSONObject {
        val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
        return JSONObject().apply {
            put("app", "NeblixVPN")
            put("version", 1)
            put("blockAds", Prefs.blockAds)
            put("blockAdsStrong", Prefs.blockAdsStrong)
            put("allowlist", JSONArray(Prefs.adBlockAllowlist))
            put("notifyUpdates", Prefs.notifyUpdates)
            put("showNotification", Prefs.showNotification)
            put("theme", Prefs.neblixTheme)
            put("publicWifiOnly", Prefs.publicWifiOnly)
            put("exitNodes", Prefs.exitNodes ?: "")
            put("favoriteExit", Prefs.favoriteExit)
            put("recentExits", JSONArray(Prefs.recentExits))
            put("startOnBoot", prefs.getBoolean(KEY_START_BOOT, true))
            put("powerUser", prefs.getBoolean(KEY_POWER_USER, false))
        }
    }

    private fun importSettings(uri: android.net.Uri) {
        try {
            val text = requireContext().contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }
                ?: throw IllegalArgumentException("empty")
            val json = JSONObject(text)
            require(json.optString("app") == "NeblixVPN") { "not neblix" }
            require(json.optInt("version", 0) in 1..1) { "bad version" }
            fun bool(key: String, fallback: Boolean): Boolean =
                if (json.has(key)) json.getBoolean(key) else fallback
            fun strings(key: String): List<String> {
                val arr = json.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).map { arr.getString(it) }
                    .filter { it.isNotBlank() }
            }
            Prefs.blockAds = bool("blockAds", Prefs.blockAds)
            Prefs.blockAdsStrong = bool("blockAdsStrong", Prefs.blockAdsStrong)
            Prefs.adBlockAllowlist = strings("allowlist")
                .filter { it.contains('.') && !it.contains(' ') }
            Prefs.notifyUpdates = bool("notifyUpdates", Prefs.notifyUpdates)
            Prefs.showNotification = bool("showNotification", Prefs.showNotification)
            onShowNotificationToggled(Prefs.showNotification)
            Prefs.publicWifiOnly = bool("publicWifiOnly", Prefs.publicWifiOnly)
            val importedTheme = json.optString("theme", "")
            val themeChanged = importedTheme in
                org.torproject.android.util.NeblixTheme.all &&
                importedTheme != Prefs.neblixTheme
            if (themeChanged) Prefs.neblixTheme = importedTheme
            val exit = json.optString("exitNodes", "")
            require(exit.isEmpty() || exit.matches(Regex("\\{[a-zA-Z]{2}\\}"))) {
                "bad exit"
            }
            Prefs.exitNodes = exit
            Prefs.favoriteExit = json.optString("favoriteExit", "")
                .takeIf { it.matches(Regex("[a-zA-Z]{2}")) } ?: ""
            Prefs.recentExits = strings("recentExits")
                .filter { it.matches(Regex("[a-zA-Z]{2}")) }.take(5)
            val prefs = PreferenceManager
                .getDefaultSharedPreferences(requireContext())
            prefs.edit()
                .putBoolean(KEY_START_BOOT, bool("startOnBoot", true))
                .putBoolean(KEY_POWER_USER, bool("powerUser", false))
                .apply()
            refreshSwitches()
            refreshAdsCard()
            refreshThemeButtons()
            Toast.makeText(
                requireContext(), R.string.neblix_backup_imported,
                Toast.LENGTH_LONG
            ).show()
            if (themeChanged) {
                org.torproject.android.ui.neblix.NeblixWidgetProvider
                    .refreshAll(requireContext())
                requireActivity().recreate()
            }
        } catch (_: Throwable) {
            Toast.makeText(
                requireContext(), R.string.neblix_backup_invalid,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun refreshThemeButtons() {
        if (!::binding.isInitialized) return
        val current = org.torproject.android.util.NeblixTheme.current()
        val onAccent = org.torproject.android.util.NeblixTheme
            .color(requireContext(), R.attr.neblixOnAccent)
        val muted = org.torproject.android.util.NeblixTheme
            .color(requireContext(), R.attr.neblixTextSecondary)
        listOf(
            binding.btnThemeDark to org.torproject.android.util.NeblixTheme.DARK,
            binding.btnThemeLight to org.torproject.android.util.NeblixTheme.LIGHT,
            binding.btnThemeGlass to org.torproject.android.util.NeblixTheme.GLASS
        ).forEach { (button, theme) ->
            val selected = theme == current
            button.setBackgroundResource(
                if (selected) R.drawable.neblix_seg_active
                else R.drawable.neblix_seg_inactive
            )
            button.setTextColor(if (selected) onAccent else muted)
        }
    }

    private fun onThemeChosen(theme: String) {
        if (theme == org.torproject.android.util.NeblixTheme.current()) return
        Prefs.neblixTheme = theme
        org.torproject.android.ui.neblix.NeblixWidgetProvider
            .refreshAll(requireContext())
        // Recreate only the UI; the Tor/VPN service keeps running.
        requireActivity().recreate()
    }

    private fun onShowNotificationToggled(isChecked: Boolean) {
        Prefs.showNotification = isChecked
        // Apply right away: the service re-shows or removes its
        // permanent notification according to the new preference.
        requireActivity().sendIntentToService(
            org.torproject.android.service.OrbotService
                .ACTION_NEBLIX_REFRESH_NOTIFICATION
        )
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
        binding.switchUpdates.setOnCheckedChangeListener { _, isChecked ->
            onUpdatesToggled(isChecked)
        }
        binding.switchShowNotification.setOnCheckedChangeListener(null)
        binding.switchShowNotification.isChecked = Prefs.showNotification
        binding.switchShowNotification.setOnCheckedChangeListener { _, isChecked ->
            onShowNotificationToggled(isChecked)
        }
        binding.switchPublicWifi.setOnCheckedChangeListener(null)
        binding.switchPublicWifi.isChecked = Prefs.publicWifiOnly
        binding.switchPublicWifi.setOnCheckedChangeListener { _, isChecked ->
            Prefs.publicWifiOnly = isChecked
            if (isChecked) {
                org.torproject.android.service.NeblixPublicWifi
                    .evaluate(requireContext())
            } else {
                Prefs.publicWifiAutoStarted = false
            }
        }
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
