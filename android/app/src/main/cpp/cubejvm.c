/*
 * cubejvm —— 在 Android 应用进程里把下载来的 Android 版 JRE 拉起来。
 *
 * Android 的 bionic 没有桌面 JVM 依赖的 ld.so 搜索路径，所以这里按依赖顺序把
 * jre/lib、jre/lib/server 下的 .so 逐个 dlopen(RTLD_GLOBAL)，再加载 libjvm.so，
 * 然后通过 JNI_CreateJavaVM 创建虚拟机。
 *
 * 这一层只负责「JVM 能起来、能跑 Java 代码」；Minecraft 客户端还需要 LWJGL3 → GLES
 * 的图形桥接（见 docs/手机运行层.md 的路线），那部分不在本文件里假装已经完成。
 */
#include <jni.h>
#include <android/log.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <dlfcn.h>
#include <dirent.h>
#include <string.h>
#include <stdlib.h>
#include <stdio.h>
#include <stdint.h>

#define TAG "CubeJvm"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

typedef jint (*CreateJavaVMFn)(JavaVM **, void **, void *);
typedef jint (*GetDefaultArgsFn)(JavaVMInitArgs *);

static void *g_libjvm = NULL;
static JavaVM *g_vm = NULL;

/* ---------- 小工具 ---------- */

static int ends_with(const char *s, const char *suffix) {
    size_t a = strlen(s), b = strlen(suffix);
    return a >= b && strcmp(s + a - b, suffix) == 0;
}

/* 目录里的 .so 按名字排序后逐个 dlopen，RTLD_GLOBAL 让后面的库能解析到前面的符号。 */
static int load_dir(const char *dir, int recursive) {
    DIR *d = opendir(dir);
    if (!d) return 0;
    struct dirent *e;
    int n = 0;
    while ((e = readdir(d)) != NULL) {
        if (e->d_name[0] == '.') continue;
        char path[1024];
        snprintf(path, sizeof(path), "%s/%s", dir, e->d_name);
        if (ends_with(path, ".so")) {
            void *h = dlopen(path, RTLD_NOW | RTLD_GLOBAL);
            if (h) {
                n++;
            } else {
                LOGE("dlopen 失败 %s: %s", path, dlerror());
            }
        } else if (recursive && e->d_type == DT_DIR) {
            n += load_dir(path, 1);
        }
    }
    closedir(d);
    return n;
}

static char *jstr(JNIEnv *env, jstring s) {
    if (!s) return strdup("");
    const char *c = (*env)->GetStringUTFChars(env, s, NULL);
    char *out = strdup(c ? c : "");
    if (c) (*env)->ReleaseStringUTFChars(env, s, c);
    return out;
}

/** load_dir(dir + suffix)，给「jreDir + /lib」「jreDir + /lib/server」用。 */
static int load_dir_join(const char *base, const char *suffix, int recursive) {
    if (!base) return 0;
    char path[1200];
    snprintf(path, sizeof(path), "%s%s", base, suffix);
    return load_dir(path, recursive);
}

/* ---------- JNI 接口 ---------- */

/** 把 JRE 的 .so 全部预加载，成功返回加载数量，失败返回负数。 */
JNIEXPORT jint JNICALL
Java_com_cubelauncher_android_AndroidJvm_nativePreload(JNIEnv *env, jclass cls, jstring jreDir) {
    char *dir = jstr(env, jreDir);
    if (!dir) return -1;
    char lib[1024], server[1024], arch[1024];
    snprintf(lib, sizeof(lib), "%s/lib", dir);
    snprintf(server, sizeof(server), "%s/lib/server", dir);
    int n = 0;
    n += load_dir(lib, 0);        /* libjava / libnet / libnio / libzip … */
    n += load_dir(server, 0);     /* libjvm */
    (void) arch;
    free(dir);
    LOGI("预加载 %d 个 .so", n);
    return n;
}

/**
 * 创建 JVM 并返回一个探针字符串（java.version / os.arch），用于验证运行时是否真的可用。
 * options 里不用 -cp：这里不跑 Minecraft，只跑 JNI 调用。
 */
