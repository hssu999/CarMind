package com.hussain.carmind.data.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build
import com.hussain.carmind.domain.obd.ObdError
import com.hussain.carmind.domain.obd.ObdException
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Standard and clone ELM327 / Vgate / OBDLink / Nordic UART BLE GATT service & characteristic UUIDs.
 */
object BleObdProfiles {

    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")

    // 1. FFF0 (Very common Chinese ELM327 BLE / Vgate / Viecar)
    val SERVICE_FFF0: UUID = UUID.fromString("0000FFF0-0000-1000-8000-00805F9B34FB")
    val CHAR_FFF1_NOTIFY: UUID = UUID.fromString("0000FFF1-0000-1000-8000-00805F9B34FB")
    val CHAR_FFF2_WRITE: UUID = UUID.fromString("0000FFF2-0000-1000-8000-00805F9B34FB")

    // 2. FFE0 (HM-10 / CC2541 BLE ELM327 clones)
    val SERVICE_FFE0: UUID = UUID.fromString("0000FFE0-0000-1000-8000-00805F9B34FB")
    val CHAR_FFE1: UUID = UUID.fromString("0000FFE1-0000-1000-8000-00805F9B34FB")

    // 3. 18F0 (Vgate iCar Pro / vLinker BLE)
    val SERVICE_18F0: UUID = UUID.fromString("000018F0-0000-1000-8000-00805F9B34FB")
    val CHAR_2AF0_NOTIFY: UUID = UUID.fromString("00002AF0-0000-1000-8000-00805F9B34FB")
    val CHAR_2AF1_WRITE: UUID = UUID.fromString("00002AF1-0000-1000-8000-00805F9B34FB")

    // 4. e7810a71... (Vgate / Carista / OBDLink CX BLE)
    val SERVICE_E781: UUID = UUID.fromString("E7810A71-73AE-499D-8C15-FAA9AEF0C3F2")
    val CHAR_BEF8: UUID = UUID.fromString("BEF8D6C9-9C21-4C9E-B632-BD58C1009F9F")

    // 5. Nordic UART Service (NUS)
    val SERVICE_NUS: UUID = UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
    val CHAR_NUS_WRITE: UUID = UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E")
    val CHAR_NUS_NOTIFY: UUID = UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E")

    private val IGNORED_GENERIC_SERVICES: Set<UUID> = setOf(
        UUID.fromString("00001800-0000-1000-8000-00805F9B34FB"), // Generic Access
        UUID.fromString("00001801-0000-1000-8000-00805F9B34FB"), // Generic Attribute
        UUID.fromString("0000180A-0000-1000-8000-00805F9B34FB")  // Device Information
    )

    private val KNOWN_OBD_SERVICE_UUIDS: Set<UUID> = setOf(
        SERVICE_FFF0,
        SERVICE_FFE0,
        SERVICE_18F0,
        SERVICE_FFF0,
        SERVICE_FFE0,
        SERVICE_E781,
        SERVICE_NUS
    )

    data class MatchedCharacteristics(
        val profileName: String,
        val serviceUuid: UUID,
        val notifyCharacteristic: BluetoothGattCharacteristic,
        val writeCharacteristic: BluetoothGattCharacteristic
    )

    fun isKnownObdServiceUuid(uuid: UUID): Boolean = uuid in KNOWN_OBD_SERVICE_UUIDS

