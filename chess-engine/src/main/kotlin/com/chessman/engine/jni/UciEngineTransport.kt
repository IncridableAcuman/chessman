package com.chessman.engine.jni

import android.content.Context
import com.chessman.engine.EngineCapabilities
import java.io.File
import java.io.FileOutputStream

/**
 * Raw line-oriented transport between [StockfishChessEngineGateway] and the native engine.
 * Abstracted so gateway orchestration and UCI handling can be tested on the JVM without JNI.
 */
interface UciEngineTransport {
    fun prepareNetworkFile(): String?
    fun start(): Boolean
    fun sendCommand(command: String): Boolean
    fun readLine(): String?
    fun shutdown()
}

/**
 * Android JNI transport backed by `libchessman_stockfish.so` and bundled NNUE weights.
 */
class StockfishJniTransport(
    context: Context,
) : UciEngineTransport {

    private val appContext = context.applicationContext

    override fun prepareNetworkFile(): String {
        val nnueDir = File(appContext.filesDir, "nnue").apply { mkdirs() }
        val targetFile = File(nnueDir, EngineCapabilities.DEFAULT_NNUE_FILE)

        if (!targetFile.exists() || targetFile.length() != EngineCapabilities.DEFAULT_NNUE_SIZE_BYTES) {
            val tempFile = File(nnueDir, "${EngineCapabilities.DEFAULT_NNUE_FILE}.tmp")
            appContext.assets.open(EngineCapabilities.DEFAULT_NNUE_ASSET_PATH).use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                    output.fd.sync()
                }
            }
            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
        }
        return targetFile.absolutePath
    }

    override fun start(): Boolean {
        StockfishNativeBridge.ensureLoaded()
        return StockfishNativeBridge.nativeStart()
    }

    override fun sendCommand(command: String): Boolean =
        StockfishNativeBridge.nativeSendCommand(command)

    override fun readLine(): String? =
        StockfishNativeBridge.nativeReadLine()

    override fun shutdown() {
        StockfishNativeBridge.nativeShutdown()
    }
}
