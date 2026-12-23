package org.torproject.android

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.WindowInsetsController
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.navigation.findNavController
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.scottyab.rootbeer.RootBeer
import org.torproject.android.service.OrbotConstants
import org.torproject.android.service.OrbotService
import org.torproject.android.ui.connect.ConnectUiState
import org.torproject.android.ui.connect.ConnectViewModel
import org.torproject.android.ui.connect.RequestPostNotificationPermission
import org.torproject.android.ui.core.BaseActivity
import org.torproject.android.ui.core.DeviceAuthenticationPrompt
import org.torproject.android.ui.kindness.SnowflakeProxyService
import org.torproject.android.util.Prefs
import org.torproject.android.util.sendIntentToService
import org.torproject.android.util.showToast
import org.torproject.jni.TorService

class OrbotActivity : BaseActivity() {

    private lateinit var navController: NavController
    private lateinit var bottomNavigationView: BottomNavigationView

    private var lastNavMenuIndex = -1

    var portSocks: Int = PORT_NOT_SET_VALUE
    var portHttp: Int = PORT_NOT_SET_VALUE

    // used to hide UI while password isn't obtained
    private var rootLayout: View? = null

    internal val connectViewModel: ConnectViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Dark icons on the status bar only in the Claro theme.
        val lightBars =
            org.torproject.android.util.NeblixTheme.isLight()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.setSystemBarsAppearance(
                if (lightBars) {
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                } else {
                    0
                },
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            )

        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                if (lightBars) {
                    window.decorView.systemUiVisibility or
                        View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                } else {
                    window.decorView.systemUiVisibility and
                        View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
                }
        }

        // programmatically set title to "Orbot" since camo mode will overwrite it here from manifest
        title = getString(R.string.app_name)
        savedInstanceState?.let {
            portSocks = it.getInt(BUNDLE_KEY_SOCKS, PORT_NOT_SET_VALUE)
            portHttp = it.getInt(BUNDLE_KEY_HTTP, PORT_NOT_SET_VALUE)
        }
        try {
            createOrbot()
            maybeOpenUpdateFlow(intent)

        } catch (e: Throwable) {
            // Throwable, not just RuntimeException: a class-loading or
            // native Error during inflation must not close the app
            // silently on the splash either.
            Log.e(TAG, "createOrbot failed", e)
            // NeblixVPN: never close silently on the splash. Record the
            // error and show it so it can be copied/shared for diagnosis.
            org.torproject.android.util.StartupErrorLog.record(
                applicationContext, "OrbotActivity.createOrbot", e
            )
            intent = null
            showStartupError(e)
        }
    }

    private fun showStartupError(error: Throwable) {
        try {
            val detail = org.torproject.android.util.StartupErrorLog
                .read(applicationContext) ?: error.toString()
            val text = android.widget.TextView(this).apply {
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 13f
                setPadding(48, 48, 48, 48)
                setTextIsSelectable(true)
                this.text = "NeblixVPN no pudo abrir.\n\n" +
                    "Toca Compartir y envía este error para corregirlo.\n\n" + detail
            }
            val share = android.widget.Button(this).apply {
                this.text = "Compartir error"
                setOnClickListener {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, detail)
                    }
                    startActivity(Intent.createChooser(send, "Compartir error"))
                }
            }
            val close = android.widget.Button(this).apply {
                this.text = "Cerrar"
                setOnClickListener { finish() }
            }
            val layout = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                setBackgroundColor(0xFF0B1220.toInt())
                addView(share)
                addView(close)
                addView(
                    android.widget.ScrollView(this@OrbotActivity).apply { addView(text) }
                )
            }
            setContentView(layout)
        } catch (_: Throwable) {
            finish()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        maybeOpenUpdateFlow(intent)
    }

    /** Update notification tap: open the in-app update flow. */
    private fun maybeOpenUpdateFlow(intent: Intent?) {
        if (intent?.getBooleanExtra(
                org.torproject.android.util.UpdateChecker.EXTRA_OPEN_UPDATE, false
            ) != true
        ) return
        intent.removeExtra(
            org.torproject.android.util.UpdateChecker.EXTRA_OPEN_UPDATE
        )
        window.decorView.post {
            if (isFinishing || isDestroyed) return@post
            org.torproject.android.util.Prefs.setContext(applicationContext)
            val update = org.torproject.android.util.UpdateChecker.storedUpdate()
            if (update != null) {
                org.torproject.android.util.UpdateInstaller.show(this, update)
            } else {
                // Notification tapped but nothing stored (data cleared
                // or first check): fetch now, then open the flow.
                Thread {
                    val fresh = try {
                        org.torproject.android.util.UpdateChecker
                            .checkNow(applicationContext, force = true)
                    } catch (_: Throwable) {
                        null
                    }
                    if (fresh != null) {
                        runOnUiThread {
                            if (!isFinishing && !isDestroyed) {
                                org.torproject.android.util.UpdateInstaller
                                    .show(this, fresh)
                            }
                        }
                    }
                }.start()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.apply {
            putInt(BUNDLE_KEY_SOCKS, portSocks)
            putInt(BUNDLE_KEY_HTTP, portHttp)
        }
    }

    private fun createOrbot() {
        setContentView(R.layout.activity_orbot)
        rootLayout = findViewById(R.id.rootLayout)
        org.torproject.android.util.NeblixTheme
            .applyGlassBlur(findViewById(R.id.glassBackground))
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.nav_fragment)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        navController = findNavController(R.id.nav_fragment)
        bottomNavigationView = findViewById(R.id.bottom_navigation)
        bottomNavigationView.setupWithNavController(navController)
        // Tab colors follow the theme (accent when active, muted else).
        val tabColors = android.content.res.ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf()
            ),
            intArrayOf(
                org.torproject.android.util.NeblixTheme
                    .color(this, R.attr.neblixAccent),
                org.torproject.android.util.NeblixTheme
                    .color(this, R.attr.neblixTextSecondary)
            )
        )
        bottomNavigationView.itemIconTintList = tabColors
        bottomNavigationView.itemTextColor = tabColors

        val bottomNavigationContainer = findViewById<View>(R.id.bottomNavContainer)
        // NeblixVPN: keep the 5 tabs above Android's gesture/navigation
        // bar instead of colliding with it.
        // Fixed extra space under the labels: on phones without
        // edge-to-edge the navigation inset arrives as 0 and the gesture
        // pill still overlaps the tab labels (seen on the user's S25+),
        // so the inset alone is not enough.
        val menuBottomExtraPx = (24 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(bottomNavigationContainer) { v, insets ->
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.setPadding(navBars.left, 0, navBars.right, navBars.bottom + menuBottomExtraPx)
            insets
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            if (destination.id in setOf(
                    R.id.connectFragment, R.id.appManager, R.id.bridgesFragment,
                    R.id.logFragment, R.id.neblixSettingsFragment
                )
            ) {
                bottomNavigationContainer.visibility = View.VISIBLE
            } else {
                bottomNavigationContainer.visibility = View.GONE
            }
        }

        val navOptionsLeftToRight = NavOptions.Builder()
            .setEnterAnim(R.anim.slide_in_right)
            .setExitAnim(R.anim.slide_out_left)
            .setPopEnterAnim(R.anim.slide_in_right)
            .setPopExitAnim(R.anim.slide_out_left)
            .build()

        val navOptionsRightToLeft = NavOptions.Builder()
            .setEnterAnim(R.anim.slide_in_left)
            .setExitAnim(R.anim.slide_out_right)
            .setPopEnterAnim(R.anim.slide_in_left)
            .setPopExitAnim(R.anim.slide_out_right)
            .build()

        bottomNavigationView.setOnItemSelectedListener { item ->
            val navOptions = if ((navController.currentDestination?.id ?: 0) < item.itemId) {
                navOptionsLeftToRight
            } else {
                navOptionsRightToLeft
            }

            if (lastNavMenuIndex != item.itemId) {
                when (item.itemId) {
                    R.id.connectFragment, R.id.appManager, R.id.bridgesFragment,
                    R.id.logFragment, R.id.neblixSettingsFragment ->
                        navController.navigate(item.itemId, null, navOptions)
                }
            }
            lastNavMenuIndex = item.itemId
            true
        }

        val filter = IntentFilter().apply {
            addAction(OrbotConstants.LOCAL_ACTION_STATUS)
            addAction(OrbotConstants.LOCAL_ACTION_LOG)
            addAction(OrbotConstants.LOCAL_ACTION_PORTS)
        }

        ContextCompat.registerReceiver(
            this, orbotServiceBroadcastReceiver, filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        // NeblixVPN: nothing heavy or blocking before the first frame.
        // The permission prompt and the root check wait until the UI is
        // drawn, so a slow check can never leave the app on the splash.
        window.decorView.post {
            if (isFinishing || isDestroyed) return@post
            requestNotificationPermission()
            Thread {
                if (!rootDetectionShown && Prefs.detectRoot() && RootBeer(this).isRooted) {
                    rootDetectionShown = true
                    runOnUiThread {
                        applicationContext.showToast(getString(R.string.root_warning))
                    }
                }
            }.start()
        }

        onBackPressedDispatcher.addCallback(this) {
            navController.currentBackStackEntry?.let {
                when (it.destination.id) {
                    R.id.connectFragment -> finish()
                    R.id.appManager, R.id.bridgesFragment, R.id.logFragment,
                    R.id.neblixSettingsFragment -> {
                        bottomNavigationView.selectedItemId = R.id.connectFragment
                    }

                    else -> navController.popBackStack()
                }
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean = navController.navigateUp()

    private fun requestNotificationPermission() {
        // automatically granted on Android 12 and lower
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
            return
        val checkPostNotificationPerm =
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
        when (checkPostNotificationPerm) {
            PackageManager.PERMISSION_GRANTED -> {
                Log.d(TAG, "Granted ${Manifest.permission.POST_NOTIFICATIONS}")
            }

            else -> {
                Log.d(TAG, "Prompting For ${Manifest.permission.POST_NOTIFICATIONS}")
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Register the permissions callback, which handles the user's response to the
    // system permissions dialog.
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            Log.d(TAG, "User just granted ${Manifest.permission.POST_NOTIFICATIONS}")
        } else {
            Log.d(TAG, "Notification denied")
            RequestPostNotificationPermission().show(
                supportFragmentManager, RequestPostNotificationPermission.TAG
            )
        }
    }

    override fun onStart() {
        super.onStart()
        promptDeviceAuthenticationIfRequired()
    }

    override fun onResume() {
        super.onResume()

        /**
         * When OrbotService gets SIGNAL_ACTIVE it:
         * 1. Checks if the control port is open & tor is connected:
         *   1a. If true, sends tor the "ACTIVE" signal over the control port
         * 2. OrbotService replies back to OrbotActivity with its status, regardless of step 1
         */
        // NeblixVPN: starting the foreground service (geoip install, VPN
        // manager setup) must not block the first frame either.
        window.decorView.post {
            if (!isFinishing && !isDestroyed) {
                sendIntentToService(OrbotService.SIGNAL_ACTIVE)
            }
        }


        if (Prefs.beSnowflakeProxy) {
            SnowflakeProxyService.startSnowflakeProxyForegroundService(this)
        }

        if (::bottomNavigationView.isInitialized) {
            lastNavMenuIndex = bottomNavigationView.selectedItemId
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // createOrbot() may have failed before registering the receiver;
        // unregistering anyway would crash on close.
        try {
            unregisterReceiver(orbotServiceBroadcastReceiver)
        } catch (_: IllegalArgumentException) {
        }
    }

    private val orbotServiceBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val status = intent?.getStringExtra(TorService.EXTRA_STATUS)
            when (intent?.action) {
                OrbotConstants.LOCAL_ACTION_STATUS -> {
                    val oldState = connectViewModel.uiState.value
                    var progress: Int? = null
                    if (oldState is ConnectUiState.Starting) {
                        progress = oldState.bootstrapPercent
                    }
                    connectViewModel.updateState(this@OrbotActivity, status, progress)
                }

                OrbotConstants.LOCAL_ACTION_LOG -> {
                    intent.getStringExtra(OrbotConstants.LOCAL_EXTRA_BOOTSTRAP_PERCENT)?.let {
                        connectViewModel.updateBootstrapPercent(it.toIntOrNull() ?: 0)
                    }
                    intent.getStringExtra(OrbotConstants.LOCAL_EXTRA_LOG)?.let {
                        connectViewModel.updateLogState(it)
                    }
                }

                OrbotConstants.LOCAL_ACTION_PORTS -> {
                    if (intent.hasExtra(OrbotConstants.EXTRA_SOCKS_PROXY_PORT)) {
                        portSocks = intent.getIntExtra(OrbotConstants.EXTRA_SOCKS_PROXY_PORT, -1)
                    }
                    if (intent.hasExtra(OrbotConstants.EXTRA_HTTP_PROXY_PORT)) {
                        portHttp = intent.getIntExtra(OrbotConstants.EXTRA_HTTP_PROXY_PORT, -1)
                    }
                }

                else -> {}
            }
        }
    }

    private fun promptDeviceAuthenticationIfRequired() {
        if (!Prefs.requireDeviceAuthentication)
            return

        if (!OrbotApp.shouldRequestAuthentication)
            return

        // if app was closed, we should re-request password upon
        // re-open, even if we've gotten it already
        OrbotApp.shouldRequestAuthentication = false

        if (OrbotApp.isAuthenticationPromptOpenLegacyFlag)
            return

        OrbotApp.isAuthenticationPromptOpenLegacyFlag = true

        rootLayout?.visibility = View.INVISIBLE
        DeviceAuthenticationPrompt.openPrompt(this, object :
            BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationError(errorCode: Int, errorMsg: CharSequence) {
                OrbotApp.isAuthenticationPromptOpenLegacyFlag = false
                if (errorCode == BiometricPrompt.ERROR_USER_CANCELED) {
                    OrbotApp.resetLockFlags()
                    finish() // user presses back, just close
                } else if (errorCode == BiometricPrompt.ERROR_HW_UNAVAILABLE) {
                    // we set this flag when Orbot *can't* authenticate, ie no password or unsupported device
                    showToast(errorMsg) // String set in RequirePasswordPrompt.kt
                    rootLayout?.visibility = View.VISIBLE
                }
            }

            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                OrbotApp.shouldRequestAuthentication = false
                OrbotApp.isAuthenticationPromptOpenLegacyFlag = false
                rootLayout?.visibility = View.VISIBLE
            }

            override fun onAuthenticationFailed() {
                OrbotApp.resetLockFlags()
                finish()
            }
        })
    }

    companion object {
        private const val TAG = "OrbotActivity"
        private const val BUNDLE_KEY_SOCKS = "socks"
        private const val BUNDLE_KEY_HTTP = "http"

        // Make sure this is only shown once per app-start, not on every device rotation.
        private var rootDetectionShown = false

        // default values for HTTP/SOCKS ports, see #1812
        const val PORT_NOT_SET_VALUE = -1
    }
}