JNIEXPORT jstring JNICALL
Java_com_cubelauncher_android_AndroidJvm_nativeProbe(JNIEnv *env, jclass cls, jstring jreDir,
                                                    jstring tmpDir, jint maxHeapMb) {
    char *dir = jstr(env, jreDir);
    char *tmp = jstr(env, tmpDir);
    char libjvm[1024];
    snprintf(libjvm, sizeof(libjvm), "%s/lib/server/libjvm.so", dir ? dir : "");

    if (!g_libjvm) {
        g_libjvm = dlopen(libjvm, RTLD_NOW | RTLD_GLOBAL);
        if (!g_libjvm) {
            LOGE("加载 libjvm 失败 %s: %s", libjvm, dlerror());
            char msg[1200];
            snprintf(msg, sizeof(msg), "加载 libjvm 失败：%s", dlerror());
            free(dir); free(tmp);
            return (*env)->NewStringUTF(env, msg);
        }
    }

    if (!g_vm) {
        CreateJavaVMFn create = (CreateJavaVMFn) dlsym(g_libjvm, "JNI_CreateJavaVM");
        if (!create) {
            free(dir); free(tmp);
            return (*env)->NewStringUTF(env, "libjvm 里没有 JNI_CreateJavaVM 符号");
        }
        char heap[32], home[1200], tmpOpt[1200], libPath[1200], bootcp[1200];
        snprintf(heap, sizeof(heap), "-Xmx%dM", maxHeapMb > 0 ? maxHeapMb : 1024);
        snprintf(home, sizeof(home), "-Djava.home=%s", dir);
        snprintf(tmpOpt, sizeof(tmpOpt), "-Djava.io.tmpdir=%s", tmp);
        /* 让 JVM 自己的 native 库也能按绝对路径找到 */
        snprintf(libPath, sizeof(libPath), "-Djava.library.path=%s/lib:%s/lib/server", dir, dir);
        snprintf(bootcp, sizeof(bootcp), "-Xbootclasspath/a:%s/lib", dir);

        JavaVMOption opts[6];
        opts[0].optionString = heap;
        opts[1].optionString = home;
        opts[2].optionString = tmpOpt;
        opts[3].optionString = libPath;
        opts[4].optionString = "-Dfile.encoding=UTF-8";
        opts[5].optionString = bootcp;

        JavaVMInitArgs args;
        args.version = JNI_VERSION_1_6;
        args.nOptions = 6;
        args.options = opts;
        args.ignoreUnrecognized = JNI_TRUE;

        JNIEnv *jenv = NULL;
        jint rc = create(&g_vm, (void **) &jenv, &args);
        if (rc != JNI_OK || !g_vm) {
            LOGE("JNI_CreateJavaVM 返回 %d", rc);
            char msg[200];
            snprintf(msg, sizeof(msg), "JNI_CreateJavaVM 失败，返回码 %d（先看是不是 .so 没预加载全）", rc);
            free(dir); free(tmp);
            return (*env)->NewStringUTF(env, msg);
        }
    }

    /* 在新建的 JVM 里调 System.getProperty，证明 Java 侧真的能执行字节码 */
    JNIEnv *jenv = NULL;
    if ((*g_vm)->GetEnv(g_vm, (void **) &jenv, JNI_VERSION_1_6) != JNI_OK || !jenv) {
        if ((*g_vm)->AttachCurrentThread(g_vm, &jenv, NULL) != JNI_OK || !jenv) {
            free(dir); free(tmp);
            return (*env)->NewStringUTF(env, "JVM 已创建，但当前线程 attach 失败");
        }
    }
    jclass sys = (*jenv)->FindClass(jenv, "java/lang/System");
    jmethodID get = sys ? (*jenv)->GetStaticMethodID(jenv, sys, "getProperty",
                                                     "(Ljava/lang/String;)Ljava/lang/String;") : NULL;
    char out[1024] = "JVM 已创建，但取属性失败";
    if (get) {
        const char *keys[3] = {"java.version", "os.arch", "java.vm.name"};
        char buf[3][256];
        for (int i = 0; i < 3; i++) {
            jstring k = (*jenv)->NewStringUTF(jenv, keys[i]);
            jstring v = (jstring) (*jenv)->CallStaticObjectMethod(jenv, sys, get, k);
            const char *vc = v ? (*jenv)->GetStringUTFChars(jenv, v, NULL) : "-";
            snprintf(buf[i], sizeof(buf[i]), "%s", vc ? vc : "-");
            if (vc) (*jenv)->ReleaseStringUTFChars(jenv, v, vc);
        }
        snprintf(out, sizeof(out), "%s / %s / %s", buf[0], buf[1], buf[2]);
    }
    free(dir); free(tmp);
    return (*env)->NewStringUTF(env, out);
}

