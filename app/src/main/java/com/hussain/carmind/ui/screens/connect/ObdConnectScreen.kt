package com.hussain.carmind.ui.screens.connect

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hussain.carmind.data.obd.ObdPermissions
import com.hussain.carmind.data.preferences.BluetoothConnectionMode
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.domain.obd.ConnectionLogEntry
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdDevice
import com.hussain.carmind.domain.obd.ObdDeviceType
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.CarOverflowMenuItem
import com.hussain.carmind.ui.common.ObdErrorArabicMapper
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface PendingBtRequest {
    data object Scan : PendingBtRequest
    data class Connect(val address: String) : PendingBtRequest
    data class Pair(val address: String) : PendingBtRequest
}

/**
 * OBD2 Connect Screen:
 * - Connection mode selector (Auto / Classic SPP / BLE 4.0) persisted in DataStore
 * - Dual Classic + BLE 10-second live discovery with deduplicated MAC badges
 * - Direct connection without mandatory pairing + optional manual "إقران" button
 * - Collapsible & copyable live Diagnostic Connection Log card
 */
@Composable
fun ObdConnectScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingBtRequest by remember { mutableStateOf<PendingBtRequest?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allGranted = grants.isNotEmpty() && grants.values.all { it } &&
            ObdPermissions.hasAllBluetoothPermissions(context)
        onAction(CarMindAction.BluetoothPermissionStateChanged(allGranted))

        val pending = pendingBtRequest
        pendingBtRequest = null
        if (allGranted) {
            when (pending) {
                PendingBtRequest.Scan -> onAction(CarMindAction.StartBluetoothScan)
                is PendingBtRequest.Connect -> onAction(CarMindAction.ConnectDevice(pending.address))
                is PendingBtRequest.Pair -> onAction(CarMindAction.PairDevice(pending.address))
                null -> Unit
            }
        } else {
            onAction(CarMindAction.ReportMissingBluetoothPermission)
        }
    }

    LaunchedEffect(Unit) {
        onAction(
            CarMindAction.BluetoothPermissionStateChanged(
                ObdPermissions.hasAllBluetoothPermissions(context)
            )
        )
    }

    fun requestPermissionsOrRun(request: PendingBtRequest, onGranted: () -> Unit) {
        if (ObdPermissions.hasAllBluetoothPermissions(context)) {
            onAction(CarMindAction.BluetoothPermissionStateChanged(true))
            onGranted()
        } else {
            pendingBtRequest = request
            permissionLauncher.launch(ObdPermissions.requiredBluetoothPermissions())
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CarColors.Background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SubScreenTopBar(
            titleArabic = "اتصال OBD2",
            subtitleArabic = uiState.activeVehicle.name.ifBlank { uiState.preferences.vehicleName },
            onBackToHome = { onAction(CarMindAction.SelectDestination(CarMindDestination.HOME)) },
            helpTitleArabic = "ربط محول البلوتوث OBD2",
            helpExplanationArabic = "يدعم التطبيق محولات Vgate vLinker و ELM327 عبر الاتصال الكلاسيكي المباشر بدون إقران إجباري، بالإضافة إلى بروتوكول Bluetooth 4.0 LE (BLE GATT) مع التحويل التلقائي الذكي.",
            helpTipArabic = "اترك وضع الاتصال على «تلقائي (الأضمن)»، ثم اضغط «بحث عن أجهزة» واضغط «اتصال» مباشرة أو استخدم «إقران» اختيارياً.",
            overflowMenuContent = { dismiss ->
                CarOverflowMenuItem(
                    title = if (uiState.isMockMode) {
                        "العودة لوضع البلوتوث الحقيقي"
                    } else {
                        "تفعيل وضع المحاكاة السريع"
                    },
                    icon = if (uiState.isMockMode) CarMindIcons.BluetoothConnect else CarMindIcons.PlaySimulator,
                    tint = CarColors.Amber,
                    onClick = {
                        dismiss()
                        onAction(
                            CarMindAction.SetEngineMode(
                                if (uiState.isMockMode) ObdEngineMode.BLUETOOTH else ObdEngineMode.MOCK
                            )
                        )
                    }
                )
            }
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val isWide = maxWidth >= 780.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "header_controls") {
                    if (uiState.isMockMode) {
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                ConnectionStatusCard(
                                    uiState = uiState,
                                    onDisconnect = { onAction(CarMindAction.Disconnect) },
                                    onAction = onAction,
                                    modifier = Modifier.weight(1.1f)
                                )
                                MockModeHeroCard(
                                    uiState = uiState,
                                    onActivateMock = { onAction(CarMindAction.ActivateMockModeAndConnect) },
                                    onDisconnect = { onAction(CarMindAction.Disconnect) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ConnectionStatusCard(
                                    uiState = uiState,
                                    onDisconnect = { onAction(CarMindAction.Disconnect) },
                                    onAction = onAction,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                MockModeHeroCard(
                                    uiState = uiState,
                                    onActivateMock = { onAction(CarMindAction.ActivateMockModeAndConnect) },
                                    onDisconnect = { onAction(CarMindAction.Disconnect) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        ConnectionStatusCard(
                            uiState = uiState,
                            onDisconnect = { onAction(CarMindAction.Disconnect) },
                            onAction = onAction,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (!uiState.isMockMode || uiState.connectionLogs.isNotEmpty()) {
                    item(key = "diagnostic_connection_log") {
                        DiagnosticConnectionLogCard(
                            connectionState = uiState.connectionState,
                            logs = uiState.connectionLogs,
                            onCopyLog = { logText ->
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText("CarMind OBD Connection Log", logText)
                                )
                                onAction(CarMindAction.ShowNotice("تم نسخ سجل تشخيص الاتصال إلى الحافظة."))
                            }
                        )
                    }
                }

                item(key = "connection_mode_selector") {
                    BluetoothConnectionModeSelectorCard(
                        selectedMode = uiState.preferences.bluetoothConnectionMode,
                        onSelectMode = { mode ->
                            onAction(CarMindAction.SelectBluetoothConnectionMode(mode))
                        }
                    )
                }

                if (uiState.permissionMissingForBluetooth) {
                    item(key = "permission_banner") {
                        BluetoothPermissionNoticeCard(
                            onRequestPermission = {
                                permissionLauncher.launch(ObdPermissions.requiredBluetoothPermissions())
                            },
                            onOpenSettings = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            }
                        )
                    }
                }

                item(key = "scan_action_bar") {
                    BluetoothScanActionBar(
                        isDiscovering = uiState.isDiscovering,
                        isMockMode = uiState.isMockMode,
                        totalDevices = uiState.discoveredDevices.size,
                        onStartScan = {
                            requestPermissionsOrRun(PendingBtRequest.Scan) {
                                onAction(CarMindAction.StartBluetoothScan)
                            }
                        },
                        onStopScan = { onAction(CarMindAction.StopBluetoothScan) }
                    )
                }

                // Paired devices section
                item(key = "paired_header") {
                    SectionHeading(
                        titleArabic = "الأجهزة المقترنة",
                        count = uiState.pairedDevices.size
                    )
                }

                if (uiState.pairedDevices.isEmpty()) {
                    item(key = "paired_empty") {
                        EmptyDeviceHintCard(
                            message = if (uiState.isMockMode) {
                                "أنت في وضع المحاكاة الآن. اضغط على «بحث عن أجهزة» للتحويل إلى البلوتوث الحقيقي والبحث عن المحولات."
                            } else {
                                "لا توجد أجهزة مقترنة بعد — يمكنك الضغط على «بحث عن أجهزة» والاتصال مباشرة بالأجهزة المكتشفة دون الحاجة لإقران إجباري."
                            }
                        )
                    }
                } else {
                    items(
                        items = uiState.pairedDevices,
                        key = { "paired_${it.address}" }
                    ) { device ->
                        DeviceConnectionCard(
                            device = device,
                            uiState = uiState,
                            onConnect = {
                                if (uiState.isMockMode) {
                                    onAction(CarMindAction.ConnectDevice(device.address))
                                } else {
                                    requestPermissionsOrRun(PendingBtRequest.Connect(device.address)) {
                                        onAction(CarMindAction.ConnectDevice(device.address))
                                    }
                                }
                            },
                            onPair = {
                                requestPermissionsOrRun(PendingBtRequest.Pair(device.address)) {
                                    onAction(CarMindAction.PairDevice(device.address))
                                }
                            },
                            onDisconnect = { onAction(CarMindAction.Disconnect) }
                        )
                    }
                }

                // Live discovered (unpaired) devices section
                item(key = "discovered_header") {
                    SectionHeading(
                        titleArabic = "الأجهزة المكتشفة (اتصال مباشر بدون إقران)",
                        count = uiState.availableDevices.size
                    )
                }

                if (uiState.availableDevices.isEmpty()) {
                    item(key = "discovered_empty") {
                        EmptyDeviceHintCard(
                            message = if (uiState.isDiscovering) {
                                "جاري البحث المزدوج (Classic + BLE) عن محولات OBD2 القريبة..."
                            } else {
                                "اضغط «بحث عن أجهزة» للعثور على محولات Classic و BLE القريبة."
                            }
                        )
                    }
                } else {
                    items(
                        items = uiState.availableDevices,
                        key = { "avail_${it.address}" }
                    ) { device ->
                        DeviceConnectionCard(
                            device = device,
                            uiState = uiState,
                            onConnect = {
                                if (uiState.isMockMode) {
                                    onAction(CarMindAction.ConnectDevice(device.address))
                                } else {
                                    requestPermissionsOrRun(PendingBtRequest.Connect(device.address)) {
                                        onAction(CarMindAction.ConnectDevice(device.address))
                                    }
                                }
                            },
                            onPair = {
                                requestPermissionsOrRun(PendingBtRequest.Pair(device.address)) {
                                    onAction(CarMindAction.PairDevice(device.address))
                                }
                            },
                            onDisconnect = { onAction(CarMindAction.Disconnect) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionStatusCard(
    uiState: CarMindUiState,
    onDisconnect: () -> Unit,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val state = uiState.connectionState
    val statusColor = when (state) {
        is ObdConnectionState.Connected ->
            if (uiState.isMockMode) CarColors.Cyan else CarColors.Emerald
        is ObdConnectionState.AdapterStandbyIgnitionOff,
        is ObdConnectionState.Connecting,
        is ObdConnectionState.Initializing -> CarColors.Amber
        is ObdConnectionState.Error -> CarColors.Crimson
        ObdConnectionState.Disconnected -> CarColors.Crimson.copy(alpha = 0.78f)
    }

    Surface(
        modifier = modifier,
        color = CarColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ObdErrorArabicMapper.connectionStateTitle(state, uiState.isMockMode),
                        style = Typography.titleLarge,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = ObdErrorArabicMapper.connectionStateSubtitle(state),
                        style = Typography.bodyMedium,
                        color = if (state is ObdConnectionState.Error) CarColors.Crimson else CarColors.TextSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (uiState.isConnectingOrInitializing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        color = CarColors.Amber,
                        strokeWidth = 3.dp
                    )
                }
            }

            if (state is ObdConnectionState.AdapterStandbyIgnitionOff) {
                Surface(
                    color = CarColors.AmberContainer.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "وضع السكون الهادئ نشط — البلوتوث متصل بقطعة الفحص بينما السلف/المحرك مطفأ.",
                            style = Typography.bodyMedium,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = "لن يقوم التطبيق بفصل أو إعادة الاتصال بشكل متكرر؛ سيتحول تلقائياً إلى قراءة حية فور تشغيل السلف.",
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary
                        )
                        OutlinedButton(
                            onClick = onDisconnect,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson)
                        ) {
                            Text("قطع الاتصال يدوياً", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            if (state is ObdConnectionState.Error) {
                val techDetail = ObdErrorArabicMapper.technicalDetail(state.error)
                Surface(
                    color = CarColors.CrimsonContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!techDetail.isNullOrBlank()) {
                            Text(
                                text = "التفاصيل التقنية: ${CarBidi.isolateLtr(techDetail)}",
                                style = Typography.labelSmall,
                                color = CarColors.Crimson,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "تذكير: تأكد من إيقاف بلوتوث أي جوال آخر قد يكون مرتبطاً بقطعة OBD2 بنفس اللحظة.",
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary
                        )
                    }
                }
            }

            val lastName = uiState.preferences.lastDeviceName
            val lastAddress = uiState.preferences.lastDeviceAddress
            val detectedVin = uiState.detectedNewVinPrompt
            if (detectedVin != null) {
                Surface(
                    color = CarColors.CyanContainer,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تم قراءة رقم هيكل جديد (VIN)",
                                style = Typography.labelMedium,
                                color = CarColors.Cyan
                            )
                            Text(
                                text = CarBidi.isolateLtr(detectedVin),
                                style = Typography.labelSmall,
                                color = CarColors.TextPrimary
                            )
                        }
                        Button(
                            onClick = { onAction(CarMindAction.LinkDetectedVinToActiveVehicle(detectedVin)) },
                            modifier = Modifier.heightIn(min = 38.dp)
                        ) { Text("ربط بالسيارة", maxLines = 1, softWrap = false) }
                        IconButton(
                            onClick = { onAction(CarMindAction.DismissVinPrompt) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Close,
                                contentDescription = "تجاهل",
                                tint = CarColors.TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            if (lastAddress != null && !uiState.isMockMode) {
                Surface(
                    color = CarColors.Background,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "آخر محول محفوظ: ${CarBidi.isolateLtr(lastName ?: lastAddress)} (${CarBidi.isolateLtr(lastAddress)})",
                        style = Typography.labelMedium,
                        color = CarColors.TextSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            if (uiState.isConnected || uiState.isConnectingOrInitializing) {
                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, CarColors.Crimson.copy(alpha = 0.75f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Crimson)
                ) {
                    Icon(
                        imageVector = CarMindIcons.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "قطع الاتصال الحالي", style = Typography.titleMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiagnosticConnectionLogCard(
    connectionState: ObdConnectionState,
    logs: List<ConnectionLogEntry>,
    onCopyLog: (String) -> Unit
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(connectionState, logs.size) {
        if (connectionState is ObdConnectionState.Error && logs.isNotEmpty()) {
            isExpanded = true
        }
    }

    val borderColor = when {
        connectionState is ObdConnectionState.Error -> CarColors.Crimson.copy(alpha = 0.55f)
        connectionState is ObdConnectionState.Connected -> CarColors.Emerald.copy(alpha = 0.45f)
        else -> CarColors.Border
    }

    Surface(
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = CarMindIcons.TerminalPrompt,
                    contentDescription = null,
                    tint = CarColors.Cyan,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "سجل تشخيص الاتصال",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = if (logs.isEmpty()) {
                            "بانتظار بدء محاولة اتصال"
                        } else {
                            logs.last().let { "${it.step} -> ${it.outcome}" }
                        },
                        style = Typography.labelSmall,
                        color = if (logs.lastOrNull()?.isError == true) CarColors.Crimson else CarColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (logs.isNotEmpty()) {
                    Surface(
                        color = CarColors.SurfaceElevated,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = CarBidi.formatInt(logs.size),
                            style = CarTypography.NumericSmall,
                            color = CarColors.Cyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = { onCopyLog(formatDiagnosticLogEntries(logs)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "نسخ السجل 📋",
                            style = Typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Icon(
                    imageVector = if (isExpanded) CarMindIcons.ChevronUp else CarMindIcons.ChevronDown,
                    contentDescription = if (isExpanded) "طي السجل" else "عرض السجل",
                    tint = CarColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = CarColors.BorderSubtle)
                    Surface(
                        color = CarColors.Background,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.BorderSubtle)
                    ) {
                        if (logs.isEmpty()) {
                            Text(
                                text = "ستُعرض هنا تفاصيل إيقاف البحث، وقنوات Classic RFCOMM، وخدمات BLE GATT، وأوامر التهيئة عند بدء الاتصال.",
                                style = Typography.bodyMedium,
                                color = CarColors.TextMuted,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                logs.forEach { entry ->
                                    val entryColor = when {
                                        entry.isError -> Color(0xFFFF6B81)
                                        entry.isSuccess -> CarColors.Emerald
                                        else -> CarColors.TextPrimary
                                    }
                                    val rowBgColor = when {
                                        entry.isError -> CarColors.Crimson.copy(alpha = 0.12f)
                                        entry.isSuccess -> CarColors.Emerald.copy(alpha = 0.10f)
                                        else -> CarColors.Surface.copy(alpha = 0.65f)
                                    }
                                    val timeLabel = remember(entry.timestampMillis) {
                                        formatLogTimestamp(entry.timestampMillis)
                                    }
                                    Surface(
                                        color = rowBgColor,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (entry.isError) CarColors.Crimson.copy(alpha = 0.35f) else CarColors.BorderSubtle
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        FlowRow(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = CarBidi.isolateLtr("[$timeLabel]"),
                                                style = Typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                color = CarColors.Cyan
                                            )
                                            Text(
                                                text = CarBidi.isolateLtr(entry.step),
                                                style = Typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = CarColors.TextPrimary
                                            )
                                            Text(
                                                text = CarBidi.isolateLtr(entry.outcome),
                                                style = Typography.labelMedium,
                                                color = entryColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BluetoothConnectionModeSelectorCard(
    selectedMode: BluetoothConnectionMode,
    onSelectMode: (BluetoothConnectionMode) -> Unit
) {
    Surface(
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "نوع اتصال البلوتوث",
                style = Typography.titleMedium,
                color = CarColors.TextPrimary
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BluetoothConnectionMode.entries.forEach { mode ->
                    val isSelected = mode == selectedMode
                    val label = when (mode) {
                        BluetoothConnectionMode.AUTO -> "تلقائي (الأضمن)"
                        BluetoothConnectionMode.CLASSIC_SPP -> "كلاسيك (${CarBidi.isolateLtr("SPP")})"
                        BluetoothConnectionMode.BLE_GATT -> "بلوتوث ${CarBidi.isolateLtr("4.0")} (${CarBidi.isolateLtr("BLE")})"
                    }
                    Surface(
                        onClick = { onSelectMode(mode) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) CarColors.CyanContainer else CarColors.Background,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) CarColors.Cyan else CarColors.BorderSubtle
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = Typography.labelLarge,
                                color = if (isSelected) CarColors.Cyan else CarColors.TextSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Text(
                text = selectedMode.subtitleArabic,
                style = Typography.bodyMedium,
                color = CarColors.TextSecondary
            )
        }
    }
}

@Composable
private fun MockModeHeroCard(
    uiState: CarMindUiState,
    onActivateMock: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isMockConnected = uiState.isMockMode && uiState.isConnected

    Surface(
        modifier = modifier,
        color = CarColors.Surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (uiState.isMockMode) CarColors.Cyan.copy(alpha = 0.6f) else CarColors.Border
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "وضع الاختبار المنزلي (${CarBidi.isolateLtr("Mock Mode")})",
                style = Typography.titleLarge,
                color = CarColors.TextPrimary
            )
            Text(
                text = "محاكاة فيزيائية متكاملة لدورات القيادة والوقود والحرارة لاختبار الشاشة بدون سيارة.",
                style = Typography.bodyMedium,
                color = CarColors.TextSecondary
            )

            Button(
                onClick = if (isMockConnected) onDisconnect else onActivateMock,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isMockConnected) CarColors.Emerald else CarColors.Cyan,
                    contentColor = if (isMockConnected) CarColors.OnEmerald else CarColors.OnAccent
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Icon(
                    imageVector = if (isMockConnected) CarMindIcons.CheckCircle else CarMindIcons.PlaySimulator,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isMockConnected) {
                        "وضع Mock Mode مفعّل ويعمل الآن"
                    } else {
                        "تفعيل Mock Mode وبدء المحاكاة"
                    },
                    style = Typography.titleMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BluetoothPermissionNoticeCard(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        color = CarColors.AmberContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.7f))
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = CarMindIcons.Warning,
                    contentDescription = null,
                    tint = CarColors.Amber,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(
                        text = "صلاحيات البلوتوث مطلوبة",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                    Text(
                        text = "اسمح للتطبيق بالبحث والاتصال بأجهزة البلوتوث للعثور على محول السيارة.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier.heightIn(min = 50.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Amber,
                        contentColor = CarColors.OnAmber
                    )
                ) {
                    Text(text = "منح الصلاحية", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.heightIn(min = 50.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Amber)
                ) {
                    Text(text = "إعدادات التطبيق", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BluetoothScanActionBar(
    isDiscovering: Boolean,
    isMockMode: Boolean,
    totalDevices: Int,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit
) {
    Surface(
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = "البحث المزدوج (${CarBidi.isolateLtr("Classic + BLE")})",
                    style = Typography.titleMedium,
                    color = CarColors.TextPrimary
                )
                Text(
                    text = when {
                        isDiscovering -> "جاري المسح المزدوج لمدة 10 ثوانٍ..."
                        isMockMode -> "اضغط «بحث عن أجهزة» للتحويل إلى البلوتوث الحقيقي"
                        else -> "الأجهزة المكتشفة: ${CarBidi.formatInt(totalDevices)}"
                    },
                    style = Typography.bodyMedium,
                    color = CarColors.TextSecondary
                )
            }

            if (isDiscovering) {
                OutlinedButton(
                    onClick = onStopScan,
                    modifier = Modifier.heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, CarColors.Amber),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Amber),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = CarColors.Amber,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "إيقاف البحث", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
            } else {
                Button(
                    onClick = onStartScan,
                    modifier = Modifier.heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.SurfaceElevated,
                        contentColor = CarColors.Cyan
                    ),
                    border = BorderStroke(1.5.dp, CarColors.Cyan.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "بحث عن أجهزة", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(titleArabic: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = titleArabic,
            style = Typography.titleMedium,
            color = CarColors.TextPrimary
        )
        Surface(
            color = CarColors.SurfaceElevated,
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = CarBidi.formatInt(count),
                style = CarTypography.NumericSmall,
                color = CarColors.Cyan,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun EmptyDeviceHintCard(message: String) {
    Surface(
        color = CarColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Text(
            text = message,
            style = Typography.bodyMedium,
            color = CarColors.TextSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeviceConnectionCard(
    device: ObdDevice,
    uiState: CarMindUiState,
    onConnect: () -> Unit,
    onPair: () -> Unit,
    onDisconnect: () -> Unit
) {
    val connectedDevice = (uiState.connectionState as? ObdConnectionState.Connected)?.device
        ?: (uiState.connectionState as? ObdConnectionState.AdapterStandbyIgnitionOff)?.device
    val isThisConnected = connectedDevice?.address.equals(device.address, ignoreCase = true)
    val isThisStandby = (uiState.connectionState as? ObdConnectionState.AdapterStandbyIgnitionOff)
        ?.device?.address.equals(device.address, ignoreCase = true)
    val isThisConnecting = (uiState.connectionState as? ObdConnectionState.Connecting)
        ?.deviceAddress.equals(device.address, ignoreCase = true)
    val isLastRemembered = uiState.preferences.lastDeviceAddress.equals(device.address, ignoreCase = true)

    val borderColor = when {
        isThisStandby -> CarColors.Amber.copy(alpha = 0.72f)
        isThisConnected -> CarColors.Emerald.copy(alpha = 0.72f)
        device.isLikelyObdAdapter -> CarColors.Cyan.copy(alpha = 0.35f)
        else -> CarColors.BorderSubtle
    }

    val (typeBadgeLabel, typeBadgeColor, typeBadgeContainer) = when (device.deviceType) {
        ObdDeviceType.CLASSIC -> Triple(
            CarBidi.isolateLtr("Classic"),
            CarColors.TextPrimary,
            CarColors.SurfaceElevated
        )
        ObdDeviceType.BLE -> Triple(
            CarBidi.isolateLtr("BLE"),
            CarColors.Cyan,
            CarColors.CyanContainer
        )
        ObdDeviceType.DUAL -> Triple(
            CarBidi.isolateLtr("Dual"),
            CarColors.Amber,
            CarColors.AmberContainer
        )
        ObdDeviceType.UNKNOWN -> Triple(
            CarBidi.isolateLtr("Auto"),
            CarColors.TextSecondary,
            CarColors.Background
        )
    }

    Surface(
        color = CarColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, borderColor)
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = if (device.isLikelyObdAdapter) CarColors.CyanContainer else CarColors.SurfaceElevated
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = CarMindIcons.BluetoothConnect,
                            contentDescription = null,
                            tint = if (device.isLikelyObdAdapter) CarColors.Cyan else CarColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = CarBidi.isolateLtr(device.name),
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Full MAC address rendered cleanly on its own line without ellipsis truncation
                    Text(
                        text = CarBidi.isolateLtr(device.address),
                        style = CarTypography.NumericSmall,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DeviceBadge(
                            text = typeBadgeLabel,
                            color = typeBadgeColor,
                            container = typeBadgeContainer
                        )
                        if (device.isPaired) {
                            DeviceBadge(
                                text = "مقترن",
                                color = CarColors.Emerald,
                                container = CarColors.EmeraldContainer
                            )
                        }
                        if (device.rssi != null) {
                            DeviceBadge(
                                text = CarBidi.isolateLtr("${device.rssi} dBm"),
                                color = CarColors.TextMuted,
                                container = CarColors.Background
                            )
                        }
                        if (device.isLikelyObdAdapter) {
                            DeviceBadge(
                                text = "محول OBD2 متوافق",
                                color = CarColors.Cyan,
                                container = CarColors.CyanContainer
                            )
                        }
                        if (isLastRemembered) {
                            DeviceBadge(
                                text = "الاتصال السابق",
                                color = CarColors.Amber,
                                container = CarColors.AmberContainer
                            )
                        }
                    }
                }
            }

            when {
                isThisConnected -> {
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier.heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, CarColors.Emerald),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Emerald)
                    ) {
                        Text(text = "متصل • قطع", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }

                isThisConnecting -> {
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.heightIn(min = 52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = CarColors.Amber,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "جاري الربط", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }

                else -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!device.isPaired && !uiState.isMockMode) {
                            OutlinedButton(
                                onClick = onPair,
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, CarColors.Border),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.TextSecondary),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(text = "إقران", style = Typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                        }
                        Button(
                            onClick = onConnect,
                            modifier = Modifier.heightIn(min = 52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CarColors.Cyan,
                                contentColor = CarColors.OnAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Text(text = "اتصال", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceBadge(
    text: String,
    color: Color,
    container: Color
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = Typography.labelSmall,
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

private fun formatLogTimestamp(timestampMillis: Long): String =
    SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(timestampMillis))

private fun formatDiagnosticLogEntries(logs: List<ConnectionLogEntry>): String =
    logs.joinToString("\n") { entry ->
        val statusTag = when {
            entry.isError -> "[ERR]"
            entry.isSuccess -> "[OK]"
            else -> "[..]"
        }
        "${formatLogTimestamp(entry.timestampMillis)} $statusTag ${entry.step} -> ${entry.outcome}"
    }
