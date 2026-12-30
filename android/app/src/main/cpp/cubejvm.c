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
#include <dlfcn.h>
#include <dirent.h>
#include <string.h>
#include <stdlib.h>
#include <stdio.h>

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
    if (!s) return NULL;
    const char *c = (*env)->GetStringUTFChars(env, s, NULL);
    char *out = strdup(c ? c : "");
    if (c) (*env)->ReleaseStringUTFChars(env, s, c);
    return out;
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
