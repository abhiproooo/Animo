#include <jni.h>

#include "animo.h"

using animo::Engine;

static Engine* engine(jlong handle) {
    return reinterpret_cast<Engine*>(handle);
}

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_animo_Native_createProject(JNIEnv*, jobject, jint width, jint height) {
    return reinterpret_cast<jlong>(new Engine(width, height));
}

JNIEXPORT void JNICALL
Java_com_animo_Native_destroyProject(JNIEnv*, jobject, jlong handle) {
    delete engine(handle);
}

JNIEXPORT jint JNICALL
Java_com_animo_Native_width(JNIEnv*, jobject, jlong handle) {
    return engine(handle)->width();
}

JNIEXPORT jint JNICALL
Java_com_animo_Native_height(JNIEnv*, jobject, jlong handle) {
    return engine(handle)->height();
}

JNIEXPORT jobject JNICALL
Java_com_animo_Native_buffer(JNIEnv* env, jobject, jlong handle) {
    Engine* e = engine(handle);
    const jlong capacity = static_cast<jlong>(e->width()) * e->height() * 4;
    return env->NewDirectByteBuffer(e->pixels(), capacity);
}

JNIEXPORT void JNICALL
Java_com_animo_Native_render(JNIEnv*, jobject, jlong handle) {
    engine(handle)->render();
}

JNIEXPORT void JNICALL
Java_com_animo_Native_beginStroke(JNIEnv*, jobject, jlong handle,
                                  jfloat x, jfloat y, jint argb,
                                  jfloat size, jboolean eraser) {
    engine(handle)->beginStroke(x, y, static_cast<uint32_t>(argb), size,
                                eraser == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_animo_Native_moveStroke(JNIEnv*, jobject, jlong handle,
                                 jfloat x, jfloat y) {
    engine(handle)->moveStroke(x, y);
}

JNIEXPORT void JNICALL
Java_com_animo_Native_endStroke(JNIEnv*, jobject, jlong handle) {
    engine(handle)->endStroke();
}

JNIEXPORT void JNICALL
Java_com_animo_Native_cancelStroke(JNIEnv*, jobject, jlong handle) {
    engine(handle)->cancelStroke();
}

JNIEXPORT void JNICALL
Java_com_animo_Native_addFrame(JNIEnv*, jobject, jlong handle) {
    engine(handle)->addFrame();
}

JNIEXPORT void JNICALL
Java_com_animo_Native_duplicateFrame(JNIEnv*, jobject, jlong handle) {
    engine(handle)->duplicateFrame();
}

JNIEXPORT void JNICALL
Java_com_animo_Native_deleteFrame(JNIEnv*, jobject, jlong handle) {
    engine(handle)->deleteFrame();
}

JNIEXPORT void JNICALL
Java_com_animo_Native_setFrame(JNIEnv*, jobject, jlong handle, jint index) {
    engine(handle)->setFrame(index);
}

JNIEXPORT jint JNICALL
Java_com_animo_Native_frameCount(JNIEnv*, jobject, jlong handle) {
    return engine(handle)->frameCount();
}

JNIEXPORT jint JNICALL
Java_com_animo_Native_currentFrame(JNIEnv*, jobject, jlong handle) {
    return engine(handle)->currentFrame();
}

JNIEXPORT void JNICALL
Java_com_animo_Native_addLayer(JNIEnv*, jobject, jlong handle) {
    engine(handle)->addLayer();
}

JNIEXPORT void JNICALL
Java_com_animo_Native_deleteLayer(JNIEnv*, jobject, jlong handle) {
    engine(handle)->deleteLayer();
}

JNIEXPORT void JNICALL
Java_com_animo_Native_setLayerVisible(JNIEnv*, jobject, jlong handle,
                                      jint index, jboolean visible) {
    engine(handle)->setLayerVisible(index, visible == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_animo_Native_setLayerOpacity(JNIEnv*, jobject, jlong handle,
                                      jint index, jfloat opacity) {
    engine(handle)->setLayerOpacity(index, opacity);
}

JNIEXPORT void JNICALL
Java_com_animo_Native_setLayer(JNIEnv*, jobject, jlong handle, jint index) {
    engine(handle)->setLayer(index);
}

JNIEXPORT jint JNICALL
Java_com_animo_Native_layerCount(JNIEnv*, jobject, jlong handle) {
    return engine(handle)->layerCount();
}

JNIEXPORT jint JNICALL
Java_com_animo_Native_currentLayer(JNIEnv*, jobject, jlong handle) {
    return engine(handle)->currentLayer();
}

JNIEXPORT jboolean JNICALL
Java_com_animo_Native_layerVisible(JNIEnv*, jobject, jlong handle, jint index) {
    return engine(handle)->layerVisible(index) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_animo_Native_layerOpacity(JNIEnv*, jobject, jlong handle, jint index) {
    return engine(handle)->layerOpacity(index);
}

JNIEXPORT void JNICALL
Java_com_animo_Native_setOnion(JNIEnv*, jobject, jlong handle,
                               jboolean enabled, jfloat opacity) {
    engine(handle)->setOnion(enabled == JNI_TRUE, opacity);
}

JNIEXPORT jboolean JNICALL
Java_com_animo_Native_onionEnabled(JNIEnv*, jobject, jlong handle) {
    return engine(handle)->onionEnabled() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jfloat JNICALL
Java_com_animo_Native_onionOpacity(JNIEnv*, jobject, jlong handle) {
    return engine(handle)->onionOpacity();
}

JNIEXPORT void JNICALL
Java_com_animo_Native_setFps(JNIEnv*, jobject, jlong handle, jfloat fps) {
    engine(handle)->setFps(fps);
}

JNIEXPORT jfloat JNICALL
Java_com_animo_Native_fps(JNIEnv*, jobject, jlong handle) {
    return engine(handle)->fps();
}

JNIEXPORT void JNICALL
Java_com_animo_Native_undo(JNIEnv*, jobject, jlong handle) {
    engine(handle)->undo();
}

JNIEXPORT void JNICALL
Java_com_animo_Native_redo(JNIEnv*, jobject, jlong handle) {
    engine(handle)->redo();
}

JNIEXPORT jboolean JNICALL
Java_com_animo_Native_canUndo(JNIEnv*, jobject, jlong handle) {
    return engine(handle)->canUndo() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_animo_Native_canRedo(JNIEnv*, jobject, jlong handle) {
    return engine(handle)->canRedo() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_animo_Native_clearLayer(JNIEnv*, jobject, jlong handle) {
    engine(handle)->clearLayer();
}

JNIEXPORT jboolean JNICALL
Java_com_animo_Native_save(JNIEnv* env, jobject, jlong handle, jstring path) {
    const char* chars = env->GetStringUTFChars(path, nullptr);
    if (chars == nullptr) return JNI_FALSE;
    const bool ok = engine(handle)->save(chars);
    env->ReleaseStringUTFChars(path, chars);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_animo_Native_load(JNIEnv* env, jobject, jlong handle, jstring path) {
    const char* chars = env->GetStringUTFChars(path, nullptr);
    if (chars == nullptr) return JNI_FALSE;
    const bool ok = engine(handle)->load(chars);
    env->ReleaseStringUTFChars(path, chars);
    return ok ? JNI_TRUE : JNI_FALSE;
}

} // extern "C"
