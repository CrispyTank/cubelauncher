/*
 * gl_glue.c — OpenGL / OpenGL ES 函数 JNI 胶水（libcubelwjgl.so）
 *
 * 每个 GL 符号经 cube_gl_resolve() 惰性解析 + 平台层缓存；解析失败抛
 * UnsatisfiedLinkError，消息里写清函数名。函数指针类型按真实 GL 签名转型。
 */
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include "cube_dispatch.h"

/* 解析失败时抛异常并返回 NULL。 */
static void *glf(JNIEnv *env, const char *name) {
    void *p = cube_gl_resolve(name);
    if (!p) {
        char buf[640];
        snprintf(buf, sizeof(buf), "GL function %s unresolved via cube_window_get_proc", name);
        (*env)->ThrowNew(env, (*env)->FindClass(env, "java/lang/UnsatisfiedLinkError"), buf);
    }
    return p;
}

/* ================================================================== */
/* GL11                                                                */
/* ================================================================== */

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglClear(JNIEnv *env, jclass cls, jint mask) {
    (void)cls;
    void *p = glf(env, "glClear"); if (!p) return;
    ((void (*)(unsigned int))p)( (unsigned int)mask);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglClearColor(JNIEnv *env, jclass cls, jfloat r, jfloat g, jfloat b, jfloat a) {
    (void)cls;
    void *p = glf(env, "glClearColor"); if (!p) return;
    ((void (*)(float, float, float, float))p)(r, g, b, a);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglClearDepth(JNIEnv *env, jclass cls, jdouble depth) {
    (void)cls;
    void *p = glf(env, "glClearDepth"); if (!p) return;
    ((void (*)(double))p)(depth);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglClearDepthf(JNIEnv *env, jclass cls, jfloat depth) {
    (void)cls;
    void *p = glf(env, "glClearDepthf"); if (!p) return;
    ((void (*)(float))p)(depth);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglViewport(JNIEnv *env, jclass cls, jint x, jint y, jint w, jint h) {
    (void)cls;
    void *p = glf(env, "glViewport"); if (!p) return;
    ((void (*)(int, int, int, int))p)(x, y, w, h);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglScissor(JNIEnv *env, jclass cls, jint x, jint y, jint w, jint h) {
    (void)cls;
    void *p = glf(env, "glScissor"); if (!p) return;
    ((void (*)(int, int, int, int))p)(x, y, w, h);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglEnable(JNIEnv *env, jclass cls, jint cap) {
    (void)cls;
    void *p = glf(env, "glEnable"); if (!p) return;
    ((void (*)(unsigned int))p)( (unsigned int)cap);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglDisable(JNIEnv *env, jclass cls, jint cap) {
    (void)cls;
    void *p = glf(env, "glDisable"); if (!p) return;
    ((void (*)(unsigned int))p)( (unsigned int)cap);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglBlendFunc(JNIEnv *env, jclass cls, jint sf, jint df) {
    (void)cls;
    void *p = glf(env, "glBlendFunc"); if (!p) return;
    ((void (*)(int, int))p)(sf, df);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglBlendFuncSeparate(JNIEnv *env, jclass cls, jint sr, jint dr, jint sa, jint da) {
    (void)cls;
    void *p = glf(env, "glBlendFuncSeparate"); if (!p) return;
    ((void (*)(int, int, int, int))p)(sr, dr, sa, da);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglDepthFunc(JNIEnv *env, jclass cls, jint func) {
    (void)cls;
    void *p = glf(env, "glDepthFunc"); if (!p) return;
    ((void (*)(int))p)(func);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglDepthMask(JNIEnv *env, jclass cls, jboolean flag) {
    (void)cls;
    void *p = glf(env, "glDepthMask"); if (!p) return;
    ((void (*)(unsigned char))p)(flag ? 1 : 0);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglMatrixMode(JNIEnv *env, jclass cls, jint mode) {
    (void)cls;
    void *p = glf(env, "glMatrixMode"); if (!p) return;
    ((void (*)(int))p)(mode);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglLoadIdentity(JNIEnv *env, jclass cls) {
    (void)cls;
    void *p = glf(env, "glLoadIdentity"); if (!p) return;
    ((void (*)(void))p)();
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglPushMatrix(JNIEnv *env, jclass cls) {
    (void)cls;
    void *p = glf(env, "glPushMatrix"); if (!p) return;
    ((void (*)(void))p)();
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglPopMatrix(JNIEnv *env, jclass cls) {
    (void)cls;
    void *p = glf(env, "glPopMatrix"); if (!p) return;
    ((void (*)(void))p)();
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglTranslatef(JNIEnv *env, jclass cls, jfloat x, jfloat y, jfloat z) {
    (void)cls;
    void *p = glf(env, "glTranslatef"); if (!p) return;
    ((void (*)(float, float, float))p)(x, y, z);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglRotatef(JNIEnv *env, jclass cls, jfloat a, jfloat x, jfloat y, jfloat z) {
    (void)cls;
    void *p = glf(env, "glRotatef"); if (!p) return;
    ((void (*)(float, float, float, float))p)(a, x, y, z);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglScalef(JNIEnv *env, jclass cls, jfloat x, jfloat y, jfloat z) {
    (void)cls;
    void *p = glf(env, "glScalef"); if (!p) return;
    ((void (*)(float, float, float))p)(x, y, z);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglOrtho(JNIEnv *env, jclass cls, jdouble l, jdouble r, jdouble b, jdouble t, jdouble zn, jdouble zf) {
    (void)cls;
    void *p = glf(env, "glOrtho"); if (!p) return;
    ((void (*)(double, double, double, double, double, double))p)(l, r, b, t, zn, zf);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglFrustum(JNIEnv *env, jclass cls, jdouble l, jdouble r, jdouble b, jdouble t, jdouble zn, jdouble zf) {
    (void)cls;
    void *p = glf(env, "glFrustum"); if (!p) return;
    ((void (*)(double, double, double, double, double, double))p)(l, r, b, t, zn, zf);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglBegin(JNIEnv *env, jclass cls, jint mode) {
    (void)cls;
    void *p = glf(env, "glBegin"); if (!p) return;
    ((void (*)(int))p)(mode);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglEnd(JNIEnv *env, jclass cls) {
    (void)cls;
    void *p = glf(env, "glEnd"); if (!p) return;
    ((void (*)(void))p)();
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglVertex2f(JNIEnv *env, jclass cls, jfloat x, jfloat y) {
    (void)cls;
    void *p = glf(env, "glVertex2f"); if (!p) return;
    ((void (*)(float, float))p)(x, y);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglVertex3f(JNIEnv *env, jclass cls, jfloat x, jfloat y, jfloat z) {
    (void)cls;
    void *p = glf(env, "glVertex3f"); if (!p) return;
    ((void (*)(float, float, float))p)(x, y, z);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglColor3f(JNIEnv *env, jclass cls, jfloat r, jfloat g, jfloat b) {
    (void)cls;
    void *p = glf(env, "glColor3f"); if (!p) return;
    ((void (*)(float, float, float))p)(r, g, b);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglColor4f(JNIEnv *env, jclass cls, jfloat r, jfloat g, jfloat b, jfloat a) {
    (void)cls;
    void *p = glf(env, "glColor4f"); if (!p) return;
    ((void (*)(float, float, float, float))p)(r, g, b, a);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglTexCoord2f(JNIEnv *env, jclass cls, jfloat s, jfloat t) {
    (void)cls;
    void *p = glf(env, "glTexCoord2f"); if (!p) return;
    ((void (*)(float, float))p)(s, t);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglNormal3f(JNIEnv *env, jclass cls, jfloat nx, jfloat ny, jfloat nz) {
    (void)cls;
    void *p = glf(env, "glNormal3f"); if (!p) return;
    ((void (*)(float, float, float))p)(nx, ny, nz);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglReadPixels(JNIEnv *env, jclass cls,
        jint x, jint y, jint w, jint h, jint format, jint type, jlong pixelsAddr) {
    (void)cls;
    void *p = glf(env, "glReadPixels"); if (!p) return;
    ((void (*)(int, int, int, int, int, int, void *))p)(x, y, w, h, format, type, (void *)(intptr_t)pixelsAddr);
}

JNIEXPORT jstring JNICALL Java_org_lwjgl_opengl_GL11_nglGetString(JNIEnv *env, jclass cls, jint name) {
    (void)cls;
    void *p = glf(env, "glGetString"); if (!p) return NULL;
    const char *s = ((const char *(*)(unsigned int))p)( (unsigned int)name);
    return s ? (*env)->NewStringUTF(env, s) : NULL;
}

JNIEXPORT jint JNICALL Java_org_lwjgl_opengl_GL11_nglGetError(JNIEnv *env, jclass cls) {
    (void)cls;
    void *p = glf(env, "glGetError"); if (!p) return 0;
    return (jint)((int (*)(void))p)();
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglGetIntegerv(JNIEnv *env, jclass cls, jint name, jlong outAddr) {
    (void)cls;
    void *p = glf(env, "glGetIntegerv"); if (!p) return;
    ((void (*)(int, int *))p)(name, (int *)(intptr_t)outAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglGetFloatv(JNIEnv *env, jclass cls, jint name, jlong outAddr) {
    (void)cls;
    void *p = glf(env, "glGetFloatv"); if (!p) return;
    ((void (*)(int, float *))p)(name, (float *)(intptr_t)outAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglFinish(JNIEnv *env, jclass cls) {
    (void)cls;
    void *p = glf(env, "glFinish"); if (!p) return;
    ((void (*)(void))p)();
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglFlush(JNIEnv *env, jclass cls) {
    (void)cls;
    void *p = glf(env, "glFlush"); if (!p) return;
    ((void (*)(void))p)();
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglLineWidth(JNIEnv *env, jclass cls, jfloat width) {
    (void)cls;
    void *p = glf(env, "glLineWidth"); if (!p) return;
    ((void (*)(float))p)(width);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglGenTextures(JNIEnv *env, jclass cls, jint n, jlong texturesAddr) {
    (void)cls;
    void *p = glf(env, "glGenTextures"); if (!p) return;
    ((void (*)(int, unsigned int *))p)(n, (unsigned int *)(intptr_t)texturesAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglDeleteTextures(JNIEnv *env, jclass cls, jint n, jlong texturesAddr) {
    (void)cls;
    void *p = glf(env, "glDeleteTextures"); if (!p) return;
    ((void (*)(int, const unsigned int *))p)(n, (const unsigned int *)(intptr_t)texturesAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglBindTexture(JNIEnv *env, jclass cls, jint target, jint texture) {
    (void)cls;
    void *p = glf(env, "glBindTexture"); if (!p) return;
    ((void (*)(int, unsigned int))p)(target, (unsigned int)texture);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglTexImage2D(JNIEnv *env, jclass cls,
        jint target, jint level, jint internal, jint w, jint h, jint border, jint format, jint type, jlong pixelsAddr) {
    (void)cls;
    void *p = glf(env, "glTexImage2D"); if (!p) return;
    ((void (*)(int, int, int, int, int, int, int, int, const void *))p)
        (target, level, internal, w, h, border, format, type, (const void *)(intptr_t)pixelsAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglTexParameteri(JNIEnv *env, jclass cls, jint target, jint pname, jint param) {
    (void)cls;
    void *p = glf(env, "glTexParameteri"); if (!p) return;
    ((void (*)(int, int, int))p)(target, pname, param);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglTexParameterf(JNIEnv *env, jclass cls, jint target, jint pname, jfloat param) {
    (void)cls;
    void *p = glf(env, "glTexParameterf"); if (!p) return;
    ((void (*)(int, int, float))p)(target, pname, param);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglPixelStorei(JNIEnv *env, jclass cls, jint pname, jint param) {
    (void)cls;
    void *p = glf(env, "glPixelStorei"); if (!p) return;
    ((void (*)(int, int))p)(pname, param);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglDrawArrays(JNIEnv *env, jclass cls, jint mode, jint first, jint count) {
    (void)cls;
    void *p = glf(env, "glDrawArrays"); if (!p) return;
    ((void (*)(int, int, int))p)(mode, first, count);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL11_nglDrawElements(JNIEnv *env, jclass cls,
        jint mode, jint count, jint type, jlong indicesAddr) {
    (void)cls;
    void *p = glf(env, "glDrawElements"); if (!p) return;
    ((void (*)(int, int, int, const void *))p)(mode, count, type, (const void *)(intptr_t)indicesAddr);
}

/* GL 公共入口（org.lwjgl.opengl.GL）转发到 GL11 实现。 */
JNIEXPORT jstring JNICALL Java_org_lwjgl_opengl_GL_nglGetString(JNIEnv *env, jclass cls, jint name) {
    return Java_org_lwjgl_opengl_GL11_nglGetString(env, cls, name);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL_nglGetIntegerv(JNIEnv *env, jclass cls, jint name, jlong outAddr) {
    Java_org_lwjgl_opengl_GL11_nglGetIntegerv(env, cls, name, outAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL_nglGetFloatv(JNIEnv *env, jclass cls, jint name, jlong outAddr) {
    Java_org_lwjgl_opengl_GL11_nglGetFloatv(env, cls, name, outAddr);
}

/* ================================================================== */
/* GL20                                                                */
/* ================================================================== */

JNIEXPORT jint JNICALL Java_org_lwjgl_opengl_GL20_nglCreateShader(JNIEnv *env, jclass cls, jint type) {
    (void)cls;
    void *p = glf(env, "glCreateShader"); if (!p) return 0;
    return (jint)((unsigned int (*)(int))p)(type);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglShaderSource(JNIEnv *env, jclass cls, jint shader, jlong sourceAddr, jint length) {
    (void)cls;
    void *p = glf(env, "glShaderSource"); if (!p) return;
    const char *src = (const char *)(intptr_t)sourceAddr;
    const char *arr[1] = { src };
    int len[1] = { length };
    ((void (*)(unsigned int, int, const char *const *, const int *))p)
        ((unsigned int)shader, 1, arr, len);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglCompileShader(JNIEnv *env, jclass cls, jint shader) {
    (void)cls;
    void *p = glf(env, "glCompileShader"); if (!p) return;
    ((void (*)(unsigned int))p)((unsigned int)shader);
}

JNIEXPORT jint JNICALL Java_org_lwjgl_opengl_GL20_nglGetShaderi(JNIEnv *env, jclass cls, jint shader, jint pname) {
    (void)cls;
    void *p = glf(env, "glGetShaderiv"); if (!p) return 0;
    int v = 0;
    ((void (*)(unsigned int, int, int *))p)((unsigned int)shader, pname, &v);
    return (jint)v;
}

JNIEXPORT jstring JNICALL Java_org_lwjgl_opengl_GL20_nglGetShaderInfoLog(JNIEnv *env, jclass cls, jint shader) {
    (void)cls;
    void *p = glf(env, "glGetShaderInfoLog"); if (!p) return NULL;
    int len = 0;
    void *iv = cube_gl_resolve("glGetShaderiv");
    if (iv) {
        ((void (*)(unsigned int, int, int *))iv)((unsigned int)shader, 0x8B84 /* GL_INFO_LOG_LENGTH */, &len);
    }
    if (len <= 0) len = 1024;
    char *buf = (char *)malloc((size_t)len + 1);
    if (!buf) return NULL;
    int written = 0;
    ((void (*)(unsigned int, int, int *, char *))p)((unsigned int)shader, len, &written, buf);
    buf[len] = '\0';
    jstring out = (*env)->NewStringUTF(env, buf);
    free(buf);
    return out;
}

JNIEXPORT jint JNICALL Java_org_lwjgl_opengl_GL20_nglCreateProgram(JNIEnv *env, jclass cls) {
    (void)cls;
    void *p = glf(env, "glCreateProgram"); if (!p) return 0;
    return (jint)((unsigned int (*)(void))p)();
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglAttachShader(JNIEnv *env, jclass cls, jint program, jint shader) {
    (void)cls;
    void *p = glf(env, "glAttachShader"); if (!p) return;
    ((void (*)(unsigned int, unsigned int))p)((unsigned int)program, (unsigned int)shader);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglLinkProgram(JNIEnv *env, jclass cls, jint program) {
    (void)cls;
    void *p = glf(env, "glLinkProgram"); if (!p) return;
    ((void (*)(unsigned int))p)((unsigned int)program);
}

JNIEXPORT jint JNICALL Java_org_lwjgl_opengl_GL20_nglGetProgrami(JNIEnv *env, jclass cls, jint program, jint pname) {
    (void)cls;
    void *p = glf(env, "glGetProgramiv"); if (!p) return 0;
    int v = 0;
    ((void (*)(unsigned int, int, int *))p)((unsigned int)program, pname, &v);
    return (jint)v;
}

JNIEXPORT jstring JNICALL Java_org_lwjgl_opengl_GL20_nglGetProgramInfoLog(JNIEnv *env, jclass cls, jint program) {
    (void)cls;
    void *p = glf(env, "glGetProgramInfoLog"); if (!p) return NULL;
    int len = 0;
    void *iv = cube_gl_resolve("glGetProgramiv");
    if (iv) {
        ((void (*)(unsigned int, int, int *))iv)((unsigned int)program, 0x8B84 /* GL_INFO_LOG_LENGTH */, &len);
    }
    if (len <= 0) len = 1024;
    char *buf = (char *)malloc((size_t)len + 1);
    if (!buf) return NULL;
    int written = 0;
    ((void (*)(unsigned int, int, int *, char *))p)((unsigned int)program, len, &written, buf);
    buf[len] = '\0';
    jstring out = (*env)->NewStringUTF(env, buf);
    free(buf);
    return out;
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglUseProgram(JNIEnv *env, jclass cls, jint program) {
    (void)cls;
    void *p = glf(env, "glUseProgram"); if (!p) return;
    ((void (*)(unsigned int))p)((unsigned int)program);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglDeleteShader(JNIEnv *env, jclass cls, jint shader) {
    (void)cls;
    void *p = glf(env, "glDeleteShader"); if (!p) return;
    ((void (*)(unsigned int))p)((unsigned int)shader);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglDeleteProgram(JNIEnv *env, jclass cls, jint program) {
    (void)cls;
    void *p = glf(env, "glDeleteProgram"); if (!p) return;
    ((void (*)(unsigned int))p)((unsigned int)program);
}

JNIEXPORT jint JNICALL Java_org_lwjgl_opengl_GL20_nglGetUniformLocation(JNIEnv *env, jclass cls, jint program, jlong nameAddr) {
    (void)cls;
    void *p = glf(env, "glGetUniformLocation"); if (!p) return -1;
    return (jint)((int (*)(unsigned int, const char *))p)((unsigned int)program, (const char *)(intptr_t)nameAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglUniform1i(JNIEnv *env, jclass cls, jint loc, jint v0) {
    (void)cls;
    void *p = glf(env, "glUniform1i"); if (!p) return;
    ((void (*)(int, int))p)(loc, v0);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglUniform1f(JNIEnv *env, jclass cls, jint loc, jfloat v0) {
    (void)cls;
    void *p = glf(env, "glUniform1f"); if (!p) return;
    ((void (*)(int, float))p)(loc, v0);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglUniform2f(JNIEnv *env, jclass cls, jint loc, jfloat v0, jfloat v1) {
    (void)cls;
    void *p = glf(env, "glUniform2f"); if (!p) return;
    ((void (*)(int, float, float))p)(loc, v0, v1);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglUniform3f(JNIEnv *env, jclass cls, jint loc, jfloat v0, jfloat v1, jfloat v2) {
    (void)cls;
    void *p = glf(env, "glUniform3f"); if (!p) return;
    ((void (*)(int, float, float, float))p)(loc, v0, v1, v2);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglUniform4f(JNIEnv *env, jclass cls, jint loc, jfloat v0, jfloat v1, jfloat v2, jfloat v3) {
    (void)cls;
    void *p = glf(env, "glUniform4f"); if (!p) return;
    ((void (*)(int, float, float, float, float))p)(loc, v0, v1, v2, v3);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglUniformMatrix4fv(JNIEnv *env, jclass cls, jint loc, jint count, jboolean transpose, jlong valueAddr) {
    (void)cls;
    void *p = glf(env, "glUniformMatrix4fv"); if (!p) return;
    ((void (*)(int, int, unsigned char, const float *))p)(loc, count, transpose ? 1 : 0, (const float *)(intptr_t)valueAddr);
}

JNIEXPORT jint JNICALL Java_org_lwjgl_opengl_GL20_nglGetAttribLocation(JNIEnv *env, jclass cls, jint program, jlong nameAddr) {
    (void)cls;
    void *p = glf(env, "glGetAttribLocation"); if (!p) return -1;
    return (jint)((int (*)(unsigned int, const char *))p)((unsigned int)program, (const char *)(intptr_t)nameAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglBindAttribLocation(JNIEnv *env, jclass cls, jint program, jint index, jlong nameAddr) {
    (void)cls;
    void *p = glf(env, "glBindAttribLocation"); if (!p) return;
    ((void (*)(unsigned int, unsigned int, const char *))p)((unsigned int)program, (unsigned int)index, (const char *)(intptr_t)nameAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglGenBuffers(JNIEnv *env, jclass cls, jint n, jlong buffersAddr) {
    (void)cls;
    void *p = glf(env, "glGenBuffers"); if (!p) return;
    ((void (*)(int, unsigned int *))p)(n, (unsigned int *)(intptr_t)buffersAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglBindBuffer(JNIEnv *env, jclass cls, jint target, jint buffer) {
    (void)cls;
    void *p = glf(env, "glBindBuffer"); if (!p) return;
    ((void (*)(int, unsigned int))p)(target, (unsigned int)buffer);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglBufferData(JNIEnv *env, jclass cls, jint target, jlong size, jlong dataAddr, jint usage) {
    (void)cls;
    void *p = glf(env, "glBufferData"); if (!p) return;
    ((void (*)(int, long, const void *, int))p)(target, size, (const void *)(intptr_t)dataAddr, usage);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglDeleteBuffers(JNIEnv *env, jclass cls, jint n, jlong buffersAddr) {
    (void)cls;
    void *p = glf(env, "glDeleteBuffers"); if (!p) return;
    ((void (*)(int, const unsigned int *))p)(n, (const unsigned int *)(intptr_t)buffersAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglEnableVertexAttribArray(JNIEnv *env, jclass cls, jint index) {
    (void)cls;
    void *p = glf(env, "glEnableVertexAttribArray"); if (!p) return;
    ((void (*)(unsigned int))p)((unsigned int)index);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL20_nglVertexAttribPointer(JNIEnv *env, jclass cls,
        jint index, jint size, jint type, jboolean normalized, jint stride, jlong pointerAddr) {
    (void)cls;
    void *p = glf(env, "glVertexAttribPointer"); if (!p) return;
    ((void (*)(unsigned int, int, int, unsigned char, int, const void *))p)
        ((unsigned int)index, size, type, normalized ? 1 : 0, stride, (const void *)(intptr_t)pointerAddr);
}

/* ================================================================== */
/* GL30                                                                */
/* ================================================================== */

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL30_nglGenVertexArrays(JNIEnv *env, jclass cls, jint n, jlong arraysAddr) {
    (void)cls;
    void *p = glf(env, "glGenVertexArrays"); if (!p) return;
    ((void (*)(int, unsigned int *))p)(n, (unsigned int *)(intptr_t)arraysAddr);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL30_nglBindVertexArray(JNIEnv *env, jclass cls, jint array) {
    (void)cls;
    void *p = glf(env, "glBindVertexArray"); if (!p) return;
    ((void (*)(unsigned int))p)((unsigned int)array);
}

JNIEXPORT void JNICALL Java_org_lwjgl_opengl_GL30_nglDeleteVertexArrays(JNIEnv *env, jclass cls, jint n, jlong arraysAddr) {
    (void)cls;
    void *p = glf(env, "glDeleteVertexArrays"); if (!p) return;
    ((void (*)(int, const unsigned int *))p)(n, (const unsigned int *)(intptr_t)arraysAddr);
}