/* ---------- 第 2 块：把图形层跑起来 ---------- */

static char g_err[1200];

/**
 * 从 Java 的 Surface 拿 ANativeWindow 指针（十进制 long）。图形层直接用这个指针建 EGL surface。
 * 内部已 ANativeWindow_acquire，窗口销毁时由平台层 release；失败返回 0。
 */
JNIEXPORT jlong JNICALL
Java_com_cubelauncher_android_AndroidJvm_nativeWindowFromSurface(JNIEnv *env, jclass cls, jobject surface) {
    if (!surface) return 0;
    ANativeWindow *w = ANativeWindow_fromSurface(env, surface);
    if (!w) {
        LOGE("ANativeWindow_fromSurface 返回 NULL");
        return 0;
    }
    return (jlong) (intptr_t) w;
}

/** 把 ANativeWindow 的引用计数还回去（图形层退出后调用，避免泄漏一个 buffer 队列）。 */
JNIEXPORT void JNICALL
Java_com_cubelauncher_android_AndroidJvm_nativeWindowRelease(JNIEnv *env, jclass cls, jlong handle) {
    if (handle) ANativeWindow_release((ANativeWindow *) (intptr_t) handle);
}

static int attach(JNIEnv **out) {
    JNIEnv *jenv = NULL;
    if (!g_vm) return -1;
    if ((*g_vm)->GetEnv(g_vm, (void **) &jenv, JNI_VERSION_1_6) != JNI_OK || !jenv) {
        if ((*g_vm)->AttachCurrentThread(g_vm, &jenv, NULL) != JNI_OK || !jenv) return -2;
    }
    *out = jenv;
    return 0;
}

/** 把新 JVM 的 System.out/err 重定向到文件（手机上 stdout 看不到，日志得落盘）。 */
static void redirect_streams(JNIEnv *jenv, const char *path) {
    jclass fosC = (*jenv)->FindClass(jenv, "java/io/FileOutputStream");
    jclass psC = (*jenv)->FindClass(jenv, "java/io/PrintStream");
    jclass sysC = (*jenv)->FindClass(jenv, "java/lang/System");
    if (!fosC || !psC || !sysC) return;
    jmethodID fosInit = (*jenv)->GetMethodID(jenv, fosC, "<init>", "(Ljava/lang/String;Z)V");
    jmethodID psInit = (*jenv)->GetMethodID(jenv, psC, "<init>", "(Ljava/io/OutputStream;)V");
    jmethodID setOut = (*jenv)->GetStaticMethodID(jenv, sysC, "setOut", "(Ljava/io/PrintStream;)V");
    jmethodID setErr = (*jenv)->GetStaticMethodID(jenv, sysC, "setErr", "(Ljava/io/PrintStream;)V");
    if (!fosInit || !psInit || !setOut || !setErr) return;
    jstring p1 = (*jenv)->NewStringUTF(jenv, path);
    jobject fos1 = (*jenv)->NewObject(jenv, fosC, fosInit, p1, JNI_TRUE);
    jobject ps1 = (*jenv)->NewObject(jenv, psC, psInit, fos1);
    jstring p2 = (*jenv)->NewStringUTF(jenv, path);
    jobject fos2 = (*jenv)->NewObject(jenv, fosC, fosInit, p2, JNI_TRUE);
    jobject ps2 = (*jenv)->NewObject(jenv, psC, psInit, fos2);
    if (ps1) (*jenv)->CallStaticVoidMethod(jenv, sysC, setOut, ps1);
    if (ps2) (*jenv)->CallStaticVoidMethod(jenv, sysC, setErr, ps2);
    if ((*jenv)->ExceptionCheck(jenv)) (*jenv)->ExceptionClear(jenv);
}

/**
 * 确保 JVM 存在（只创建一次）。classpath 与 java.library.path 由 Java 侧算好传进来：
 *   classpath   = shim jar + 演示 jar（以后接 MC 时再加游戏类路径）
 *   nativesDir  = 应用 nativeLibraryDir（libcubelwjgl / libcubeglfw / libgl4es 都在这儿）
 * 返回 "" 表示成功，非空为失败原因（带步骤名）。
 */
