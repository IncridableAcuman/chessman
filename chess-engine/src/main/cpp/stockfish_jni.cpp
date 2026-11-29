#include <jni.h>

#include <memory>
#include <string>

#include "uci_bridge.h"

namespace {
chessman::StockfishUciBridge& engineBridge() {
    static auto* instance = new chessman::StockfishUciBridge();
    return *instance;
}
}  // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_chessman_engine_jni_StockfishNativeBridge_nativeStart(JNIEnv* /*env*/, jobject /*thiz*/) {
    return engineBridge().start() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_chessman_engine_jni_StockfishNativeBridge_nativeSendCommand(JNIEnv* env,
                                                                     jobject /*thiz*/,
                                                                     jstring command) {
    if (command == nullptr) {
        return JNI_FALSE;
    }
    const char* utfChars = env->GetStringUTFChars(command, nullptr);
    if (utfChars == nullptr) {
        return JNI_FALSE;
    }
    std::string cmd(utfChars);
    env->ReleaseStringUTFChars(command, utfChars);
    return engineBridge().sendCommand(cmd) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jstring JNICALL
Java_com_chessman_engine_jni_StockfishNativeBridge_nativeReadLine(JNIEnv* env, jobject /*thiz*/) {
    std::string line;
    if (!engineBridge().readLine(line)) {
        return nullptr;
    }
    return env->NewStringUTF(line.c_str());
}

JNIEXPORT void JNICALL
Java_com_chessman_engine_jni_StockfishNativeBridge_nativeShutdown(JNIEnv* /*env*/,
                                                                  jobject /*thiz*/) {
    engineBridge().shutdown();
}

}  // extern "C"
