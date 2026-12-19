package com.hussain.carmind.data.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import com.hussain.carmind.domain.obd.ObdError
import com.hussain.carmind.domain.obd.ObdException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.lang.reflect.InvocationTargetException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Unified OBD-II byte-stream transport abstraction implemented by both
 * [ClassicRfcommTransport] (Bluetooth Classic SPP) and [BleGattObdTransport] (Bluetooth 4.0 LE GATT).
 */
interface ObdTransport {
    val isConnected: Boolean
    val transportName: String
    val transportDetail: String

    /**
     * Sends a single AT/OBD-II [command] terminated with `\r` and awaits the raw adapter response
     * up to the `>` prompt character within [timeoutMs].
     */
    suspend fun sendAndReceive(command: String, timeoutMs: Long): Result<String>

    /**
     * Releases all underlying sockets, streams, or GATT handles cleanly.
     */
    fun close()
}

/**
 * Bluetooth Classic RFCOMM / SPP implementation of [ObdTransport].
 * All stream reads, writes, and socket closures execute strictly on [ioDispatcher].
 */
class ClassicRfcommTransport(
    private val socket: BluetoothSocket,
    private val ioDispatcher: CoroutineDispatcher,
    override val transportDetail: String
) : ObdTransport {

    override val transportName: String = "Classic SPP"

    private val inputStream: InputStream = socket.inputStream
    private val outputStream: OutputStream = socket.outputStream

    @Volatile
    private var closed = false

    override val isConnected: Boolean
        get() = !closed && runCatching { socket.isConnected }.getOrDefault(false)

    override suspend fun sendAndReceive(command: String, timeoutMs: Long): Result<String> =
        withContext(ioDispatcher) {
            if (!isConnected) {
                return@withContext Result.failure(
                    ObdException(ObdError.SocketDisconnected("Bluetooth socket not connected"))
                )
            }

            try {
                drainInputStreamSafely()

                val payload = "${command.trim()}${Elm327Protocol.COMMAND_TERMINATOR}"
                outputStream.write(payload.toByteArray(Charsets.US_ASCII))
                outputStream.flush()

                val raw = readUntilPrompt(timeoutMs)
                Result.success(raw)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (e: IOException) {
                Result.failure(ObdException(ObdError.SocketDisconnected(e.message), cause = e))
            } catch (e: ObdException) {
                Result.failure(e)
            }
        }

    override fun close() {
        closed = true
        runCatching { inputStream.close() }
        runCatching { outputStream.close() }
        runCatching { socket.close() }
    }

    private suspend fun readUntilPrompt(timeoutMs: Long): String {
        val buffer = StringBuilder()
        val readChunk = ByteArray(READ_BUFFER_SIZE)
        val deadlineNanos = System.nanoTime() + (timeoutMs * 1_000_000L)

        while (currentCoroutineContext().isActive) {
            if (closed || !runCatching { socket.isConnected }.getOrDefault(false)) {
                throw IOException("Bluetooth Classic socket closed")
            }

            val available = inputStream.available()
            if (available > 0) {
                val bytesRead = inputStream.read(readChunk, 0, minOf(available, readChunk.size))
                if (bytesRead == -1) {
                    throw IOException("Bluetooth input stream reached EOF")
                }
                for (i in 0 until bytesRead) {
                    val ch = (readChunk[i].toInt() and 0xFF).toChar()
                    if (ch == Elm327Protocol.PROMPT_CHAR) {
                        return buffer.toString()
                    }
                    if (ch != '\u0000') {
                        buffer.append(ch)
                    }
                }
            } else {
                if (System.nanoTime() >= deadlineNanos) {
                    throw ObdException(ObdError.CommandTimeout(command = buffer.toString().take(24)))
                }
                delay(STREAM_POLL_DELAY_MS)
            }
        }
        throw ObdException(ObdError.CommandTimeout(command = "Cancelled"))
    }

    private fun drainInputStreamSafely() {
        runCatching {
            val discard = ByteArray(READ_BUFFER_SIZE)
            while (inputStream.available() > 0) {
                val count = inputStream.read(discard, 0, minOf(inputStream.available(), discard.size))
                if (count <= 0) break
            }
        }
    }

    companion object {
        private const val STREAM_POLL_DELAY_MS = 10L
        private const val READ_BUFFER_SIZE = 256
    }
}

/**
 * Progressive RFCOMM channel connector tailored for Chinese Android head units
 * (FYT / MTK / Allwinner / Rockchip) with zero mandatory bonding gates:
 * 1. Reflection: `createInsecureRfcommSocket(1)`
 * 2. `createInsecureRfcommSocketToServiceRecord(SPP_UUID)`
 * 3. Reflection: `createRfcommSocket(1)`
 * 4. `createRfcommSocketToServiceRecord(SPP_UUID)`
 * 5. Reflection: `createInsecureRfcommSocket(2)`
 * 6. Reflection: `createRfcommSocket(2)`
 */
internal object ClassicRfcommConnector {

    private const val CONNECT_ATTEMPT_TIMEOUT_MS = 6_000L

    @SuppressLint("MissingPermission")
    suspend fun connectWithFallback(
        adapter: BluetoothAdapter,
        device: BluetoothDevice,
        watchdogScope: CoroutineScope,
        ioDispatcher: CoroutineDispatcher,
        isCancelled: () -> Boolean,
        registerPendingSocket: (BluetoothSocket?) -> Unit,
        onLog: (step: String, outcome: String, isError: Boolean, isSuccess: Boolean) -> Unit
    ): ClassicRfcommTransport = withContext(ioDispatcher) {
        val attempts: List<Pair<String, () -> BluetoothSocket>> = listOf(
            "Classic Insecure SPP" to {
                device.createInsecureRfcommSocketToServiceRecord(Elm327Protocol.SPP_UUID)
            },
            "Classic Secure SPP" to {
                device.createRfcommSocketToServiceRecord(Elm327Protocol.SPP_UUID)
            },
            "Reflection Insecure Ch1" to {
                createReflectiveRfcommSocket(device, "createInsecureRfcommSocket", 1)
            },
            "Reflection Secure Ch1" to {
                createReflectiveRfcommSocket(device, "createRfcommSocket", 1)
            }
        )

        var lastException: IOException? = null
        for ((index, attempt) in attempts.withIndex()) {
            val (label, createCandidate) = attempt
            if (isCancelled() || !currentCoroutineContext().isActive) {
                throw CancellationException("Bluetooth Classic connection cancelled")
            }

            runCatching { adapter.cancelDiscovery() }
            delay(40L)

            var candidateSocket: BluetoothSocket? = null
            var watchdogJob: Job? = null
            try {
                val createdSocket = createCandidate()
                candidateSocket = createdSocket
                if (isCancelled()) {
                    runCatching { createdSocket.close() }
                    throw CancellationException("Bluetooth Classic connection cancelled")
                }
                registerPendingSocket(createdSocket)

                watchdogJob = watchdogScope.launch {
                    delay(CONNECT_ATTEMPT_TIMEOUT_MS)
                    runCatching { createdSocket.close() }
                }

                createdSocket.connect()
                watchdogJob.cancel()

                if (isCancelled() || !currentCoroutineContext().isActive) {
                    runCatching { createdSocket.close() }
                    throw CancellationException("Bluetooth Classic connection cancelled")
                }

                registerPendingSocket(null)
                onLog(label, "متصل بنجاح (status=OK)", false, true)
                return@withContext ClassicRfcommTransport(
                    socket = createdSocket,
                    ioDispatcher = ioDispatcher,
                    transportDetail = label
                )
            } catch (cancel: CancellationException) {
                watchdogJob?.cancel()
                runCatching { candidateSocket?.close() }
                candidateSocket = null
                registerPendingSocket(null)
                throw cancel
            } catch (sec: SecurityException) {
                watchdogJob?.cancel()
                runCatching { candidateSocket?.close() }
                candidateSocket = null
                registerPendingSocket(null)
                onLog(label, "فشل • SecurityException: ${sec.message ?: "نقص صلاحيات البلوتوث"}", true, false)
                throw sec
            } catch (e: Exception) {
                watchdogJob?.cancel()
                runCatching { candidateSocket?.close() }
                candidateSocket = null
                registerPendingSocket(null)
                if (isCancelled() || !currentCoroutineContext().isActive) {
                    throw CancellationException("Bluetooth Classic connection cancelled", e)
                }
                val rootCause = (e as? InvocationTargetException)?.targetException ?: e
                val rawMessage = rootCause.message?.takeIf { it.isNotBlank() }
                val literalError = if (rawMessage != null) {
                    "${rootCause.javaClass.simpleName}: $rawMessage"
                } else {
                    rootCause.javaClass.simpleName
                }
                onLog(label, "فشل ($literalError)", true, false)
                lastException = IOException("$label • $literalError", rootCause)

                if (index < attempts.lastIndex) {
                    delay(Elm327Protocol.RFCOMM_RETRY_DELAY_MS)
                }
            }
        }

        throw lastException ?: IOException("Classic RFCOMM connection failed")
    }

    private fun createReflectiveRfcommSocket(
        device: BluetoothDevice,
        methodName: String,
        channel: Int
    ): BluetoothSocket {
        val method = device.javaClass.getMethod(methodName, Int::class.javaPrimitiveType)
        return method.invoke(device, channel) as BluetoothSocket
    }
}