JNIEXPORT jstring JNICALL
Java_com_cubelauncher_android_AndroidJvm_nativeEnsureVm(JNIEnv *env, jclass cls, jstring jreDir,
                                                       jstring tmpDir, jstring classpath,
                                                       jstring nativesDir, jint maxHeapMb,
                                                       jstring logFile) {
    char *dir = jstr(env, jreDir);
    char *tmp = jstr(env, tmpDir);
    char *cp = jstr(env, classpath);
    char *nat = jstr(env, nativesDir);
    char *logf = jstr(env, logFile);
    g_err[0] = 0;

    if (g_vm) {
        /* 已存在的 JVM 只能配它创建时的 classpath，这里不假装能热换 */
        free(dir); free(tmp); free(cp); free(nat); free(logf);
        return (*env)->NewStringUTF(env, "");
    }

    int n = load_dir_join(dir, "/lib", 0) + load_dir_join(dir, "/lib/server", 0);
    if (n <= 0) {
        snprintf(g_err, sizeof(g_err), "预加载 JRE .so 失败（%d 个）：检查 %s/lib", n, dir ? dir : "?");
        free(dir); free(tmp); free(cp); free(nat); free(logf);
        return (*env)->NewStringUTF(env, g_err);
    }

    char libjvm[1200];
    snprintf(libjvm, sizeof(libjvm), "%s/lib/server/libjvm.so", dir ? dir : "");
    g_libjvm = dlopen(libjvm, RTLD_NOW | RTLD_GLOBAL);
    if (!g_libjvm) {
        snprintf(g_err, sizeof(g_err), "加载 libjvm 失败：%s", dlerror());
        free(dir); free(tmp); free(cp); free(nat); free(logf);
        return (*env)->NewStringUTF(env, g_err);
    }
    CreateJavaVMFn create = (CreateJavaVMFn) dlsym(g_libjvm, "JNI_CreateJavaVM");
    if (!create) {
        snprintf(g_err, sizeof(g_err), "libjvm 里没有 JNI_CreateJavaVM 符号");
        free(dir); free(tmp); free(cp); free(nat); free(logf);
        return (*env)->NewStringUTF(env, g_err);
    }

    static char o_heap[32], o_home[1200], o_tmp[1200], o_cp[8192], o_libpath[2400], o_boot[1200];
    snprintf(o_heap, sizeof(o_heap), "-Xmx%dM", maxHeapMb > 0 ? maxHeapMb : 2048);
    snprintf(o_home, sizeof(o_home), "-Djava.home=%s", dir ? dir : "");
    snprintf(o_tmp, sizeof(o_tmp), "-Djava.io.tmpdir=%s", tmp ? tmp : "/tmp");
    snprintf(o_cp, sizeof(o_cp), "-Djava.class.path=%s", cp ? cp : "");
    /* natives 顺序：应用 nativeLibraryDir 在前（我们的桥接层），JRE 自己的库在后 */
    snprintf(o_libpath, sizeof(o_libpath), "-Djava.library.path=%s:%s/lib:%s/lib/server",
             nat ? nat : "", dir ? dir : "", dir ? dir : "");
    snprintf(o_boot, sizeof(o_boot), "-Xbootclasspath/a:%s/lib", dir ? dir : "");

    JavaVMOption opts[7];
    opts[0].optionString = o_heap;
    opts[1].optionString = o_home;
    opts[2].optionString = o_tmp;
    opts[3].optionString = o_cp;
    opts[4].optionString = o_libpath;
    opts[5].optionString = "-Dfile.encoding=UTF-8";
    opts[6].optionString = o_boot;

    JavaVMInitArgs args;
    args.version = JNI_VERSION_1_6;
    args.nOptions = 7;
    args.options = opts;
    args.ignoreUnrecognized = JNI_TRUE;

    JNIEnv *jenv = NULL;
    jint rc = create(&g_vm, (void **) &jenv, &args);
    if (rc != JNI_OK || !g_vm) {
        snprintf(g_err, sizeof(g_err), "JNI_CreateJavaVM 返回 %d（先看 .so 是否预加载全、-Xmx 是否超限）", rc);
        free(dir); free(tmp); free(cp); free(nat); free(logf);
        return (*env)->NewStringUTF(env, g_err);
    }

    JNIEnv *j = NULL;
    attach(&j);
    if (j && logf && logf[0]) redirect_streams(j, logf);
    if (j) {
        jclass sys = (*j)->FindClass(j, "java/lang/System");
        jmethodID get = sys ? (*j)->GetStaticMethodID(j, sys, "getProperty",
                "(Ljava/lang/String;)Ljava/lang/String;") : NULL;
        if (get) {
            jstring k = (*j)->NewStringUTF(j, "java.version");
            jstring v = (jstring) (*j)->CallStaticObjectMethod(j, sys, get, k);
            const char *vc = v ? (*j)->GetStringUTFChars(j, v, NULL) : "?";
            LOGI("JVM 已创建：Java %s", vc ? vc : "?");
            if (vc) (*j)->ReleaseStringUTFChars(j, v, vc);
        }
    }
    free(dir); free(tmp); free(cp); free(nat); free(logf);
    return (*env)->NewStringUTF(env, "");
}