    fun findCharacteristics(gatt: BluetoothGatt): MatchedCharacteristics? {
        // 1. Service 18F0 (Vgate / vLinker primary GATT UART: Notify 2AF0, Write 2AF1)
        gatt.getService(SERVICE_18F0)?.let { service ->
            val c2af0 = service.getCharacteristic(CHAR_2AF0_NOTIFY)
            val c2af1 = service.getCharacteristic(CHAR_2AF1_WRITE)
            val notify = c2af0?.takeIf(::isNotifiable) ?: c2af1?.takeIf(::isNotifiable)
            val write = c2af1?.takeIf(::isWritable) ?: c2af0?.takeIf(::isWritable)
            if (notify != null && write != null) {
                return MatchedCharacteristics("18F0 (vLinker/Vgate)", SERVICE_18F0, notify, write)
            }
        }

        // 2. Service FFF0 (Vgate / ELM327 BLE: Notify FFF1, Write FFF2)
        gatt.getService(SERVICE_FFF0)?.let { service ->
            val fff1 = service.getCharacteristic(CHAR_FFF1_NOTIFY)
            val fff2 = service.getCharacteristic(CHAR_FFF2_WRITE)
            val notify = fff1?.takeIf(::isNotifiable) ?: fff2?.takeIf(::isNotifiable)
            val write = fff2?.takeIf(::isWritable) ?: fff1?.takeIf(::isWritable)
            if (notify != null && write != null) {
                return MatchedCharacteristics("FFF0", SERVICE_FFF0, notify, write)
            }
        }

        // 3. Service FFE0 (ELM327 HM-10 compatible: Notify & Write FFE1)
        gatt.getService(SERVICE_FFE0)?.let { service ->
            val ffe1 = service.getCharacteristic(CHAR_FFE1)
            if (ffe1 != null && isNotifiable(ffe1) && isWritable(ffe1)) {
                return MatchedCharacteristics("FFE0", SERVICE_FFE0, ffe1, ffe1)
            }
        }

        // 4. Service e7810a71... (Char: bef8d6c9...)
        gatt.getService(SERVICE_E781)?.let { service ->
            val char = service.getCharacteristic(CHAR_BEF8)
            if (char != null && isNotifiable(char) && isWritable(char)) {
                return MatchedCharacteristics("E781", SERVICE_E781, char, char)
            }
        }

        // 5. Nordic UART Service (Write: 6e400002, Notify: 6e400003)
        gatt.getService(SERVICE_NUS)?.let { service ->
            val write = service.getCharacteristic(CHAR_NUS_WRITE)?.takeIf(::isWritable)
            val notify = service.getCharacteristic(CHAR_NUS_NOTIFY)?.takeIf(::isNotifiable)
            if (notify != null && write != null) {
                return MatchedCharacteristics("Nordic UART", SERVICE_NUS, notify, write)
            }
        }

        // 6. Dynamic fallback discovery: skip 1800 / 1801 / 180A and find Notify/Indicate + Write/WriteNoResp
        val candidateServices = gatt.services.orEmpty().filter { it.uuid !in IGNORED_GENERIC_SERVICES }
        for (service in candidateServices) {
            val chars = service.characteristics.orEmpty()
            val notify = chars.firstOrNull(::isNotifiable)
            val write = chars.firstOrNull(::isWritable)
            if (notify != null && write != null) {
                val shortId = service.uuid.toString().substring(0, 8).uppercase()
                return MatchedCharacteristics("Dynamic-$shortId", service.uuid, notify, write)
            }
        }

        // Cross-service fallback if notify & write live on separate custom services
        val anyNotify = candidateServices.asSequence()
            .flatMap { it.characteristics.orEmpty().asSequence() }
            .firstOrNull(::isNotifiable)
        val anyWrite = candidateServices.asSequence()
            .flatMap { it.characteristics.orEmpty().asSequence() }
            .firstOrNull(::isWritable)
        if (anyNotify != null && anyWrite != null) {
            val svcUuid = anyNotify.service?.uuid ?: candidateServices.first().uuid
            val shortId = svcUuid.toString().substring(0, 8).uppercase()
            return MatchedCharacteristics("Dynamic-$shortId", svcUuid, anyNotify, anyWrite)
        }

        return null
    }

