package com.hussain.carmind.ui.common

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Offline QR Code generator and decoder built on `com.google.zxing:core` (zero network access).
 */
object QrCodeHelper {

    private const val MAX_DECODE_DIMENSION_PX = 1280

    fun generateQrBitmap(payload: String, sizePx: Int = 640): Bitmap? {
        if (payload.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
                EncodeHintType.MARGIN to 2,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val w = matrix.width
            val h = matrix.height
            val pixels = IntArray(w * h)
            for (y in 0 until h) {
                val rowOffset = y * w
                for (x in 0 until w) {
                    pixels[rowOffset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, w, 0, 0, w, h)
            }
        }.getOrNull()
    }

    fun decodeQrFromBitmap(rawBitmap: Bitmap): String? {
        var ownedScaled: Bitmap? = null
        val target = if (maxOf(rawBitmap.width, rawBitmap.height) > MAX_DECODE_DIMENSION_PX) {
            val ratio = MAX_DECODE_DIMENSION_PX.toFloat() / maxOf(rawBitmap.width, rawBitmap.height).toFloat()
            val nw = (rawBitmap.width * ratio).toInt().coerceAtLeast(1)
            val nh = (rawBitmap.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rawBitmap, nw, nh, true).also {
                if (it !== rawBitmap) ownedScaled = it
            }
        } else {
            rawBitmap
        }
        return try {
            val w = target.width
            val h = target.height
            val intArray = IntArray(w * h)
            target.getPixels(intArray, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, intArray)
            val hints = mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true,
                DecodeHintType.CHARACTER_SET to "UTF-8"
            )
            val reader = MultiFormatReader().apply { setHints(hints) }
            runCatching {
                try {
                    reader.decode(BinaryBitmap(HybridBinarizer(source))).text
                } catch (_: Exception) {
                    reader.reset()
                    reader.decode(BinaryBitmap(HybridBinarizer(source.invert()))).text
                }
            }.getOrNull()
        } finally {
            ownedScaled?.takeIf { !it.isRecycled }?.recycle()
        }
    }

    fun decodeQrFromUri(context: Context, uri: Uri): String? = runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        while (maxOf(rawW / sampleSize, rawH / sampleSize) > MAX_DECODE_DIMENSION_PX) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null
        try {
            decodeQrFromBitmap(bitmap)
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }.getOrNull()

    fun createCameraCaptureUri(context: Context): Uri? = runCatching {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "carmind_qr_scan.jpg")
        if (file.exists()) file.delete()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()

    suspend fun shareQrBitmapOnIo(context: Context, bitmap: Bitmap, title: String) {
        val uri = withContext(Dispatchers.IO) {
            runCatching {
                val appContext = context.applicationContext
                val dir = File(appContext.cacheDir, "shared").apply { mkdirs() }
                val file = File(dir, "carmind_theme_qr.png")
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    out.flush()
                }
                FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
            }.getOrNull()
        } ?: return

        withContext(Dispatchers.Main) {
            runCatching {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(intent, "مشاركة رمز QR لثيم CarMind").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }
    }

    fun shareQrBitmap(context: Context, bitmap: Bitmap, title: String) {
        runCatching {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val file = File(dir, "carmind_theme_qr.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "مشاركة رمز QR لثيم CarMind").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
