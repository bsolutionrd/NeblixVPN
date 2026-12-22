package org.torproject.android.ui.connect

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.torproject.android.OrbotActivity
import org.torproject.android.R
import org.torproject.android.Regionalization
import org.torproject.android.databinding.FragmentConnectBinding
import org.torproject.android.service.OrbotConstants
import org.torproject.android.service.OrbotService
import org.torproject.android.service.vpn.VpnServicePrepareWrapper
import org.torproject.android.util.NetworkUtils
import org.torproject.android.util.Prefs
import org.torproject.android.util.sendIntentToService
import org.torproject.jni.TorService
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.util.Locale

/**
 * NeblixVPN home screen. Visual layer only: starting/stopping still goes through
 * the existing OrbotService intents and VPN preparation flow.
 */
class ConnectFragment : Fragment(), ExitNodeBottomSheet.ExitNodeSelectedCallback {

    lateinit var binding: FragmentConnectBinding
    val viewModel: ConnectViewModel by activityViewModels()

    private var lastState: String? = null
    private var exitInfoRequestedForState: String? = null

    private val startTorVpnResultLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == AppCompatActivity.RESULT_OK) {
                startTorConnection()
            } else {
                displayVpnStartError(getString(R.string.unable_to_start_unknown_reason_error_msg))
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentConnectBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnConnect.setOnClickListener {
            when (viewModel.uiState.value) {
                is ConnectUiState.On, is ConnectUiState.Starting -> stopTorAndVpn()
                else -> {
                    if (Prefs.outboundProxy.second != null) {
                        Toast.makeText(
                            activity,
                            getString(R.string.invalid_outbound_proxy_config),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    attemptToStartTor()
                }
            }
        }
        val openPicker = View.OnClickListener {
            ExitNodeBottomSheet().show(
                requireActivity().supportFragmentManager,
                "ExitNodeBottomSheet"
            )
        }
        binding.locRow.setOnClickListener(openPicker)
        binding.btnChangeLocationOn.setOnClickListener(openPicker)
        updateLocationLabel()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    when (state) {
                        is ConnectUiState.NoInternet -> doLayoutNoInternet()
                        is ConnectUiState.Off -> doLayoutOff()
                        is ConnectUiState.Starting -> doLayoutStarting()
                        is ConnectUiState.On -> {
                            lastState = TorService.ACTION_START
                            doLayoutOn()
                        }
                        is ConnectUiState.Stopping -> doLayoutConnecting()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updatePrivateDnsLabel()
        updateLocationLabel()
        refreshUpdateBanner()
        // Check for a new NeblixVPN version in the background (throttled
        // inside UpdateChecker); never blocks the UI.
        val appContext = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                org.torproject.android.util.UpdateChecker.checkNow(appContext)
            }
            if (::binding.isInitialized) refreshUpdateBanner()
        }
    }

    private fun refreshUpdateBanner() {
        if (!::binding.isInitialized) return
        val update = org.torproject.android.util.UpdateChecker.storedUpdate()
        if (update == null) {
            binding.tvUpdateBanner.visibility = View.GONE
            return
        }
        binding.tvUpdateBanner.apply {
            visibility = View.VISIBLE
            text = getString(R.string.neblix_update_banner, update.version)
            setOnClickListener {
                try {
                    startActivity(
                        Intent(Intent.ACTION_VIEW, android.net.Uri.parse(update.downloadUrl))
                    )
                } catch (_: Throwable) {
                }
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun updatePrivateDnsLabel() {
        if (!::binding.isInitialized) return
        when (val privateDns = NetworkUtils.PrivateDns.getPrivateDnsConfiguration(requireContext())) {
            is NetworkUtils.PrivateDns.Off, NetworkUtils.PrivateDns.Opportunistic ->
                binding.tvPrivateDnsStatus.visibility = View.GONE
            is NetworkUtils.PrivateDns.Strict -> {
                binding.tvPrivateDnsStatus.apply {
                    paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
                    visibility = View.VISIBLE
                    text = "${getString(R.string.private_dns_strict)}\n${privateDns.hostname}"
                    setOnClickListener {
                        AlertDialog.Builder(requireContext(), R.style.OrbotDialogTheme)
                            .setTitle(R.string.private_dns)
                            .setIcon(R.drawable.ic_stat_notifyerr)
                            .setMessage(R.string.private_dns_explanation)
                            .setPositiveButton(android.R.string.ok, null)
                            .show()
                    }
                }
            }
        }
    }

    fun stopTorAndVpn() {
        doLayoutOff()
        setState(TorService.ACTION_STOP)
    }

    private fun attemptToStartTorPowerUserMode(): Boolean {
        val alarmManager =
            requireContext().getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            PowerUserForegroundPermDialog().createTransactionAndShow(requireActivity())
            return false
        }
        if (PowerUserBatteryOptimizations.shouldShowDialog(requireActivity())) {
            PowerUserBatteryOptimizations().show(
                requireActivity().supportFragmentManager,
                PowerUserBatteryOptimizations.TAG
            )
        }
        startTorConnection()
        return true
    }

    private fun startTorConnection() = setState(TorService.ACTION_START)

    fun attemptToStartTor() {
        Prefs.putUseVpn(!Prefs.isPowerUserMode)
        if (Prefs.isPowerUserMode) {
            attemptToStartTorPowerUserMode()
        } else {
            when (val vpnPrepareState =
                VpnServicePrepareWrapper.orbotVpnServicePreparedState(requireContext())) {
                is VpnServicePrepareWrapper.Result.Prepared -> startTorConnection()
                is VpnServicePrepareWrapper.Result.CantPrepare ->
                    displayVpnStartError(vpnPrepareState.errorMsg)
                is VpnServicePrepareWrapper.Result.ShouldAttempt ->
                    startTorVpnResultLauncher.launch(vpnPrepareState.prepareIntent)
            }
        }
    }

    private fun displayVpnStartError(msg: String) {
        VpnAlwaysOnDialog.newInstance(msg).show(
            requireActivity().supportFragmentManager,
            VpnAlwaysOnDialog.TAG
        )
    }

    @Synchronized
    fun setState(newState: String) {
        if (lastState != newState) {
            requireContext().sendIntentToService(newState)
            lastState = newState
        }
    }

    /** Kept for existing callers; now refreshes the location row. */
    fun refreshMenuList(context: Context) {
        if (::binding.isInitialized) updateLocationLabel()
    }

    private fun selectedExitCode(): String =
        Prefs.exitNodes?.removePrefix("{")?.removeSuffix("}")?.trim().orEmpty()

    private fun exitCountryLabel(): String {
        val code = selectedExitCode()
        if (code.isEmpty()) return getString(R.string.neblix_auto_best_route)
        val name = try {
            Regionalization.getLocalizedNameForCountryCode(code.uppercase(Locale.ROOT))
        } catch (_: Throwable) {
            code.uppercase(Locale.ROOT)
        }
        return name
    }

    private fun updateLocationLabel() {
        if (!::binding.isInitialized) return
        binding.tvLocation.text = exitCountryLabel()
        binding.tvExitCountry.text =
            if (selectedExitCode().isEmpty()) getString(R.string.neblix_auto_short)
            else exitCountryLabel()
    }

    private fun setConnectButton(on: Boolean, connecting: Boolean) {
        binding.btnConnect.text = when {
            connecting -> getString(R.string.neblix_connecting)
            on -> getString(R.string.neblix_disconnect)
            else -> getString(R.string.neblix_connect)
        }
        binding.btnConnect.setBackgroundResource(
            when {
                on -> R.drawable.neblix_circle_on
                connecting -> R.drawable.neblix_circle_connecting
                else -> R.drawable.neblix_circle_off
            }
        )
        binding.btnConnect.iconTint = ContextCompat.getColorStateList(
            requireContext(),
            if (on) R.color.neblix_bg else R.color.neblix_accent
        )
        binding.btnConnect.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (on) R.color.neblix_bg else R.color.neblix_text
            )
        )
        binding.statusPill.setBackgroundResource(
            if (on) R.drawable.neblix_pill_on else R.drawable.neblix_pill
        )
        binding.statusDot.setBackgroundResource(
            when {
                on -> R.drawable.neblix_dot_on
                connecting -> R.drawable.neblix_dot_connecting
                else -> R.drawable.neblix_dot_off
            }
        )
        binding.tvTitle.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (on) R.color.neblix_accent else R.color.neblix_text
            )
        )
        binding.cardExit.visibility = if (on) View.VISIBLE else View.GONE
        binding.offStack.visibility = if (on) View.GONE else View.VISIBLE
    }

    private fun doLayoutNoInternet() {
        binding.tvTitle.text = getString(R.string.neblix_no_internet)
        binding.tvSubtitle.text = getString(R.string.neblix_sub_no_internet)
        setConnectButton(on = false, connecting = false)
        updateLocationLabel()
    }

    fun doLayoutOn(context: Context = requireContext()) {
        if (Prefs.smartConnect) Prefs.smartConnect = false
        binding.tvTitle.text = context.getString(R.string.neblix_connected)
        binding.tvSubtitle.text = context.getString(R.string.neblix_sub_connected)
        setConnectButton(on = true, connecting = false)
        updateLocationLabel()
        requestExitInfo()
    }

    private fun doLayoutOff() {
        if (!::binding.isInitialized) return
        exitInfoRequestedForState = null
        binding.tvTitle.text = getString(R.string.neblix_disconnected)
        binding.tvSubtitle.text = getString(R.string.neblix_sub_disconnected)
        setConnectButton(on = false, connecting = false)
        updateLocationLabel()
    }

    private fun doLayoutConnecting() {
        binding.tvTitle.text = getString(R.string.neblix_connecting)
        binding.tvSubtitle.text = getString(R.string.neblix_sub_connecting)
        setConnectButton(on = false, connecting = true)
    }

    private fun doLayoutStarting() {
        doLayoutConnecting()
    }

    /**
     * Reads the exit IP through the local SOCKS proxy so the value shown is the
     * routed one, never the device's direct IP. If the proxy port is unknown
     * or the request fails, the card says so instead of guessing.
     */
    private fun requestExitInfo() {
        val key = selectedExitCode() + "|" + (activity as? OrbotActivity)?.portSocks
        if (exitInfoRequestedForState == key) return
        exitInfoRequestedForState = key
        binding.tvExitIp.text = getString(R.string.neblix_ip_loading)
        val socksPort = (activity as? OrbotActivity)?.portSocks ?: -1
        viewLifecycleOwner.lifecycleScope.launch {
            val ip = withContext(Dispatchers.IO) { fetchExitIp(socksPort) }
            if (!::binding.isInitialized) return@launch
            binding.tvExitIp.text = ip ?: getString(R.string.neblix_ip_unavailable)
            if (ip != null && selectedExitCode().isEmpty()) {
                val country = withContext(Dispatchers.IO) { fetchCountryForIp(ip, socksPort) }
                if (::binding.isInitialized && !country.isNullOrBlank()) {
                    binding.tvExitCountry.text = country
                }
            }
        }
    }

    private fun socksProxy(port: Int): Proxy? {
        val effective = when {
            port > 0 -> port
            else -> Prefs.proxySocksPort?.toIntOrNull() ?: -1
        }
        if (effective <= 0) return null
        return Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", effective))
    }

    private fun fetchExitIp(socksPort: Int): String? {
        val proxy = socksProxy(socksPort) ?: return null
        return try {
            val conn = URL("https://check.torproject.org/api/ip")
                .openConnection(proxy) as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            Regex(""""IP"\s*:\s*"([^"]+)"""").find(body)?.groupValues?.get(1)
        } catch (_: Throwable) {
            null
        }
    }

    private fun fetchCountryForIp(ip: String, socksPort: Int): String? {
        val proxy = socksProxy(socksPort) ?: return null
        return try {
            val conn = URL("https://ipapi.co/$ip/country_name/")
                .openConnection(proxy) as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 15000
            conn.inputStream.bufferedReader().use { it.readText() }.trim()
                .takeIf { it.isNotEmpty() && it.length < 80 }
        } catch (_: Throwable) {
            null
        }
    }

    override fun onExitNodeSelected(countryCode: String) {
        // Empty code means automatic: clear the stored exit preference.
        Prefs.exitNodes = if (countryCode.isEmpty()) "" else "{$countryCode}"
        requireContext().sendIntentToService(
            Intent(requireActivity(), OrbotService::class.java)
                .setAction(OrbotConstants.CMD_SET_EXIT).putExtra("exit", countryCode)
        )
        exitInfoRequestedForState = null
        updateLocationLabel()
        if (viewModel.uiState.value is ConnectUiState.On) requestExitInfo()
    }
}