    private fun isNotifiable(characteristic: BluetoothGattCharacteristic): Boolean =
        (characteristic.properties and
            (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0

    private fun isWritable(characteristic: BluetoothGattCharacteristic): Boolean =
        (characteristic.properties and
            (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
}

/**
 * Bluetooth 4.0 LE (BLE GATT) transport implementing [ObdTransport] using built-in Android SDK
 * `BluetoothGatt` APIs with full Android 8..15 (`minSdk 26`..`targetSdk 35`) compatibility.
 */
class BleGattObdTransport(
    context: Context,
    private val device: BluetoothDevice,
    private val ioDispatcher: CoroutineDispatcher,
    private val onLog: (step: String, outcome: String, isError: Boolean, isSuccess: Boolean) -> Unit
) : ObdTransport {

    private val appContext = context.applicationContext
    override val transportName: String = "BLE GATT"

    private val gattLock = Any()
    private val handshakeLock = Any()
    private val writeLock = Any()
    private val rxLock = Any()

    @Volatile
    private var activeGatt: BluetoothGatt? = null
    @Volatile
    private var isClosed = false
    @Volatile
    private var ready = false
    @Volatile
    private var notifyCharacteristic: BluetoothGattCharacteristic? = null
    @Volatile
    private var writeCharacteristic: BluetoothGattCharacteristic? = null
    @Volatile
    private var notifyUuid: UUID? = null
    @Volatile
    private var maxChunkBytes: Int = DEFAULT_BLE_CHUNK_BYTES
    @Volatile
    private var negotiatedMtu: Int = DEFAULT_ATT_MTU
    @Volatile
    private var matchedProfileName: String = ""

    private var connectDeferred: CompletableDeferred<Int>? = null
    private var servicesDeferred: CompletableDeferred<Int>? = null
    private var mtuDeferred: CompletableDeferred<Int>? = null
    private var descriptorDeferred: CompletableDeferred<Int>? = null

    private var activeWriteDeferred: CompletableDeferred<Int>? = null
    private var activeResponseDeferred: CompletableDeferred<String>? = null
    private val rxBuffer = StringBuilder()

    override val isConnected: Boolean
        get() = ready && !isClosed && activeGatt != null

    override val transportDetail: String
        get() = if (matchedProfileName.isNotBlank()) {
            "BLE $matchedProfileName (MTU=$negotiatedMtu)"
        } else {
            "BLE GATT"
        }

    private val gattCallback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (isClosed || activeGatt !== gatt) {
                safeDisconnectAndClose(gatt)
                return
            }

            if (status != BluetoothGatt.GATT_SUCCESS) {
                ready = false
                synchronized(handshakeLock) {
                    connectDeferred?.complete(status)
                    servicesDeferred?.complete(status)
                    descriptorDeferred?.complete(status)
                }
                failInFlightCommand("BLE GATT error status=$status")
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    synchronized(handshakeLock) {
                        connectDeferred?.complete(BluetoothGatt.GATT_SUCCESS)
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    ready = false
                    synchronized(handshakeLock) {
                        connectDeferred?.complete(GATT_DISCONNECTED_STATUS)
                        servicesDeferred?.complete(GATT_DISCONNECTED_STATUS)
                        descriptorDeferred?.complete(GATT_DISCONNECTED_STATUS)
                    }
                    failInFlightCommand("BLE GATT disconnected")
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (activeGatt !== gatt) return
            synchronized(handshakeLock) {
                servicesDeferred?.complete(status)
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (activeGatt !== gatt) return
            synchronized(handshakeLock) {
                mtuDeferred?.complete(if (status == BluetoothGatt.GATT_SUCCESS) mtu else DEFAULT_ATT_MTU)
            }
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (activeGatt !== gatt) return
            synchronized(handshakeLock) {
                descriptorDeferred?.complete(status)
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (activeGatt !== gatt) return
            synchronized(writeLock) {
                activeWriteDeferred?.complete(status)
            }
        }

        // Android 13+ (API 33+)
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (activeGatt === gatt && characteristic.uuid == notifyUuid) {
                handleIncomingBytes(value)
            }
        }

        // Android 8.0–12 (API 26–32)
        @Deprecated("Deprecated in Java")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU &&
                activeGatt === gatt &&
                characteristic.uuid == notifyUuid
            ) {
                val payload = characteristic.value ?: return
                handleIncomingBytes(payload)
            }
        }
    }

    /**
     * Opens the BLE GATT link, negotiates MTU 512 (falling back cleanly to 20-byte chunking),
     * resolves ELM327 characteristics, and enables CCCD notifications.
     */
    @SuppressLint("MissingPermission")
    suspend fun connect(isCancelled: () -> Boolean): Unit = withContext(ioDispatcher) {
        var lastError: IOException? = null

        try {
            for (attempt in 0..1) {
            if (isCancelled() || isClosed || !currentCoroutineContext().isActive) {
                throw CancellationException("BLE connection cancelled")
            }

            val connDeferred = CompletableDeferred<Int>()
            val svcDeferred = CompletableDeferred<Int>()
            val mDeferred = CompletableDeferred<Int>()
            val descDeferred = CompletableDeferred<Int>()
            synchronized(handshakeLock) {
                connectDeferred = connDeferred
                servicesDeferred = svcDeferred
                mtuDeferred = mDeferred
                descriptorDeferred = descDeferred
            }
            ready = false
            maxChunkBytes = DEFAULT_BLE_CHUNK_BYTES
            negotiatedMtu = DEFAULT_ATT_MTU

            val gatt = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
                } else {
                    @Suppress("DEPRECATION")
                    device.connectGatt(appContext, false, gattCallback)
                }
            } catch (sec: SecurityException) {
                throw sec
            } catch (e: Exception) {
                null
            }

            if (gatt == null) {
                val msg = "connectGatt returned null"
                onLog("BLE GATT", "فشل: $msg", true, false)
                throw IOException(msg)
            }

            synchronized(gattLock) {
                if (isClosed || isCancelled()) {
                    runCatching { gatt.disconnect() }
                    runCatching { gatt.close() }
                    throw CancellationException("BLE connection cancelled")
                }
                activeGatt = gatt
            }

            val connectStatus = withTimeoutOrNull(GATT_CONNECT_TIMEOUT_MS) { connDeferred.await() }
            if (connectStatus != BluetoothGatt.GATT_SUCCESS) {
                closeGattOnly(gatt)
                val attemptLabel = "BLE GATT (محاولة ${attempt + 1})"
                val statusLabel = connectStatus?.toString() ?: "TIMEOUT"
                val reason = when (connectStatus) {
                    null -> "status=TIMEOUT (انتهت مهلة connectGatt)"
                    133 -> "status=133 (GATT_ERROR)"
                    8 -> "status=8 (GATT_CONN_TIMEOUT)"
                    19 -> "status=19 (GATT_CONN_TERMINATE_PEER_USER)"
                    22 -> "status=22 (GATT_CONN_TERMINATE_LOCAL_HOST)"
                    62 -> "status=62 (GATT_CONN_FAIL_ESTABLISH)"
                    GATT_DISCONNECTED_STATUS -> "status=0 (STATE_DISCONNECTED)"
                    else -> "status=$statusLabel"
                }
                lastError = IOException("BLE connectGatt: $reason")
                if (attempt == 0 && (connectStatus == 133 || connectStatus == null) && !isCancelled() && !isClosed) {
                    onLog(attemptLabel, "فشل ($reason)، إعادة المحاولة...", true, false)
                    delay(250L)
                    continue
                }
                onLog(attemptLabel, "فشل • $reason", true, false)
                throw lastError
            }

            if (isCancelled() || isClosed) {
                closeGattOnly(gatt)
                throw CancellationException("BLE connection cancelled")
            }

            delay(120L)
            val discoverStarted = runCatching { gatt.discoverServices() }.getOrDefault(false)
            if (!discoverStarted) {
                closeGattOnly(gatt)
                val msg = "فشل بدء discoverServices (returned false)"
                onLog("BLE GATT Services", msg, true, false)
                throw IOException(msg)
            }

            val discoverStatus = withTimeoutOrNull(GATT_DISCOVER_TIMEOUT_MS) { svcDeferred.await() }
            if (discoverStatus != BluetoothGatt.GATT_SUCCESS) {
                closeGattOnly(gatt)
                val statusText = discoverStatus?.toString() ?: "TIMEOUT"
                val msg = "فشل اكتشاف الخدمات • status=$statusText"
                onLog("BLE GATT Services", msg, true, false)
                throw IOException(msg)
            }

            val matched = BleObdProfiles.findCharacteristics(gatt)
            if (matched == null) {
                val exposedUuids = gatt.services.orEmpty()
                    .joinToString(",") { it.uuid.toString().take(8).uppercase() }
                    .ifBlank { "none" }
                closeGattOnly(gatt)
                val msg = "لا توجد خدمة UART/ELM327 متوافقة (services=[$exposedUuids])"
                onLog("BLE GATT Services", "فشل • $msg", true, false)
                throw IOException(msg)
            }

            matchedProfileName = matched.profileName
            notifyCharacteristic = matched.notifyCharacteristic
            writeCharacteristic = matched.writeCharacteristic
            notifyUuid = matched.notifyCharacteristic.uuid

            // Negotiate MTU 512 (falls back smoothly to 20-byte chunks if ignored or rejected)
            val mtuRequested = runCatching { gatt.requestMtu(REQUESTED_BLE_MTU) }.getOrDefault(false)
            if (mtuRequested) {
                val mtuResult = withTimeoutOrNull(MTU_REQUEST_TIMEOUT_MS) { mDeferred.await() }
                if (mtuResult != null && mtuResult > DEFAULT_ATT_MTU) {
                    negotiatedMtu = mtuResult
                    maxChunkBytes = (mtuResult - 3).coerceIn(DEFAULT_BLE_CHUNK_BYTES, MAX_BLE_CHUNK_BYTES)
                }
            }
            delay(60L)

            // Enable local + remote CCCD (0x2902) notifications/indications before ATZ
            val notifyChar = matched.notifyCharacteristic
            val localNotifOk = runCatching { gatt.setCharacteristicNotification(notifyChar, true) }
                .getOrDefault(false)
            if (!localNotifOk) {
                closeGattOnly(gatt)
                val msg = "فشل setCharacteristicNotification (returned false)"
                onLog("BLE CCCD (0x2902)", "فشل • $msg", true, false)
                throw IOException(msg)
            }

            val cccd = notifyChar.getDescriptor(BleObdProfiles.CCCD_UUID)
            if (cccd != null) {
                val enableValue = if ((notifyChar.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                } else {
                    BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                }
                val writeDescStarted = runCatching {
                    writeDescriptorCompat(gatt, cccd, enableValue)
                }.getOrDefault(false)
                if (!writeDescStarted) {
                    closeGattOnly(gatt)
                    val msg = "فشل بدء كتابة CCCD (0x2902)"
                    onLog("BLE CCCD (0x2902)", "فشل • $msg", true, false)
                    throw IOException(msg)
                }

                val descStatus = withTimeoutOrNull(DESCRIPTOR_WRITE_TIMEOUT_MS) { descDeferred.await() }
                if (descStatus == null || descStatus != BluetoothGatt.GATT_SUCCESS) {
                    closeGattOnly(gatt)
                    val statusText = descStatus?.toString() ?: "TIMEOUT"
                    val msg = "فشل تفعيل CCCD (0x2902) • status=$statusText"
                    onLog("BLE CCCD (0x2902)", msg, true, false)
                    throw IOException(msg)
                }
            }

            delay(50L)
            ready = true
            onLog(
                "BLE GATT (${matched.profileName})",
                "جاهز! status=0 • MTU=$negotiatedMtu, Chunk=${maxChunkBytes}B",
                false,
                true
            )
            return@withContext
            }
        } catch (cancel: CancellationException) {
            close()
            throw cancel
        } catch (t: Throwable) {
            close()
            throw t
        }

        close()
        throw lastError ?: IOException("BLE GATT connection failed")
    }

    @SuppressLint("MissingPermission")
    override suspend fun sendAndReceive(command: String, timeoutMs: Long): Result<String> =
        withContext(ioDispatcher) {
            val gatt = activeGatt
            val wChar = writeCharacteristic
            if (!ready || isClosed || gatt == null || wChar == null) {
                return@withContext Result.failure(
                    ObdException(ObdError.SocketDisconnected("BLE GATT link is not connected"))
                )
            }

            val responseDeferred = CompletableDeferred<String>()
            synchronized(rxLock) {
                rxBuffer.clear()
                activeResponseDeferred = responseDeferred
            }

            val writeType = if ((wChar.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) {
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            } else {
                BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            }

            val payloadBytes = "${command.trim()}${Elm327Protocol.COMMAND_TERMINATOR}"
                .toByteArray(Charsets.US_ASCII)
            val chunkSize = maxChunkBytes.coerceAtLeast(DEFAULT_BLE_CHUNK_BYTES)

            try {
                var offset = 0
                while (offset < payloadBytes.size) {
                    if (!ready || isClosed || !currentCoroutineContext().isActive) {
                        throw IOException("BLE GATT closed during write")
                    }
                    val end = minOf(offset + chunkSize, payloadBytes.size)
                    val chunk = payloadBytes.copyOfRange(offset, end)

                    val wDeferred = CompletableDeferred<Int>()
                    synchronized(writeLock) {
                        activeWriteDeferred = wDeferred
                    }

                    val initiated = writeCharacteristicWithBusyRetry(gatt, wChar, chunk, writeType)
                    if (!initiated) {
                        synchronized(writeLock) {
                            if (activeWriteDeferred === wDeferred) activeWriteDeferred = null
                        }
                        throw IOException("BLE writeCharacteristic failed to initiate")
                    }

                    val writeStatus = withTimeoutOrNull(minOf(timeoutMs, WRITE_ACK_TIMEOUT_MS)) {
                        wDeferred.await()
                    }
                    synchronized(writeLock) {
                        if (activeWriteDeferred === wDeferred) activeWriteDeferred = null
                    }

                    if (writeType == BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) {
                        if (writeStatus == null || writeStatus != BluetoothGatt.GATT_SUCCESS) {
                            throw IOException("BLE write failed (status=${writeStatus ?: "timeout"})")
                        }
                    } else if (writeStatus != null && writeStatus != BluetoothGatt.GATT_SUCCESS) {
                        throw IOException("BLE write no-response failed (status=$writeStatus)")
                    }

                    offset = end
                }

                val rawResponse = withTimeoutOrNull(timeoutMs) { responseDeferred.await() }
                if (rawResponse == null) {
                    val partial = synchronized(rxLock) {
                        if (activeResponseDeferred === responseDeferred) {
                            activeResponseDeferred = null
                        }
                        rxBuffer.toString().take(24)
                    }
                    return@withContext Result.failure(
                        ObdException(ObdError.CommandTimeout(command = partial.ifBlank { command.trim() }))
                    )
                }

                Result.success(rawResponse)
            } catch (cancel: CancellationException) {
                synchronized(rxLock) {
                    if (activeResponseDeferred === responseDeferred) activeResponseDeferred = null
                }
                throw cancel
            } catch (io: IOException) {
                synchronized(rxLock) {
                    if (activeResponseDeferred === responseDeferred) activeResponseDeferred = null
                }
                Result.failure(ObdException(ObdError.SocketDisconnected(io.message), cause = io))
            } catch (sec: SecurityException) {
                synchronized(rxLock) {
                    if (activeResponseDeferred === responseDeferred) activeResponseDeferred = null
                }
                Result.failure(ObdException(ObdError.MissingPermission, cause = sec))
            }
        }

    @SuppressLint("MissingPermission")
    override fun close() {
        isClosed = true
        ready = false
        synchronized(handshakeLock) {
            connectDeferred?.cancel()
            servicesDeferred?.cancel()
            mtuDeferred?.cancel()
            descriptorDeferred?.cancel()
            connectDeferred = null
            servicesDeferred = null
            mtuDeferred = null
            descriptorDeferred = null
        }
        synchronized(writeLock) {
            activeWriteDeferred?.cancel()
            activeWriteDeferred = null
        }
        synchronized(rxLock) {
            activeResponseDeferred?.cancel()
            activeResponseDeferred = null
            rxBuffer.clear()
        }
        val gatt = synchronized(gattLock) {
            val g = activeGatt
            activeGatt = null
            g
        }
        notifyCharacteristic = null
        writeCharacteristic = null
        notifyUuid = null
        if (gatt != null) {
            runCatching { gatt.disconnect() }
            runCatching { gatt.close() }
        }
    }

    private fun safeDisconnectAndClose(gatt: BluetoothGatt) {
        if (!ObdPermissions.hasBluetoothConnectPermission(appContext)) return
        try {
            gatt.disconnect()
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        } catch (_: Exception) {
            // Best-effort disconnect
        }
        try {
            gatt.close()
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        } catch (_: Exception) {
            // Best-effort close
        }
    }

    @SuppressLint("MissingPermission")
    private fun closeGattOnly(gatt: BluetoothGatt) {
        synchronized(gattLock) {
            if (activeGatt === gatt) {
                activeGatt = null
            }
        }
        runCatching { gatt.disconnect() }
        runCatching { gatt.close() }
    }

    private fun handleIncomingBytes(bytes: ByteArray) {
        if (bytes.isEmpty() || isClosed) return
        var completedPayload: String? = null
        var targetDeferred: CompletableDeferred<String>? = null

        synchronized(rxLock) {
            for (b in bytes) {
                val ch = (b.toInt() and 0xFF).toChar()
                if (ch == Elm327Protocol.PROMPT_CHAR) {
                    completedPayload = rxBuffer.toString()
                    rxBuffer.clear()
                    targetDeferred = activeResponseDeferred
                    activeResponseDeferred = null
                } else if (ch != '\u0000') {
                    rxBuffer.append(ch)
                }
            }
        }

        val payload = completedPayload
        if (payload != null) {
            targetDeferred?.complete(payload)
        }
    }

    private fun failInFlightCommand(reason: String) {
        synchronized(writeLock) {
            activeWriteDeferred?.completeExceptionally(IOException(reason))
            activeWriteDeferred = null
        }
        synchronized(rxLock) {
            activeResponseDeferred?.completeExceptionally(IOException(reason))
            activeResponseDeferred = null
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun writeCharacteristicWithBusyRetry(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        payload: ByteArray,
        writeType: Int
    ): Boolean {
        repeat(3) { attempt ->
            if (isClosed) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val status = gatt.writeCharacteristic(characteristic, payload, writeType)
                if (status == BluetoothStatusCodes.SUCCESS) return true
                if (status != BluetoothStatusCodes.ERROR_GATT_WRITE_REQUEST_BUSY || attempt == 2) {
                    return false
                }
            } else {
                @Suppress("DEPRECATION")
                characteristic.writeType = writeType
                @Suppress("DEPRECATION")
                characteristic.value = payload
                @Suppress("DEPRECATION")
                val started = gatt.writeCharacteristic(characteristic)
                if (started) return true
                if (attempt == 2) return false
            }
            delay(25L)
        }
        return false
    }

    @SuppressLint("MissingPermission")
    private fun writeDescriptorCompat(
        gatt: BluetoothGatt,
        descriptor: BluetoothGattDescriptor,
        value: ByteArray
    ): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, value) == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = value
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
    }

    companion object {
        private const val DEFAULT_ATT_MTU = 23
        private const val DEFAULT_BLE_CHUNK_BYTES = 20
        private const val MAX_BLE_CHUNK_BYTES = 509
        private const val REQUESTED_BLE_MTU = 512

        private const val GATT_CONNECT_TIMEOUT_MS = 8_000L
        private const val GATT_DISCOVER_TIMEOUT_MS = 6_000L
        private const val MTU_REQUEST_TIMEOUT_MS = 1_200L
        private const val DESCRIPTOR_WRITE_TIMEOUT_MS = 2_500L
        private const val WRITE_ACK_TIMEOUT_MS = 2_000L
        private const val GATT_DISCONNECTED_STATUS = -1
    }
}
