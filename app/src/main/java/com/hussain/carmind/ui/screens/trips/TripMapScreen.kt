package com.hussain.carmind.ui.screens.trips

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hussain.carmind.data.obd.ObdPermissions
import com.hussain.carmind.domain.trip.TripRouteEventType
import com.hussain.carmind.domain.trip.TripRoutePoint
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.CarOverflowMenuItem
import com.hussain.carmind.ui.common.SubScreenTopBar
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class TripMapStyleMode(val titleArabic: String) {
    DARK("داكن"),
    STANDARD("قياسي")
}

private enum class RouteColorMode(val titleArabic: String) {
    TRAFFIC("الزحمة"),
    OVERSPEED("السرعة القصوى")
}

private sealed interface TripMapStyleSpec {
    data class Uri(val styleUri: String) : TripMapStyleSpec
    data class Json(val styleJson: String) : TripMapStyleSpec
}

private const val OPENFREEMAP_DARK_STYLE_URI = "https://tiles.openfreemap.org/styles/dark"
private const val ROUTE_SOURCE_ID = "carmind_route_segments_src"
private const val MARKERS_SOURCE_ID = "carmind_route_markers_src"
private const val REPLAY_SOURCE_ID = "carmind_replay_cursor_src"

private const val DEFAULT_LAT = 26.2800
private const val DEFAULT_LNG = 50.2150

