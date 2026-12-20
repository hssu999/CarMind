package com.hussain.carmind

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hussain.carmind.data.obd.ObdPermissions
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.domain.trip.TripRecorderPhase
import com.hussain.carmind.service.ObdTripForegroundService
import com.hussain.carmind.ui.app.CarMindApp
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.theme.CarMindTheme
import com.hussain.carmind.ui.viewmodel.CarMindViewModel
import java.util.Calendar
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: CarMindViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        viewModel = ViewModelProvider(
            this,
            CarMindViewModel.factory(applicationContext.appContainer)
        )[CarMindViewModel::class.java]

        handleLaunchIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val keepScreenOn = uiState.dashboardConfig.globalSettings.keepScreenOn
            val btStandbyKeepAlive = uiState.preferences.engineMode == ObdEngineMode.BLUETOOTH &&
                (uiState.preferences.autoStartOnBoot || uiState.preferences.autoReconnect)
            val shouldKeepServiceAlive = uiState.isConnected ||
                uiState.isAdapterStandby ||
                uiState.tripsState.liveTripState.phase != TripRecorderPhase.IDLE ||
                uiState.preferences.floatingHudEnabled ||
                uiState.preferences.floatingHudAutoOnDangerOnly ||
                btStandbyKeepAlive ||
                (uiState.preferences.autoStartOnBoot && !uiState.preferences.lastDeviceAddress.isNullOrBlank())

            var askedRuntimePermissions by rememberSaveable { mutableStateOf(false) }
            val runtimePermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                viewModel.onAction(
                    CarMindAction.BluetoothPermissionStateChanged(
                        ObdPermissions.hasAllBluetoothPermissions(this@MainActivity)
                    )
                )
            }

            LaunchedEffect(keepScreenOn) {
                if (keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LaunchedEffect(shouldKeepServiceAlive, uiState.preferences.engineMode) {
                if (shouldKeepServiceAlive) {
                    val requestedPerms = buildList {
                        addAll(ObdPermissions.requiredNotificationPermissions())
                        if (uiState.preferences.engineMode == ObdEngineMode.BLUETOOTH) {
                            addAll(ObdPermissions.requiredBluetoothPermissions())
                        }
                    }.distinct().filter { perm ->
                        ContextCompat.checkSelfPermission(this@MainActivity, perm) !=
                            PackageManager.PERMISSION_GRANTED
                    }
                    if (!askedRuntimePermissions && requestedPerms.isNotEmpty()) {
                        askedRuntimePermissions = true
                        runtimePermissionLauncher.launch(requestedPerms.toTypedArray())
                    }
                    ObdTripForegroundService.start(this@MainActivity)
                }
            }

            var currentHourOfDay by remember {
                mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
            }
            LaunchedEffect(uiState.preferences.autoDayNightEnabled) {
                currentHourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                while (uiState.preferences.autoDayNightEnabled) {
                    delay(30_000L)
                    val updatedHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                    if (updatedHour != currentHourOfDay) {
                        currentHourOfDay = updatedHour
                    }
                }
            }

            val activePalette = remember(
                uiState.preferences,
                uiState.sportMode.isActive,
                currentHourOfDay
            ) {
                uiState.preferences.resolvePalette(
                    isSportMode = uiState.sportMode.isActive,
                    hourOfDay = currentHourOfDay
                )
            }

            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = activePalette.isLight
                controller.isAppearanceLightNavigationBars = activePalette.isLight
            }

            CarMindTheme(
                palette = activePalette,
                displayScale = uiState.preferences.carDisplayScale.scaleFactor,
                liteGraphicsMode = uiState.preferences.liteGraphicsMode,
                surfaceTexture = uiState.preferences.surfaceTexture,
                appFontStyle = uiState.preferences.appFontStyle
            ) {
                CarMindApp(viewModel = viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        isActivityVisible = true
    }

    override fun onStop() {
        isActivityVisible = false
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (::viewModel.isInitialized) {
            handleLaunchIntent(intent)
        }
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_AUTO_WAKE_LAUNCH, false)) {
            val targetName = intent.getStringExtra(EXTRA_AUTO_LAUNCH_TARGET)
            intent.removeExtra(EXTRA_AUTO_WAKE_LAUNCH)
            viewModel.handleAutoWakeLaunch(targetName)
        }
    }

    companion object {
        const val EXTRA_AUTO_WAKE_LAUNCH = "com.hussain.carmind.extra.AUTO_WAKE_LAUNCH"
        const val EXTRA_AUTO_LAUNCH_TARGET = "com.hussain.carmind.extra.AUTO_LAUNCH_TARGET"

        @Volatile
        var isActivityVisible: Boolean = false
            private set
    }
}
