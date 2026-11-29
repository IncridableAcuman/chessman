package com.chessman.engine.jni

import android.content.Context
import com.chessman.engine.EngineCapabilities
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.DigestInputStream
import java.security.MessageDigest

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

        val isExistingValid = targetFile.exists() &&
            targetFile.length() == EngineCapabilities.DEFAULT_NNUE_SIZE_BYTES &&
            computeSha256(targetFile) == EngineCapabilities.DEFAULT_NNUE_SHA256

        if (!isExistingValid) {
            val tempFile = File(nnueDir, "${EngineCapabilities.DEFAULT_NNUE_FILE}.tmp")
            val digest = MessageDigest.getInstance("SHA-256")
            appContext.assets.open(EngineCapabilities.DEFAULT_NNUE_ASSET_PATH).use { rawInput ->
                DigestInputStream(rawInput, digest).use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                        output.fd.sync()
                    }
                }
            }
            val actualSha256 = digest.digest().toHexStringLower()
            if (actualSha256 != EngineCapabilities.DEFAULT_NNUE_SHA256) {
                tempFile.delete()
                error(
                    "Corrupt NNUE asset ${EngineCapabilities.DEFAULT_NNUE_FILE}: " +
                        "expected SHA-256 ${EngineCapabilities.DEFAULT_NNUE_SHA256}, got $actualSha256",
                )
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

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHexStringLower()
    }

    private fun ByteArray.toHexStringLower(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte.toInt() and 0xff) }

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
