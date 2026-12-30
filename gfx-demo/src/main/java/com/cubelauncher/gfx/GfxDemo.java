/*
 * GfxDemo.java — CubeLauncher 自研 LWJGL 兼容层端到端演示程序。
 *
 * 流程：起窗口（host=pbuffer / Android=ANativeWindow 句柄）→ 打印 GLFW 版本、
 * 上下文信息、GL_VERSION/RENDERER/VENDOR/GLSL → GL20 着色器 + VBO + VAO 画
 * 彩色三角形（正交投影经 glUniformMatrix4fv 上传）→ swap/poll → 最后读中心
 * 像素比对颜色。
 *
 * 用法：
 *   GfxDemo pbuffer:320,240          host 冒烟（离屏 pbuffer）
 *   GfxDemo handle:<decimal>,<w>,<h> Android 上接 Surface 句柄
 *
 * 退出码：0=PASS，1=FAIL。不依赖任何第三方库，纯 JDK + org.lwjgl.* shim。
 */
package com.cubelauncher.gfx;

import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.CubeWindowBridge;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

public final class GfxDemo {

    private static final String VS_SRC =
            "attribute vec3 aPos;\n" +
            "attribute vec3 aColor;\n" +
            "varying vec3 vColor;\n" +
            "uniform mat4 uProj;\n" +
            "void main() {\n" +
            "    gl_Position = uProj * vec4(aPos, 1.0);\n" +
            "    vColor = aColor;\n" +
            "}\n";

    private static final String FS_SRC =
            "precision mediump float;\n" +
            "varying vec3 vColor;\n" +
            "void main() {\n" +
            "    gl_FragColor = vec4(vColor, 1.0);\n" +
            "}\n";

    /** 交织顶点：xyz + rgb，共 18 float。 */
    private static final float[] VERTS = {
            -0.5f, -0.5f, 0.0f,   1.0f, 0.0f, 0.0f,
             0.5f, -0.5f, 0.0f,   0.0f, 1.0f, 0.0f,
             0.0f,  0.5f, 0.0f,   0.0f, 0.0f, 1.0f
    };

    /** 正交投影矩阵（列主序，ortho(-1,1,-1,1,-1,1)）。 */
    private static final float[] PROJ = {
            1.0f, 0.0f, 0.0f, 0.0f,
            0.0f, 1.0f, 0.0f, 0.0f,
            0.0f, 0.0f, -1.0f, 0.0f,
            0.0f, 0.0f, 0.0f, 1.0f
    };

    private GfxDemo() {
    }

