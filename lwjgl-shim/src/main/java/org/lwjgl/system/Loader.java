/*
 * Loader.java — 加载 libcubelwjgl.so。
 *
 * 查找顺序：
 *   1. java.library.path / LD_LIBRARY_PATH（System.loadLibrary）
 *   2. 系统属性 cubelwjgl.libpath 指定的绝对路径
 *   3. 仓库内常见 host 构建输出目录（相对工作目录逐个尝试）
 *
 * 只加载一次；加载失败抛出 UnsatisfiedLinkError，消息里写清尝试过的路径。
 */
package org.lwjgl.system;

import java.io.File;

public final class Loader {

    private static boolean loaded = false;

    private Loader() {
    }

    public static synchronized void load() {
        if (loaded) return;
        UnsatisfiedLinkError last = null;

        // 1. 标准库路径
        try {
            System.loadLibrary("cubelwjgl");
            loaded = true;
            return;
        } catch (UnsatisfiedLinkError e) {
            last = e;
        }

        // 2. 系统属性绝对路径
        String prop = System.getProperty("cubelwjgl.libpath");
        if (prop != null && !prop.isEmpty()) {
            try {
                System.load(prop);
                loaded = true;
                return;
            } catch (UnsatisfiedLinkError e) {
                last = e;
            }
        }

        // 3. 仓库内候选目录
        String[] candidates = {
                "android/app/src/main/cpp/cubelwjgl/build/host/libcubelwjgl.so",
                "android/app/src/main/cpp/cubelwjgl/build/libcubelwjgl.so",
                "build/host/libcubelwjgl.so",
                "build/cubelwjgl/libcubelwjgl.so",
        };
        for (String rel : candidates) {
            File f = new File(rel);
            if (f.isFile()) {
                try {
                    System.load(f.getAbsolutePath());
                    loaded = true;
                    return;
                } catch (UnsatisfiedLinkError e) {
                    last = e;
                }
            }
        }

        throw new UnsatisfiedLinkError(
                "Unable to load libcubelwjgl.so (looked up via java.library.path, property cubelwjgl.libpath, "
                        + "and relative build output dirs). Last error: " + last);
    }
}