/**
 * Interactive MapLibre GPS Trip Replay Screen (Phase 5.5).
 * Features Carto Dark Matter & OpenStreetMap styles with zero API keys, graceful offline dark canvas fallback,
 * speed-colored route segments, Start/End & driving event markers, and an animated 1x-8x replay controller.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripMapScreen(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val trip = uiState.tripsState.selectedTripForMap
    val routePoints = uiState.tripsState.selectedTripRoutePoints
    val isLoading = uiState.tripsState.isLoadingRoutePoints
    val isOnline = uiState.aiState.isOnline
    val overspeedThreshold = uiState.preferences.overspeedThresholdKmh

    var mapStyleMode by rememberSaveable { mutableStateOf(TripMapStyleMode.DARK) }
    var routeColorMode by rememberSaveable { mutableStateOf(RouteColorMode.TRAFFIC) }
    var isPlayerExpanded by rememberSaveable { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var playbackSpeed by rememberSaveable { mutableIntStateOf(2) }
    var followCamera by rememberSaveable { mutableStateOf(true) }
    var currentPointIndex by remember(trip?.id, routePoints.size) { mutableIntStateOf(0) }
    var hasLocationPermission by remember { mutableStateOf(ObdPermissions.hasLocationPermission(context)) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasLocationPermission = results.values.any { it } || ObdPermissions.hasLocationPermission(context)
        if (hasLocationPermission) {
            onAction(CarMindAction.UpdateGpsRouteRecording(true))
            onAction(CarMindAction.ShowNotice("تم تفعيل صلاحية الموقع لتسجيل الرحلات القادمة."))
        } else {
            onAction(CarMindAction.ShowNotice("لم يتم منح صلاحية الموقع؛ لا يمكن تسجيل نقاط GPS الحقيقية بدونها."))
        }
    }

    val activeStyleSpec: TripMapStyleSpec = remember(mapStyleMode, isOnline) {
        when {
            !isOnline -> TripMapStyleSpec.Json(buildOfflineCanvasStyleJson())
            mapStyleMode == TripMapStyleMode.DARK -> TripMapStyleSpec.Uri(OPENFREEMAP_DARK_STYLE_URI)
            else -> TripMapStyleSpec.Json(buildOsmStandardStyleJson())
        }
    }

    val mapView = remember(context) {
        MapLibre.getInstance(context.applicationContext)
        MapView(context)
    }

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }
    var appliedStyleSpec by remember { mutableStateOf<TripMapStyleSpec?>(null) }
    var lastFittedSignature by remember { mutableStateOf<String?>(null) }

    // Safe ordered lifecycle forwarding for MapLibre MapView
    DisposableEffect(lifecycleOwner, mapView) {
        var created = false
        var started = false
        var resumed = false

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> {
                    if (!created) {
                        mapView.onCreate(null)
                        created = true
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (!created) {
                        mapView.onCreate(null)
                        created = true
                    }
                    if (!started) {
                        mapView.onStart()
                        started = true
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (!created) {
                        mapView.onCreate(null)
                        created = true
                    }
                    if (!started) {
                        mapView.onStart()
                        started = true
                    }
                    if (!resumed) {
                        mapView.onResume()
                        resumed = true
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    if (resumed) {
                        mapView.onPause()
                        resumed = false
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    if (resumed) {
                        mapView.onPause()
                        resumed = false
                    }
                    if (started) {
                        mapView.onStop()
                        started = false
                    }
                }
                Lifecycle.Event.ON_DESTROY -> {
                    if (resumed) {
                        mapView.onPause()
                        resumed = false
                    }
                    if (started) {
                        mapView.onStop()
                        started = false
                    }
                    if (created) {
                        mapView.onDestroy()
                        created = false
                    }
                }
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            isPlaying = false
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                if (resumed) {
                    mapView.onPause()
                    resumed = false
                }
                if (started) {
                    mapView.onStop()
                    started = false
                }
                if (created) {
                    mapView.onDestroy()
                    created = false
                }
            }
            loadedStyle = null
            mapLibreMap = null
        }
    }

    // Apply style changes safely whenever map or theme/connectivity changes
    LaunchedEffect(mapLibreMap, activeStyleSpec) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (appliedStyleSpec != activeStyleSpec) {
            loadedStyle = null
            val builder = when (activeStyleSpec) {
                is TripMapStyleSpec.Uri -> Style.Builder().fromUri(activeStyleSpec.styleUri)
                is TripMapStyleSpec.Json -> Style.Builder().fromJson(activeStyleSpec.styleJson)
            }
            map.setStyle(builder) { style ->
                appliedStyleSpec = activeStyleSpec
                loadedStyle = style
            }
        }
    }

    val safeIndex = currentPointIndex.coerceIn(0, (routePoints.size - 1).coerceAtLeast(0))
    val currentPoint = routePoints.getOrNull(safeIndex)

    // Render full route polyline, event markers, and fit camera once data/style loads
    LaunchedEffect(loadedStyle, routePoints, overspeedThreshold, routeColorMode) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        installOrUpdateRouteLayers(
            style = style,
            points = routePoints,
            overspeedThresholdKmh = overspeedThreshold,
            colorMode = routeColorMode,
            activePoint = routePoints.getOrNull(safeIndex)
        )

        val map = mapLibreMap ?: return@LaunchedEffect
        val signature = "${trip?.id ?: -1L}_${routePoints.size}_${routePoints.firstOrNull()?.timestampMs ?: 0L}"
        if (routePoints.isNotEmpty() && lastFittedSignature != signature) {
            lastFittedSignature = signature
            fitCameraToRoute(map, routePoints, bottomPadPx = if (isPlayerExpanded) 380 else 150)
        } else if (routePoints.isEmpty() && lastFittedSignature != "empty") {
            lastFittedSignature = "empty"
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(DEFAULT_LAT, DEFAULT_LNG), 12.5))
        }
    }

    // Update animated replay cursor position + optional follow camera
    LaunchedEffect(loadedStyle, currentPoint, followCamera) {
        val style = loadedStyle ?: return@LaunchedEffect
        if (!style.isFullyLoaded || currentPoint == null) return@LaunchedEffect

        val replayCollection = FeatureCollection.fromFeatures(
            listOf(Feature.fromGeometry(Point.fromLngLat(currentPoint.lng, currentPoint.lat)))
        )
        style.getSourceAs<GeoJsonSource>(REPLAY_SOURCE_ID)?.setGeoJson(replayCollection)

        if (followCamera && isPlaying) {
            mapLibreMap?.animateCamera(
                CameraUpdateFactory.newLatLng(LatLng(currentPoint.lat, currentPoint.lng)),
                220
            )
        }
    }

    // Playback loop (1x / 2x / 4x / 8x)
    LaunchedEffect(isPlaying, playbackSpeed, routePoints.size) {
        if (!isPlaying || routePoints.size < 2) return@LaunchedEffect
        val stepDelayMs = when (playbackSpeed) {
            1 -> 650L
            2 -> 325L
            4 -> 160L
            else -> 80L
        }
        while (isActive && isPlaying) {
            delay(stepDelayMs)
            if (currentPointIndex >= routePoints.lastIndex) {
                isPlaying = false
                break
            } else {
                currentPointIndex++
            }
        }
    }

    fun recenterCamera() {
        val map = mapLibreMap ?: return
        if (routePoints.isNotEmpty()) {
            fitCameraToRoute(map, routePoints, bottomPadPx = if (isPlayerExpanded) 380 else 150)
        } else {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(DEFAULT_LAT, DEFAULT_LNG), 13.0), 400)
        }
    }

    fun openExternalGoogleMaps() {
        val target = routePoints.getOrNull(routePoints.size / 2) ?: routePoints.firstOrNull()
        val lat = target?.lat ?: DEFAULT_LAT
        val lng = target?.lng ?: DEFAULT_LNG
        val start = routePoints.firstOrNull()
        val end = routePoints.lastOrNull()

        val uri = if (start != null && end != null && routePoints.size >= 2) {
            Uri.parse(
                String.format(
                    Locale.US,
                    "https://www.google.com/maps/dir/?api=1&origin=%.6f,%.6f&destination=%.6f,%.6f&travelmode=driving",
                    start.lat,
                    start.lng,
                    end.lat,
                    end.lng
                )
            )
        } else {
            Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(CarMind)", lat, lng, lat, lng))
        }

        val launched = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.google.android.apps.maps")
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                true
            } else {
                val genericIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(CarMind)", lat, lng, lat, lng))
                )
                context.startActivity(genericIntent)
                true
            }
        }.getOrDefault(false)

        if (!launched) {
            onAction(CarMindAction.ShowNotice("لا يوجد تطبيق خرائط مثبت على الجهاز لفتح الموقع."))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CarColors.Background)
    ) {
        SubScreenTopBar(
            titleArabic = "خريطة المسار",
            subtitleArabic = trip?.let {
                "${TripUiHelpers.formatTimestamp(it.startTimeMs)} • ${CarBidi.formatInt(routePoints.size)} نقطة"
            },
            onBackToHome = { onAction(CarMindAction.CloseTripMap) },
            backLabelArabic = "الرحلات",
            helpTitleArabic = "دليل خريطة المسار وإعادة العرض",
            helpExplanationArabic = "يعرض المسار الملوّن سرعة السيارة لحظياً: الأخضر أقل من 60، السماوي 60–100، الكهرماني 100 حتى الحد، والأحمر لتجاوز السرعة. النقاط الدائرية توضّح البداية (أخضر)، النهاية (أحمر)، وأحداث الكبح والتسارع.",
            helpTipArabic = "استخدم مشغّل إعادة العرض بالأسفل لتتبّع السرعة ودورات المحرك وحرارة التبريد عند كل نقطة على الخريطة.",
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            overflowMenuContent = { dismiss ->
                CarOverflowMenuItem(
                    title = "فتح في خرائط جوجل",
                    icon = CarMindIcons.Share,
                    onClick = {
                        dismiss()
                        openExternalGoogleMaps()
                    }
                )
                CarOverflowMenuItem(
                    title = "توسيط المسار",
                    icon = CarMindIcons.RouteTrip,
                    onClick = {
                        dismiss()
                        recenterCamera()
                    }
                )
            }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            AndroidView(
                factory = {
                    mapView.apply {
                        getMapAsync { map ->
                            map.uiSettings.apply {
                                isCompassEnabled = true
                                isRotateGesturesEnabled = true
                                isTiltGesturesEnabled = false
                            }
                            mapLibreMap = map
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Top floating control bar: Style switcher, recenter, and offline indicator
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Style switcher pill (Dark / Standard)
                    Surface(
                        color = CarColors.Surface.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CarColors.Border)
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TripMapStyleMode.entries.forEach { mode ->
                                val selected = mapStyleMode == mode
                                Surface(
                                    onClick = { mapStyleMode = mode },
                                    modifier = Modifier.heightIn(min = 42.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) CarColors.Cyan.copy(alpha = 0.22f) else Color.Transparent,
                                    border = if (selected) BorderStroke(1.dp, CarColors.Cyan) else null
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = mode.titleArabic,
                                            style = Typography.labelMedium,
                                            color = if (selected) CarColors.Cyan else CarColors.TextSecondary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Color mode toggle pill (Traffic / Overspeed)
                    Surface(
                        onClick = {
                            routeColorMode = if (routeColorMode == RouteColorMode.TRAFFIC) {
                                RouteColorMode.OVERSPEED
                            } else {
                                RouteColorMode.TRAFFIC
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        color = CarColors.Surface.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CarColors.Border)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "الألوان: ${routeColorMode.titleArabic}",
                                style = Typography.labelMedium,
                                color = CarColors.Amber,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // Recenter route button
                    Surface(
                        onClick = { recenterCamera() },
                        modifier = Modifier.heightIn(min = 48.dp),
                        color = CarColors.Surface.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.RouteTrip,
                                contentDescription = "توسيط المسار",
                                tint = CarColors.Cyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "توسيط المسار",
                                style = Typography.labelMedium,
                                color = CarColors.Cyan,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Offline indicator banner
                if (!isOnline) {
                    Surface(
                        color = CarColors.AmberContainer.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CarColors.Amber.copy(alpha = 0.75f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = CarMindIcons.Warning,
                                contentDescription = null,
                                tint = CarColors.Amber,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "وضع أوفلاين — مسار بدون خريطة خلفية",
                                style = Typography.labelSmall,
                                color = CarColors.Amber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Speed / Traffic legend strip (non-clipping full ranges)
                Surface(
                    color = CarColors.Surface.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CarColors.BorderSubtle)
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (routeColorMode == RouteColorMode.TRAFFIC) {
                            SpeedLegendDot(color = CarColors.Crimson, label = "زحمة ${CarBidi.isolateLtr("< 25")}")
                            SpeedLegendDot(
            color = if (CarColors.IsLight) Color(0xFFEA580C) else Color(0xFFFF6D00),
            label = "بطيء ${CarBidi.isolateLtr("25-55")}"
        )
                            SpeedLegendDot(color = CarColors.Emerald, label = "سالك ${CarBidi.isolateLtr("55-100")}")
                            SpeedLegendDot(color = CarColors.Cyan, label = "سريع ${CarBidi.isolateLtr("> 100")}")
                        } else {
                            SpeedLegendDot(color = CarColors.Emerald, label = CarBidi.isolateLtr("< 60"))
                            SpeedLegendDot(color = CarColors.Cyan, label = CarBidi.isolateLtr("60-100"))
                            SpeedLegendDot(color = CarColors.Amber, label = CarBidi.isolateLtr("100-$overspeedThreshold"))
                            SpeedLegendDot(color = CarColors.Crimson, label = CarBidi.isolateLtr("> $overspeedThreshold"))
                        }
                    }
                }
            }

            // Loading spinner
            if (isLoading) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    color = CarColors.Surface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = CarColors.Cyan,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = "جاري تحميل إحداثيات المسار...",
                            style = Typography.bodyMedium,
                            color = CarColors.TextPrimary
                        )
                    }
                }
            } else if (routePoints.isEmpty()) {
                // Empty route / Missing GPS permission card
                Surface(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(20.dp)
                        .fillMaxWidth(),
                    color = CarColors.Surface.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CarColors.Border)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = CarMindIcons.RouteTrip,
                            contentDescription = null,
                            tint = CarColors.Cyan,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "لا توجد نقاط GPS محفوظة لهذه الرحلة",
                            style = Typography.titleMedium,
                            color = CarColors.TextPrimary
                        )
                        Text(
                            text = if (!hasLocationPermission) {
                                "لتسجيل مسار رحلاتك الحقيقية على الخريطة، اسمح لتطبيق CarMind بالوصول إلى الموقع الجغرافي (GPS) أثناء القيادة."
                            } else {
                                "قد تكون هذه الرحلة قديمة (> 30 يوماً فأُرشفت نقاطها لتوفير المساحة) أو مسجلة أثناء توقف GPS."
                            },
                            style = Typography.bodyMedium,
                            color = CarColors.TextSecondary
                        )
                        if (!hasLocationPermission) {
                            Button(
                                onClick = {
                                    locationPermissionLauncher.launch(ObdPermissions.requiredLocationPermissions())
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CarColors.Emerald,
                                    contentColor = CarColors.OnEmerald
                                )
                            ) {
                                Text(
                                    text = "تفعيل صلاحية الموقع (GPS)",
                                    style = Typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // Collapsible Bottom Trip Replay Controller
            if (routePoints.isNotEmpty() && currentPoint != null) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                    color = CarColors.Surface.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CarColors.Border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Header + Collapse/Expand toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatReplayClock(currentPoint.timestampMs),
                                    style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
                                    color = CarColors.Cyan
                                )
                                Text(
                                    text = "•",
                                    style = Typography.labelSmall,
                                    color = CarColors.TextMuted
                                )
                                Text(
                                    text = "${CarBidi.formatInt(safeIndex + 1)} / ${CarBidi.formatInt(routePoints.size)}",
                                    style = Typography.labelSmall,
                                    color = CarColors.TextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                if (currentPoint.eventType != TripRouteEventType.NONE) {
                                    val eventColor = when (currentPoint.eventType) {
                                        TripRouteEventType.HARD_BRAKE -> CarColors.Crimson
                                        TripRouteEventType.RAPID_ACCEL -> CarColors.Amber
                                        TripRouteEventType.SPEEDING -> CarColors.Crimson
                                        TripRouteEventType.NONE -> CarColors.Cyan
                                    }
                                    Surface(
                                        color = eventColor.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, eventColor.copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = currentPoint.eventType.titleArabic,
                                            style = Typography.labelSmall,
                                            color = eventColor,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = { isPlayerExpanded = !isPlayerExpanded },
                                modifier = Modifier.heightIn(min = 40.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = CarColors.SurfaceElevated,
                                border = BorderStroke(1.dp, CarColors.BorderSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPlayerExpanded) CarMindIcons.ChevronDown else CarMindIcons.ChevronUp,
                                        contentDescription = null,
                                        tint = CarColors.Cyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isPlayerExpanded) "طي" else "توسيع",
                                        style = Typography.labelSmall,
                                        color = CarColors.Cyan,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // Live Telemetry Strip at current replay point
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReplayMetricBox(
                                label = "السرعة",
                                value = CarBidi.formatInt(currentPoint.speedKmh),
                                unit = "km/h",
                                color = speedBandColor(currentPoint.speedKmh, overspeedThreshold, routeColorMode),
                                modifier = Modifier.weight(1f)
                            )
                            ReplayMetricBox(
                                label = "المحرك",
                                value = CarBidi.formatInt(currentPoint.rpm),
                                unit = "RPM",
                                color = CarColors.Cyan,
                                modifier = Modifier.weight(1f)
                            )
                            ReplayMetricBox(
                                label = "الحرارة",
                                value = CarBidi.formatInt(currentPoint.coolantTemp),
                                unit = "°C",
                                color = if (currentPoint.coolantTemp >= uiState.preferences.coolantAlertThresholdC) {
                                    CarColors.Crimson
                                } else {
                                    CarColors.Emerald
                                },
                                modifier = Modifier.weight(1f)
                            )
                            ReplayMetricBox(
                                label = "الكفاءة",
                                value = if (currentPoint.fuelEconomy > 0f) {
                                    CarBidi.formatDecimal(currentPoint.fuelEconomy, 1)
                                } else {
                                    "—"
                                },
                                unit = if (currentPoint.fuelEconomy > 0f) "km/L" else "",
                                color = CarColors.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        AnimatedVisibility(visible = isPlayerExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (routePoints.size >= 2) {
                                    Slider(
                                        value = safeIndex.toFloat(),
                                        onValueChange = { nextVal ->
                                            isPlaying = false
                                            currentPointIndex = nextVal.toInt().coerceIn(0, routePoints.lastIndex)
                                        },
                                        valueRange = 0f..routePoints.lastIndex.toFloat(),
                                        colors = SliderDefaults.colors(
                                            thumbColor = CarColors.Cyan,
                                            activeTrackColor = CarColors.Cyan,
                                            inactiveTrackColor = CarColors.BorderSubtle
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Play / Pause Button
                                    Button(
                                        onClick = {
                                            if (currentPointIndex >= routePoints.lastIndex && !isPlaying) {
                                                currentPointIndex = 0
                                            }
                                            isPlaying = !isPlaying
                                        },
                                        enabled = routePoints.size >= 2,
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isPlaying) CarColors.Amber else CarColors.Emerald,
                                            contentColor = if (isPlaying) CarColors.OnAmber else CarColors.OnEmerald
                                        )
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) CarMindIcons.Pause else CarMindIcons.PlaySimulator,
                                            contentDescription = if (isPlaying) "إيقاف مؤقت" else "تشغيل العرض",
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isPlaying) "إيقاف" else "إعادة العرض",
                                            style = Typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }

                                    // Speed Multiplier Chips (1x, 2x, 4x, 8x)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        listOf(1, 2, 4, 8).forEach { mult ->
                                            val active = playbackSpeed == mult
                                            Surface(
                                                onClick = { playbackSpeed = mult },
                                                modifier = Modifier.heightIn(min = 44.dp),
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (active) CarColors.Cyan.copy(alpha = 0.2f) else CarColors.Background,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (active) CarColors.Cyan else CarColors.BorderSubtle
                                                )
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = CarBidi.isolateLtr("${mult}x"),
                                                        style = Typography.labelMedium,
                                                        color = if (active) CarColors.Cyan else CarColors.TextSecondary,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Camera Follow toggle
                                    Surface(
                                        onClick = { followCamera = !followCamera },
                                        modifier = Modifier.heightIn(min = 44.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (followCamera) CarColors.EmeraldContainer else CarColors.Background,
                                        border = BorderStroke(
                                            1.dp,
                                            if (followCamera) CarColors.Emerald else CarColors.BorderSubtle
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "تتبّع",
                                                style = Typography.labelSmall,
                                                color = if (followCamera) CarColors.Emerald else CarColors.TextMuted,
                                                maxLines = 1,
                                                softWrap = false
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

@Composable
private fun SpeedLegendDot(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = Typography.labelSmall,
            color = CarColors.TextSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ReplayMetricBox(
    label: String,
    value: String,
    unit: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = CarColors.Background,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, CarColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = Typography.labelSmall,
                color = CarColors.TextMuted,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = value,
                style = CarTypography.NumericSmall.copy(fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                softWrap = false
            )
            if (unit.isNotBlank()) {
                Text(
                    text = CarBidi.isolateLtr(unit),
                    style = Typography.labelSmall,
                    color = CarColors.TextMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

private fun formatReplayClock(millis: Long): String {
    if (millis <= 0L) return "--:--"
    val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    return CarBidi.isolateLtr(fmt.format(Date(millis)))
}

private fun speedBandKey(
    speedKmh: Int,
    overspeedThreshold: Int,
    colorMode: RouteColorMode
): String = if (colorMode == RouteColorMode.TRAFFIC) {
    when {
        speedKmh < 25 -> "red"
        speedKmh < 55 -> "orange"
        speedKmh <= 100 -> "green"
        else -> "cyan"
    }
} else {
    when {
        speedKmh > overspeedThreshold -> "red"
        speedKmh >= 100 -> "amber"
        speedKmh >= 60 -> "cyan"
        else -> "green"
    }
}

private fun speedBandColor(
    speedKmh: Int,
    overspeedThreshold: Int,
    colorMode: RouteColorMode
): Color = if (colorMode == RouteColorMode.TRAFFIC) {
    when {
        speedKmh < 25 -> CarColors.Crimson
        speedKmh < 55 -> if (CarColors.IsLight) Color(0xFFEA580C) else Color(0xFFFF6D00)
        speedKmh <= 100 -> CarColors.Emerald
        else -> CarColors.Cyan
    }
} else {
    when {
        speedKmh > overspeedThreshold -> CarColors.Crimson
        speedKmh >= 100 -> CarColors.Amber
        speedKmh >= 60 -> CarColors.Cyan
        else -> CarColors.Emerald
    }
}

private fun installOrUpdateRouteLayers(
    style: Style,
    points: List<TripRoutePoint>,
    overspeedThresholdKmh: Int,
    colorMode: RouteColorMode,
    activePoint: TripRoutePoint?
) {
    val routeFeatures = ArrayList<Feature>(points.size)
    if (points.size >= 2) {
        for (i in 0 until points.lastIndex) {
            val a = points[i]
            val b = points[i + 1]
            val segSpeed = maxOf(a.speedKmh, b.speedKmh)
            val band = speedBandKey(segSpeed, overspeedThresholdKmh, colorMode)
            val line = LineString.fromLngLats(
                listOf(
                    Point.fromLngLat(a.lng, a.lat),
                    Point.fromLngLat(b.lng, b.lat)
                )
            )
            val feature = Feature.fromGeometry(line)
            feature.addStringProperty("band", band)
            routeFeatures.add(feature)
        }
    }
    val routeCollection = FeatureCollection.fromFeatures(routeFeatures)

    val markerFeatures = ArrayList<Feature>(16)
    if (points.isNotEmpty()) {
        val start = points.first()
        markerFeatures.add(
            Feature.fromGeometry(Point.fromLngLat(start.lng, start.lat)).apply {
                addStringProperty("kind", "start")
            }
        )
        if (points.size > 1) {
            val end = points.last()
            markerFeatures.add(
                Feature.fromGeometry(Point.fromLngLat(end.lng, end.lat)).apply {
                    addStringProperty("kind", "end")
                }
            )
        }
        points.forEach { pt ->
            val kind = when (pt.eventType) {
                TripRouteEventType.HARD_BRAKE -> "hard_brake"
                TripRouteEventType.RAPID_ACCEL -> "rapid_accel"
                TripRouteEventType.SPEEDING -> "speeding"
                TripRouteEventType.NONE -> null
            }
            if (kind != null) {
                markerFeatures.add(
                    Feature.fromGeometry(Point.fromLngLat(pt.lng, pt.lat)).apply {
                        addStringProperty("kind", kind)
                    }
                )
            }
        }
    }
    val markersCollection = FeatureCollection.fromFeatures(markerFeatures)

    val replayCollection = if (activePoint != null) {
        FeatureCollection.fromFeatures(
            listOf(Feature.fromGeometry(Point.fromLngLat(activePoint.lng, activePoint.lat)))
        )
    } else {
        FeatureCollection.fromFeatures(emptyList<Feature>())
    }

    val existingRouteSource = style.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID)
    if (existingRouteSource != null) {
        existingRouteSource.setGeoJson(routeCollection)
    } else {
        style.addSource(GeoJsonSource(ROUTE_SOURCE_ID, routeCollection))
    }

    val existingMarkersSource = style.getSourceAs<GeoJsonSource>(MARKERS_SOURCE_ID)
    if (existingMarkersSource != null) {
        existingMarkersSource.setGeoJson(markersCollection)
    } else {
        style.addSource(GeoJsonSource(MARKERS_SOURCE_ID, markersCollection))
    }

    val existingReplaySource = style.getSourceAs<GeoJsonSource>(REPLAY_SOURCE_ID)
    if (existingReplaySource != null) {
        existingReplaySource.setGeoJson(replayCollection)
    } else {
        style.addSource(GeoJsonSource(REPLAY_SOURCE_ID, replayCollection))
    }

    if (style.getLayer("carmind_route_casing") == null) {
        style.addLayer(
            LineLayer("carmind_route_casing", ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineWidth(8.5f),
                PropertyFactory.lineColor(AndroidColor.parseColor("#080C12")),
                PropertyFactory.lineOpacity(0.85f)
            )
        )
    }

    addBandLineLayer(style, "carmind_band_red", "red", "#FF3B5C")
    addBandLineLayer(style, "carmind_band_orange", "orange", "#FF6D00")
    addBandLineLayer(style, "carmind_band_amber", "amber", "#FFB300")
    addBandLineLayer(style, "carmind_band_green", "green", "#10B981")
    addBandLineLayer(style, "carmind_band_cyan", "cyan", "#00E5FF")

    addMarkerCircleLayer(style, "carmind_mk_rapid_accel", "rapid_accel", "#FFB300", 6.5f)
    addMarkerCircleLayer(style, "carmind_mk_hard_brake", "hard_brake", "#FF3B5C", 7.0f)
    addMarkerCircleLayer(style, "carmind_mk_speeding", "speeding", "#FF3B5C", 6.0f)
    addMarkerCircleLayer(style, "carmind_mk_start", "start", "#10B981", 8.5f)
    addMarkerCircleLayer(style, "carmind_mk_end", "end", "#FF3B5C", 8.5f)

    if (style.getLayer("carmind_replay_halo") == null) {
        style.addLayer(
            CircleLayer("carmind_replay_halo", REPLAY_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(15f),
                PropertyFactory.circleColor(AndroidColor.parseColor("#00E5FF")),
                PropertyFactory.circleOpacity(0.28f)
            )
        )
    }
    if (style.getLayer("carmind_replay_core") == null) {
        style.addLayer(
            CircleLayer("carmind_replay_core", REPLAY_SOURCE_ID).withProperties(
                PropertyFactory.circleRadius(8.0f),
                PropertyFactory.circleColor(AndroidColor.parseColor("#00E5FF")),
                PropertyFactory.circleStrokeWidth(2.8f),
                PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
            )
        )
    }
}

private fun addBandLineLayer(style: Style, layerId: String, bandKey: String, colorHex: String) {
    if (style.getLayer(layerId) != null) return
    style.addLayer(
        LineLayer(layerId, ROUTE_SOURCE_ID)
            .withProperties(
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineWidth(5.5f),
                PropertyFactory.lineColor(AndroidColor.parseColor(colorHex))
            )
            .withFilter(Expression.eq(Expression.get("band"), Expression.literal(bandKey)))
    )
}

private fun addMarkerCircleLayer(
    style: Style,
    layerId: String,
    kindKey: String,
    colorHex: String,
    radius: Float
) {
    if (style.getLayer(layerId) != null) return
    style.addLayer(
        CircleLayer(layerId, MARKERS_SOURCE_ID)
            .withProperties(
                PropertyFactory.circleRadius(radius),
                PropertyFactory.circleColor(AndroidColor.parseColor(colorHex)),
                PropertyFactory.circleStrokeWidth(2.0f),
                PropertyFactory.circleStrokeColor(AndroidColor.WHITE)
            )
            .withFilter(Expression.eq(Expression.get("kind"), Expression.literal(kindKey)))
    )
}

private fun fitCameraToRoute(
    map: MapLibreMap,
    points: List<TripRoutePoint>,
    bottomPadPx: Int
) {
    if (points.isEmpty()) return
    val distinctCoords = points.distinctBy {
        "${String.format(Locale.US, "%.5f", it.lat)},${String.format(Locale.US, "%.5f", it.lng)}"
    }
    if (distinctCoords.size < 2) {
        val single = distinctCoords.first()
        map.animateCamera(
            CameraUpdateFactory.newLatLngZoom(LatLng(single.lat, single.lng), 15.0),
            450
        )
        return
    }
    val builder = LatLngBounds.Builder()
    points.forEach { pt -> builder.include(LatLng(pt.lat, pt.lng)) }
    val bounds = builder.build()
    map.animateCamera(
        CameraUpdateFactory.newLatLngBounds(bounds, 72, 180, 72, bottomPadPx),
        500
    )
}

private fun buildOsmStandardStyleJson(): String = """
{
  "version": 8,
  "name": "CarMind Standard",
  "sources": {
    "osm-standard": {
      "type": "raster",
      "tiles": [
        "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
      ],
      "tileSize": 256,
      "maxzoom": 19,
      "attribution": "OpenStreetMap"
    }
  },
  "layers": [
    {
      "id": "bg",
      "type": "background",
      "paint": { "background-color": "#111827" }
    },
    {
      "id": "osm-tiles",
      "type": "raster",
      "source": "osm-standard"
    }
  ]
}
""".trimIndent()

private fun buildOfflineCanvasStyleJson(): String = """
{
  "version": 8,
  "name": "CarMind Offline",
  "sources": {},
  "layers": [
    {
      "id": "bg",
      "type": "background",
      "paint": { "background-color": "#0D1117" }
    }
  ]
}
""".trimIndent()