    public static void main(String[] args) {
        if (args.length < 1) {
            fail("missing argument: expected pbuffer:<w>,<h> or handle:<dec>,<w>,<h>");
            return;
        }

        String arg = args[0];
        long window;
        long handle = 0;
        int width;
        int height;
        boolean handleMode;

        if (arg.startsWith("pbuffer:")) {
            String[] p = split(arg.substring("pbuffer:".length()));
            width = Integer.parseInt(p[0]);
            height = Integer.parseInt(p[1]);
            handleMode = false;
        } else if (arg.startsWith("handle:")) {
            String[] p = split(arg.substring("handle:".length()));
            handle = Long.parseLong(p[0]);
            width = Integer.parseInt(p[1]);
            height = Integer.parseInt(p[2]);
            handleMode = true;
        } else {
            fail("bad argument: " + arg);
            return;
        }

        if (!GLFW.glfwInit()) {
            fail("glfwInit() returned FALSE");
            return;
        }

        if (handleMode) {
            window = CubeWindowBridge.createFromNativeHandle(handle, width, height);
        } else {
            window = CubeWindowBridge.createPbuffer(width, height);
        }
        if (window == 0) {
            fail("window creation returned 0");
            return;
        }

        GLFW.glfwMakeContextCurrent(window);

        System.out.println("GFXDEMO mode=" + (handleMode ? "handle" : "pbuffer") + " size=" + width + "x" + height);
        System.out.println("GLFW_VERSION=" + GLFW.glfwGetVersionString());
        System.out.println("CONTEXT_INFO=" + CubeWindowBridge.contextInfo(window));
        System.out.println("GL_VERSION=" + safeGetString(GL11.GL_VERSION));
        System.out.println("GL_RENDERER=" + safeGetString(GL11.GL_RENDERER));
        System.out.println("GL_VENDOR=" + safeGetString(GL11.GL_VENDOR));
        System.out.println("GLSL_VERSION=" + safeGetString(GL11.GL_SHADING_LANGUAGE_VERSION));

        GLCapabilities caps = GL.createCapabilities();
        System.out.println("CAPS=" + caps);

        // --- 编译着色器 ---
        int vs = compileShader(GL20.GL_VERTEX_SHADER, VS_SRC);
        int fs = compileShader(GL20.GL_FRAGMENT_SHADER, FS_SRC);
        if (vs == 0 || fs == 0) {
            cleanup(window);
            return;
        }

        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vs);
        GL20.glAttachShader(program, fs);
        GL20.glLinkProgram(program);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
            fail("glLinkProgram failed: " + GL20.glGetProgramInfoLog(program));
            cleanup(window);
            return;
        }
        GL20.glUseProgram(program);

        // --- VAO + VBO ---
        IntBuffer vao = BufferUtils.createIntBuffer(1);
        GL30.glGenVertexArrays(1, vao);
        GL30.glBindVertexArray(vao.get(0));

        IntBuffer vbo = BufferUtils.createIntBuffer(1);
        GL20.glGenBuffers(1, vbo);
        GL20.glBindBuffer(GL20.GL_ARRAY_BUFFER, vbo.get(0));
        FloatBuffer verts = BufferUtils.createFloatBuffer(VERTS.length);
        verts.put(VERTS).rewind();
        long vertsAddr = MemoryUtil.memAddress(verts);
        GL20.glBufferData(GL20.GL_ARRAY_BUFFER, VERTS.length * 4L, vertsAddr, GL20.GL_STATIC_DRAW);
        int locPos = GL20.glGetAttribLocation(program, "aPos");
        int locCol = GL20.glGetAttribLocation(program, "aColor");
        int locProj = GL20.glGetUniformLocation(program, "uProj");
        System.out.println("LOCATIONS aPos=" + locPos + " aColor=" + locCol + " uProj=" + locProj);

        // 绑定 VBO 后，pointer 参数是 VBO 内字节偏移（不是堆外地址）。
        GL20.glEnableVertexAttribArray(locPos);
        GL20.glVertexAttribPointer(locPos, 3, GL11.GL_FLOAT, false, 24, 0L);
        GL20.glEnableVertexAttribArray(locCol);
        GL20.glVertexAttribPointer(locCol, 3, GL11.GL_FLOAT, false, 24, 12L);

        FloatBuffer proj = BufferUtils.createFloatBuffer(PROJ.length);
        proj.put(PROJ).rewind();
        GL20.glUniformMatrix4fv(locProj, 1, false, proj);
        checkError("init attribs");

        // --- 帧循环 ---
        int maxFrames = handleMode ? 300 : 60;
        long lastFps = System.nanoTime();
        int fpsFrames = 0;

        for (int i = 0; i < maxFrames; i++) {
            float r = (float) i / Math.max(1, maxFrames - 1);
            GL11.glClearColor(r, 0.35f, 0.55f, 1.0f);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            GL11.glViewport(0, 0, width, height);

            GL20.glUseProgram(program);
            GL30.glBindVertexArray(vao.get(0));
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);

            GLFW.glfwSwapBuffers(window);
            GLFW.glfwPollEvents();

            if (handleMode) {
                fpsFrames++;
                long now = System.nanoTime();
                if (now - lastFps >= 1_000_000_000L) {
                    System.out.println("FPS=" + fpsFrames + " frame=" + i);
                    fpsFrames = 0;
                    lastFps = now;
                }
                if (GLFW.glfwWindowShouldClose(window)) {
                    System.out.println("GFXDEMO close requested at frame=" + i);
                    break;
                }
            }
        }

        // --- 读回中心像素并比对 ---
        ByteBuffer pixels = BufferUtils.createByteBuffer(width * height * 4);
        int rc = CubeWindowBridge.readPixels(window, 0, 0, width, height, pixels);
        if (rc != 0) {
            fail("glReadPixels failed, rc=" + rc);
            cleanup(window);
            return;
        }

        int cx = width / 2;
        int cy = height / 2;
        int center = (cy * width + cx) * 4;
        int pr = pixels.get(center) & 0xFF;
        int pg = pixels.get(center + 1) & 0xFF;
        int pb = pixels.get(center + 2) & 0xFF;
        int pa = pixels.get(center + 3) & 0xFF;

        int corner = 0;
        int br = pixels.get(corner) & 0xFF;
        int bg = pixels.get(corner + 1) & 0xFF;
        int bb = pixels.get(corner + 2) & 0xFF;
        int ba = pixels.get(corner + 3) & 0xFF;

        System.out.println("PIXEL center=(" + pr + "," + pg + "," + pb + "," + pa + ") corner=("
                + br + "," + bg + "," + bb + "," + ba + ")");

        if (pa != 255) {
            fail("center alpha=" + pa + " (expected 255)");
            cleanup(window);
            return;
        }
        int diff = Math.abs(pr - br) + Math.abs(pg - bg) + Math.abs(pb - bb);
        if (diff < 30) {
            fail("center pixel too close to background (diff=" + diff + "); triangle did not rasterize");
            cleanup(window);
            return;
        }
        if (pr + pg + pb < 60) {
            fail("center pixel nearly black (" + pr + "," + pg + "," + pb + ")");
            cleanup(window);
            return;
        }

        System.out.println("GFXDEMO PASS pixel=(" + pr + "," + pg + "," + pb + "," + pa + ")");

        // --- 立即模式通路探测（Android=GL4ES 才有 glBegin） ---
        long glBegin = GLFW.glfwGetProcAddress("glBegin");
        if (glBegin != 0) {
            GL11.glClearColor(0.2f, 0.2f, 0.2f, 1.0f);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
            GL11.glBegin(GL11.GL_TRIANGLES);
            GL11.glColor3f(1.0f, 0.0f, 0.0f);
            GL11.glVertex2f(-0.5f, -0.5f);
            GL11.glColor3f(0.0f, 1.0f, 0.0f);
            GL11.glVertex2f(0.5f, -0.5f);
            GL11.glColor3f(0.0f, 0.0f, 1.0f);
            GL11.glVertex2f(0.0f, 0.5f);
            GL11.glEnd();
            GLFW.glfwSwapBuffers(window);
            System.out.println("IMMEDIATE-MODE PASS");
        } else {
            System.out.println("IMMEDIATE-MODE SKIP (无 glBegin)");
        }

        cleanup(window);
    }

    private static int compileShader(int type, String source) {
        int shader = GL20.glCreateShader(type);
        if (shader == 0) {
            fail("glCreateShader returned 0 (type=" + type + ")");
            return 0;
        }
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        int status = GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS);
        if (status == 0) {
            fail("shader compile failed: " + GL20.glGetShaderInfoLog(shader));
            return 0;
        }
        return shader;
    }

    private static void checkError(String tag) {
        int e = GL11.glGetError();
        if (e != GL11.GL_NO_ERROR) {
            System.out.println("GLERROR " + tag + "=0x" + Integer.toHexString(e));
        }
    }

    private static String safeGetString(int name) {
        try {
            String s = GL11.glGetString(name);
            return s == null ? "(null)" : s;
        } catch (Throwable t) {
            return "(error: " + t.getMessage() + ")";
        }
    }

    private static String[] split(String s) {
        return s.split(",");
    }

    private static void cleanup(long window) {
        try {
            GLFW.glfwDestroyWindow(window);
            GLFW.glfwTerminate();
        } catch (Throwable ignored) {
        }
    }

    private static void fail(String message) {
        System.out.println("GFXDEMO FAIL " + message);
        System.exit(1);
    }
}