/**
 * 在新 JVM 里执行 mainClass 的 static void main(String[])。
 * 返回 "" 表示正常返回，非空为异常摘要（异常已被清掉，不污染调用方）。
 */
JNIEXPORT jstring JNICALL
Java_com_cubelauncher_android_AndroidJvm_nativeRunMain(JNIEnv *env, jclass cls, jstring mainClass,
                                                      jobjectArray argsArr) {
    JNIEnv *j = NULL;
    if (attach(&j) != 0) {
        return (*env)->NewStringUTF(env, "JVM 还没创建或 attach 失败");
    }
    const char *cn = mainClass ? (*env)->GetStringUTFChars(env, mainClass, NULL) : "";
    /* 类名用点号，JNI 要斜杠 */
    char path[512];
    snprintf(path, sizeof(path), "%s", cn ? cn : "");
    for (char *p = path; *p; p++) if (*p == '.') *p = '/';

    jclass clz = (*j)->FindClass(j, path);
    if (!clz) {
        if ((*j)->ExceptionCheck(j)) {
            jobject t = (*j)->ExceptionOccurred(j);
            (*j)->ExceptionClear(j);
            char buf[800];
            jclass tc = (*j)->FindClass(j, "java/lang/Throwable");
            jmethodID ts = tc ? (*j)->GetMethodID(j, tc, "toString", "()Ljava/lang/String;") : NULL;
            jstring s = (tc && ts && t) ? (jstring) (*j)->CallObjectMethod(j, t, ts) : NULL;
            const char *sc = s ? (*j)->GetStringUTFChars(j, s, NULL) : "类加载失败";
            snprintf(buf, sizeof(buf), "找不到主类 %s：%s", path, sc ? sc : "?");
            if (sc) (*j)->ReleaseStringUTFChars(j, s, sc);
            return (*env)->NewStringUTF(env, buf);
        }
        return (*env)->NewStringUTF(env, "找不到主类（classpath 里没有？）");
    }
    jmethodID mainM = (*j)->GetStaticMethodID(j, clz, "main", "([Ljava/lang/String;)V");
    if (!mainM) {
        if ((*j)->ExceptionCheck(j)) (*j)->ExceptionClear(j);
        return (*env)->NewStringUTF(env, "主类没有 static void main(String[])");
    }
    (*j)->CallStaticVoidMethod(j, clz, mainM, argsArr);
    if ((*j)->ExceptionCheck(j)) {
        jobject t = (*j)->ExceptionOccurred(j);
        (*j)->ExceptionClear(j);
        char buf[1200];
        jclass tc = (*j)->FindClass(j, "java/lang/Throwable");
        jmethodID ts = tc ? (*j)->GetMethodID(j, tc, "toString", "()Ljava/lang/String;") : NULL;
        jstring s = (tc && ts && t) ? (jstring) (*j)->CallObjectMethod(j, t, ts) : NULL;
        const char *sc = s ? (*j)->GetStringUTFChars(j, s, NULL) : "未知异常";
        snprintf(buf, sizeof(buf), "main 抛出异常：%s", sc ? sc : "?");
        if (sc) (*j)->ReleaseStringUTFChars(j, s, sc);
        return (*env)->NewStringUTF(env, buf);
    }
    return (*env)->NewStringUTF(env, "");
}

/** 卸载 JVM（进程要退出、或需要重装运行时时用）。 */
JNIEXPORT jint JNICALL
Java_com_cubelauncher_android_AndroidJvm_nativeShutdown(JNIEnv *env, jclass cls) {
    if (g_vm) {
        (*g_vm)->DestroyJavaVM(g_vm);
        g_vm = NULL;
    }
    if (g_libjvm) {
        dlclose(g_libjvm);
        g_libjvm = NULL;
    }
    return 0;
}
