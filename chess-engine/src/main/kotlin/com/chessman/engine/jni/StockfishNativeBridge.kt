package com.chessman.engine.jni

import com.chessman.engine.EngineCapabilities

internal object StockfishNativeBridge {

    @Volatile
    private var libraryLoaded: Boolean = false

    fun ensureLoaded() {
        if (!libraryLoaded) {
            synchronized(this) {
                if (!libraryLoaded) {
                    System.loadLibrary(EngineCapabilities.NATIVE_LIBRARY_NAME)
                    libraryLoaded = true
                }
            }
        }
    }

    external fun nativeStart(): Boolean

    external fun nativeSendCommand(command: String): Boolean

    external fun nativeReadLine(): String?

    external fun nativeShutdown()
}
