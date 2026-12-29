package com.hussain.carmind.ui.screens.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hussain.carmind.data.dashboard.ThemeStylePackage
import com.hussain.carmind.data.dashboard.ThemeStyleShareCodec
import com.hussain.carmind.domain.dashboard.DashboardPage
import com.hussain.carmind.domain.dashboard.StyleCopyFlags
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.common.QrCodeHelper
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.Typography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class PainterTargetMode(val titleArabic: String) {
    SINGLE("عداد واحد"),
    MULTIPLE("عدة عدادات محددة"),
    ALL_PAGE("كل عدادات الصفحة"),
    ALL_PAGES("كل صفحات الطبلون")
}

/**
 * Widget Format Painter (`"نسخ تنسيق العداد"`): granular attribute checkboxes + flexible target selection.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetFormatPainterDialog(
    sourceWidget: WidgetConfig,
    currentPage: DashboardPage,
    onDismiss: () -> Unit,
    onApply: (
        flags: StyleCopyFlags,
        targetWidgetIds: Set<String>,
        applyToAllPages: Boolean
    ) -> Unit
) {
    var copyColors by remember { mutableStateOf(true) }
    var copyFonts by remember { mutableStateOf(true) }
    var copySizes by remember { mutableStateOf(true) }
    var copyScaleAndStats by remember { mutableStateOf(true) }
    var copyDisplayStyle by remember { mutableStateOf(false) }

    val candidateTargets = remember(currentPage.widgets, sourceWidget.id) {
        currentPage.widgets.filter {
            it.id != sourceWidget.id && it.style.displayStyle != WidgetDisplayStyle.EMPTY_SPACE
        }
    }

    var targetMode by remember { mutableStateOf(PainterTargetMode.ALL_PAGE) }
    var selectedIds by remember(sourceWidget.id) {
        mutableStateOf(
            candidateTargets.firstOrNull()?.id?.let(::setOf).orEmpty()
        )
    }

    val allChecked = copyColors && copyFonts && copySizes && copyScaleAndStats
    val anyCategorySelected = copyColors || copyFonts || copySizes || copyScaleAndStats || copyDisplayStyle
    val canConfirm = anyCategorySelected && when (targetMode) {
        PainterTargetMode.SINGLE, PainterTargetMode.MULTIPLE -> selectedIds.isNotEmpty()
        PainterTargetMode.ALL_PAGE, PainterTargetMode.ALL_PAGES -> true
    }

    RtlDialogShell(
        titleArabic = "نسخ تنسيق العداد",
        subtitleArabic = "اختر العناصر المراد نسخها ثم حدّد العدادات المستهدفة",
        onDismiss = onDismiss,
        maxWidthDp = 520,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("إلغاء", maxLines = 1, softWrap = false)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val flags = StyleCopyFlags(
                            colors = copyColors,
                            fonts = copyFonts,
                            sizesAndThickness = copySizes,
                            scaleAndStats = copyScaleAndStats,
                            includeDisplayStyle = copyDisplayStyle
                        )
                        val resolvedIds = when (targetMode) {
                            PainterTargetMode.SINGLE -> selectedIds.take(1).toSet()
                            PainterTargetMode.MULTIPLE -> selectedIds
                            PainterTargetMode.ALL_PAGE,
                            PainterTargetMode.ALL_PAGES -> emptySet()
                        }
                        onApply(
                            flags,
                            resolvedIds,
                            targetMode == PainterTargetMode.ALL_PAGES
                        )
                    },
                    enabled = canConfirm,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) {
                    Text("لصق التنسيق", maxLines = 1, softWrap = false)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "1) الخصائص المراد نسخها",
                style = Typography.titleMedium,
                color = CarColors.TextPrimary
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CarColors.SurfaceElevated,
                border = BorderStroke(1.dp, CarColors.BorderSubtle)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    PainterCheckboxRow(
                        label = "الكل (الألوان + الخطوط + الأحجام + التدريج والإحصاءات)",
                        checked = allChecked,
                        highlight = true,
                        onCheckedChange = { v ->
                            copyColors = v
                            copyFonts = v
                            copySizes = v
                            copyScaleAndStats = v
                        }
                    )
                    HorizontalDivider(color = CarColors.BorderSubtle)
                    PainterCheckboxRow("الألوان (الإطار، الخلفية، المؤشر، التلوين الديناميكي)", copyColors) { copyColors = it }
                    PainterCheckboxRow("الخطوط (خط الأرقام + خط العنوان + المحاذاة)", copyFonts) { copyFonts = it }
                    PainterCheckboxRow("الأحجام والسماكة (الخطوط، السماكة، الزوايا، الارتفاع)", copySizes) { copySizes = it }
                    PainterCheckboxRow("التدريج والإحصاءات (أرقام التدريج، ×1000، Min/Avg/Max)", copyScaleAndStats) { copyScaleAndStats = it }
                    PainterCheckboxRow("شكل العداد أيضاً (${sourceWidget.style.displayStyle.titleArabic})", copyDisplayStyle) { copyDisplayStyle = it }
                }
            }

            HorizontalDivider(color = CarColors.BorderSubtle)

            Text(
                text = "2) لصق التنسيق على:",
                style = Typography.titleMedium,
                color = CarColors.TextPrimary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PainterTargetMode.entries.forEach { mode ->
                    val selected = targetMode == mode
                    Surface(
                        onClick = {
                            targetMode = mode
                            if (mode == PainterTargetMode.SINGLE && selectedIds.size > 1) {
                                selectedIds = selectedIds.take(1).toSet()
                            } else if (mode == PainterTargetMode.SINGLE && selectedIds.isEmpty()) {
                                selectedIds = candidateTargets.firstOrNull()?.id?.let(::setOf).orEmpty()
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CarColors.CyanContainer else CarColors.SurfaceElevated,
                        border = BorderStroke(
                            if (selected) 1.4.dp else 1.dp,
                            if (selected) CarColors.Cyan else CarColors.BorderSubtle
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.titleArabic,
                                style = Typography.labelLarge,
                                color = if (selected) CarColors.Cyan else CarColors.TextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (targetMode == PainterTargetMode.SINGLE || targetMode == PainterTargetMode.MULTIPLE) {
                if (candidateTargets.isEmpty()) {
                    Text(
                        text = "لا توجد عدادات أخرى في هذه الصفحة.",
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CarColors.SurfaceElevated,
                        border = BorderStroke(1.dp, CarColors.BorderSubtle)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            candidateTargets.forEach { target ->
                                val meta = remember(target.sensorId) { SensorCatalog.findMetadata(target.sensorId) }
                                val label = target.customTitle?.takeIf { it.isNotBlank() }
                                    ?: meta?.titleArabic
                                    ?: target.sensorId
                                val checked = target.id in selectedIds
                                PainterCheckboxRow(
                                    label = "$label • ${target.style.displayStyle.titleArabic}",
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedIds = if (targetMode == PainterTargetMode.SINGLE) {
                                            setOf(target.id)
                                        } else {
                                            if (isChecked) selectedIds + target.id else selectedIds - target.id
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PainterCheckboxRow(
    label: String,
    checked: Boolean,
    highlight: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = CarColors.Cyan)
        )
        Text(
            text = label,
            style = if (highlight) Typography.titleMedium.copy(fontWeight = FontWeight.Bold) else Typography.bodyMedium,
            color = if (highlight && checked) CarColors.Cyan else CarColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun SaveCustomPresetDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirmSave: (String) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    RtlDialogShell(
        titleArabic = "حفظ كقالب شخصي",
        subtitleArabic = "سيُحفظ داخل فئة «قوالبي الخاصة» لاستخدامه لاحقاً",
        onDismiss = onDismiss,
        maxWidthDp = 440,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("إلغاء", maxLines = 1, softWrap = false) }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onConfirmSave(name.trim()) },
                    enabled = name.trim().isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) { Text("حفظ القالب", maxLines = 1, softWrap = false) }
            }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(40) },
            label = { Text("اسم القالب الشخصي") },
            placeholder = { Text("مثال: طبلون السفر الليلي") },
            singleLine = true,
            colors = carOutlinedFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun RenameCustomPresetDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirmRename: (String) -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    RtlDialogShell(
        titleArabic = "إعادة تسمية القالب",
        subtitleArabic = currentName,
        onDismiss = onDismiss,
        maxWidthDp = 440,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("إلغاء", maxLines = 1, softWrap = false) }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onConfirmRename(name.trim()) },
                    enabled = name.trim().isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    )
                ) { Text("حفظ الاسم", maxLines = 1, softWrap = false) }
            }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(40) },
            label = { Text("الاسم الجديد") },
            singleLine = true,
            colors = carOutlinedFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * 3-Way Export / Import / Share dialog:
 * 1. Clipboard compact JSON (`"نسخ كود الثيم"` / `"لصق كود الثيم"`)
 * 2. `.carmind.json` File Backup via Android SAF (`CreateDocument` / `OpenDocument`)
 * 3. Offline QR Code (generate, share, scan via camera photo, or import from gallery image)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeStyleShareDialog(
    themeAndGlobalPackage: ThemeStylePackage,
    fullPageAndThemePackage: ThemeStylePackage,
    onDismiss: () -> Unit,
    onImportPayload: (rawPayload: String, importPage: Boolean, importThemeAndGlobal: Boolean) -> Unit,
    onShowNotice: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var includeCurrentPage by remember { mutableStateOf(false) }
    var pasteInput by remember { mutableStateOf("") }
    var parsedPreview by remember { mutableStateOf<ThemeStylePackage?>(null) }
    var parseError by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val activePackage = if (includeCurrentPage) fullPageAndThemePackage else themeAndGlobalPackage
    val compactJson = remember(activePackage) { ThemeStyleShareCodec.toJson(activePackage) }
    val qrPayload = remember(activePackage) { ThemeStyleShareCodec.encodeForQr(activePackage) }

    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(qrPayload) {
        qrBitmap = withContext(Dispatchers.Default) {
            QrCodeHelper.generateQrBitmap(qrPayload, sizePx = 640)
        }
    }

    fun inspectImportedText(raw: String) {
        val result = ThemeStyleShareCodec.fromJsonOrQrString(raw)
        result.onSuccess { pkg ->
            pasteInput = raw.trim()
            parsedPreview = pkg
            parseError = null
        }.onFailure { err ->
            parsedPreview = null
            parseError = err.message ?: "تعذّر قراءة حزمة الثيم."
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(compactJson.toByteArray(Charsets.UTF_8))
                            out.flush()
                        } ?: error("openOutputStream null")
                        true
                    }.getOrDefault(false)
                }
                onShowNotice(if (ok) "تم تصدير ملف .carmind.json بنجاح." else "تعذّر حفظ ملف الثيم.")
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val out = java.io.ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            var total = 0
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                total += read
                                if (total > MAX_THEME_IMPORT_BYTES) return@use null
                                out.write(buf, 0, read)
                            }
                            out.toString(Charsets.UTF_8.name())
                        }
                    }.getOrNull()
                }
                if (raw.isNullOrBlank()) {
                    parseError = "تعذّر قراءة الملف المحدد أو تجاوز الحد المسموح (512 KB)."
                } else {
                    inspectImportedText(raw)
                }
            }
        }
    }

    val importQrGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) { QrCodeHelper.decodeQrFromUri(context, uri) }
                if (decoded.isNullOrBlank()) {
                    parseError = "لم يتم العثور على رمز QR واضح في الصورة."
                } else {
                    inspectImportedText(decoded)
                }
            }
        }
    }

    val scanQrCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) { QrCodeHelper.decodeQrFromUri(context, uri) }
                if (decoded.isNullOrBlank()) {
                    parseError = "تعذّر قراءة رمز QR من الصورة — جرّب الاقتراب وتثبيت الكاميرا."
                } else {
                    inspectImportedText(decoded)
                }
            }
        }
    }

    RtlDialogShell(
        titleArabic = "نسخ ومشاركة ثيم الطبلون",
        subtitleArabic = "الحافظة JSON • ملف .carmind.json • رمز QR بدون إنترنت",
        onDismiss = onDismiss,
        maxWidthDp = 560
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Package content toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { includeCurrentPage = false },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (!includeCurrentPage) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (!includeCurrentPage) CarColors.Cyan else CarColors.BorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = "الثيم والخطوط فقط",
                            style = Typography.labelLarge,
                            color = if (!includeCurrentPage) CarColors.Cyan else CarColors.TextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Surface(
                    onClick = { includeCurrentPage = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (includeCurrentPage) CarColors.CyanContainer else CarColors.SurfaceElevated,
                    border = BorderStroke(1.dp, if (includeCurrentPage) CarColors.Cyan else CarColors.BorderSubtle)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = "الثيم + الصفحة الحالية",
                            style = Typography.labelLarge,
                            color = if (includeCurrentPage) CarColors.Cyan else CarColors.TextPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // 1) Clipboard JSON
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CarColors.SurfaceElevated,
                border = BorderStroke(1.dp, CarColors.BorderSubtle)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("1) كود الثيم عبر الحافظة (JSON)", style = Typography.titleMedium, color = CarColors.TextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("CarMind Theme", compactJson))
                                onShowNotice("تم نسخ كود الثيم إلى الحافظة.")
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CarColors.Cyan,
                                contentColor = CarColors.OnAccent
                            )
                        ) {
                            Icon(CarMindIcons.Copy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("نسخ كود الثيم", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val text = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                if (text.isBlank()) {
                                    parseError = "الحافظة فارغة."
                                } else {
                                    inspectImportedText(text)
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("لصق كود الثيم", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // 2) SAF .carmind.json File
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CarColors.SurfaceElevated,
                border = BorderStroke(1.dp, CarColors.BorderSubtle)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("2) تصدير / استيراد ملف (.carmind.json)", style = Typography.titleMedium, color = CarColors.TextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val safeName = activePackage.packageName
                                    .replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF_-]+"), "_")
                                    .ifBlank { "theme" }
                                exportFileLauncher.launch("$safeName.carmind.json")
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("تصدير ملف", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("استيراد ملف", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            // 3) Offline QR Code
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CarColors.SurfaceElevated,
                border = BorderStroke(1.dp, CarColors.BorderSubtle)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "3) رمز QR بدون إنترنت (جوال ⇄ شاشة السيارة)",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val bmp = qrBitmap
                    if (bmp != null) {
                        Box(
                            modifier = Modifier
                                .size(210.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "رمز QR للثيم",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(194.dp)
                            )
                        }
                        Text(
                            text = "حجم الحزمة المضغوطة: ${qrPayload.length} حرف",
                            style = Typography.labelSmall,
                            color = CarColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CarColors.Background),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "الحزمة كبيرة جداً على QR — اختر «الثيم والخطوط فقط» أو استخدم تصدير ملف .carmind.json",
                                style = Typography.labelSmall,
                                color = CarColors.Amber,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (bmp != null) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        QrCodeHelper.shareQrBitmapOnIo(context, bmp, activePackage.packageName)
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("مشاركة QR", maxLines = 1, softWrap = false)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val uri = withContext(Dispatchers.IO) {
                                        QrCodeHelper.createCameraCaptureUri(context)
                                    }
                                    if (uri != null) {
                                        pendingCameraUri = uri
                                        runCatching { scanQrCameraLauncher.launch(uri) }
                                            .onFailure {
                                                pendingCameraUri = null
                                                parseError = "تعذّر فتح الكاميرا على هذا الجهاز."
                                            }
                                    } else {
                                        parseError = "تعذّر تجهيز ملف الكاميرا المؤقت."
                                    }
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("مسح QR بالكاميرا", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { importQrGalleryLauncher.launch("image/*") },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("QR من صورة", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            if (parseError != null) {
                Surface(
                    color = CarColors.CrimsonContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CarColors.Crimson.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = parseError.orEmpty(),
                        style = Typography.bodyMedium,
                        color = CarColors.Crimson,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            parsedPreview?.let { pkg ->
                Surface(
                    color = CarColors.EmeraldContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CarColors.Emerald.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "جاهز للاستيراد: ${pkg.packageName}",
                            style = Typography.titleMedium,
                            color = CarColors.Emerald
                        )
                        val summary = buildList {
                            if (pkg.selectedThemeId != null || pkg.customThemeConfig != null) add("ثيم ألوان")
                            if (pkg.appFontStyle != null) add("خط ${pkg.appFontStyle.shortTitleArabic}")
                            if (pkg.gaugeSmoothness != null) add("نعومة ${pkg.gaugeSmoothness.titleArabic}")
                            pkg.page?.let { add("صفحة «${it.title}» (${it.widgets.size} عداد)") }
                        }.joinToString(" • ")
                        if (summary.isNotEmpty()) {
                            Text(text = summary, style = Typography.bodyMedium, color = CarColors.TextPrimary)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onImportPayload(pasteInput, true, true)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CarColors.Emerald,
                                    contentColor = CarColors.OnEmerald
                                )
                            ) {
                                Text(
                                    text = if (pkg.page != null) "استيراد الكل" else "تطبيق الثيم",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (pkg.page != null) {
                                OutlinedButton(
                                    onClick = {
                                        onImportPayload(pasteInput, true, false)
                                        onDismiss()
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("الصفحة فقط", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val MAX_THEME_IMPORT_BYTES = 512 * 1024
