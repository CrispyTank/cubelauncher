# LWJGL3 兼容层覆盖范围

Minecraft 1.20.1 的字节码是按 **LWJGL 3.3.x** 的类名/包名/方法签名调用的，所以手机端不能用官方
LWJGL 的 jar（它带桌面 glfw/OpenAL 原生库，Android 上根本装不上）。本仓库里的 `lwjgl-shim/`
是一份**自己写的**最小实现：Java 方法签名与 LWJGL 对齐，native 方法名统一 `nXxx`，全部由
`libcubelwjgl.so` 用标准 JNI 名导出（`Java_org_lwjgl_opengl_GL11_nglClear` 这种），
底层再经 `libcubeglfw.so`（窗口/EGL 上下文/输入）和 `libgl4es.so`（GL→GLES 翻译）落地。

*没有*使用任何 GPL 代码（PojavLauncher / PojavLib 的源码与二进制都不参与）。

## 各包状态

| 类 | 状态 | 说明 |
| --- | --- | --- |
| `org.lwjgl.glfw.GLFW` | 可用（42 个方法） | init/terminate/createWindow/destroyWindow/makeContextCurrent/swapBuffers/pollEvents/windowShouldClose/framebufferSize/getTime/procAddress/clipboard/cursor/键鼠状态/window hint；monitor、vidmode、image、cursor 对象仍是空实现 |
| `org.lwjgl.glfw.CubeWindowBridge` | 可用（扩展，非 LWJGL 标准） | `createFromNativeHandle`（Android Surface → ANativeWindow）、`createPbuffer`（自检）、`contextInfo`、`readPixels`、`pushEvent` |
| `org.lwjgl.glfw.Callbacks` + 4 个回调 | 可用 | error / key / mouseButton / cursorPos 四类槽位与内部派发；char / scroll / resize / focus 还没接 Java setter |
| `org.lwjgl.system.MemoryUtil` | 可用（47 个方法） | alloc/free/address(get+put 各宽度)/ByteBuffer~LongBuffer 视图/memSetMemory/memCopy/memUTF8；`Unsafe` 读 direct buffer 地址，JDK17 下不需要 `setAccessible` |
| `org.lwjgl.system.MemoryStack` / `Configuration` | 部分 | MemoryStack 为固定 64KB 水位栈；Configuration 为占位实现（读环境变量/默认值） |
| `org.lwjgl.BufferUtils` / `PointerBuffer` | 可用 | 与 LWJGL 同名同签名 |
| `org.lwjgl.opengl.GL` / `GLCapabilities` | 可用 | `createCapabilities()` 真读 GL_VERSION/RENDERER/VENDOR 并解析版本号，字段 `OpenGL20/30/31/32/33` 按实际上下文置位 |
| `org.lwjgl.opengl.GL11` | 可用（95 个方法） | 常量齐全；立即模式（glBegin/glVertex/glColor/矩阵栈/正交投影）、清屏、viewport、readPixels、纹理、getString/getError 等都在 |
| `org.lwjgl.opengl.GL15` | 常量 + VAO/VBO 常用函数在 GL20/GL30 里 | `glGenBuffers/glBindBuffer/glBufferData` 在 GL20，`glGenVertexArrays/glBindVertexArray` 在 GL30 |
| `org.lwjgl.opengl.GL20` | 可用（62 个方法） | 着色器编译/链接/info log、uniform（含 `glUniformMatrix4fv` 的 FloatBuffer 与 float[] 两个重载）、属性指针、VBO |
| `org.lwjgl.opengl.GL30` | 可用（6 个方法） | VAO 生成/绑定/删除 |
| `org.lwjgl.opengl.GL12/13/14/15/31/32/33` | 仅常量 | 先保证类与常量存在，函数等 MC 真正缺符号时再补（不给假实现） |
| `org.lwjgl.openal.AL/ALC/AL10/AL11` | 骨架 | 类与方法名齐全，调用抛 `UnsupportedOperationException`；音频后端（OpenSL/AAudio）是下一块 |
| `org.lwjgl.stb.STBImage/STBVorbis` | 骨架 | 同上；MC 的图标/音效解码要用，需接 stb 或自写解码器 |

## 覆盖数目（自动统计）

- 26 个类、389 个公开方法（下面这份清单由 `scripts/gen-lwjgl-surface.sh` 从 jar 直接生成，不手抄）
- 带 native 方法的类 7 个：`MemoryUtil / GLFW / CubeWindowBridge / GL / GL11 / GL20 / GL30`
- JNI 符号与 Java native 方法：**122 对，双向比对零缺失、零孤儿**（host `.so` 与三个 Android ABI 都核过）

## 距离「跑 Minecraft」还差什么（如实列）

1. `GLFW` 的 monitor/vidmode/GLFWImage/自定义光标：MC 启动时会查显示器与 DPI。
2. `GL33` 与更完整的 `GL30/31/32` 函数面（MC 1.20.1 的 Blaze3D 用 3.3 core 语义）。
3. `OpenAL` 真实后端 + `STBImage` 解码（标题屏之前的声音与贴图加载）。
4. `GLFW` 的 char/scroll/resize/focus 回调与 Java 虚拟键盘（输入还没打通到游戏内）。
5. `MemoryStack` 的完整对齐语义（MC 大量用 `stackPush/pop` 传矩阵）。

这五条是第 3 块（启动参数接线 + 符号补齐）的工作量，本轮只到「窗口 + 清屏 + 着色器三角形 + 立即模式」这一层，且已经在 host 上端到端跑通（见 `docs/手机运行层.md` 的实测输出）。

---

## 方法清单（从 jar 生成）

<!-- 由 scripts/gen-lwjgl-surface.sh 自动生成；实现说明见 docs/lwjgl-surface.md -->

### `org.lwjgl.BufferUtils`

```java
public static java.nio.ByteBuffer createByteBuffer(int);
public static java.nio.ShortBuffer createShortBuffer(int);
public static java.nio.IntBuffer createIntBuffer(int);
public static java.nio.FloatBuffer createFloatBuffer(int);
public static java.nio.DoubleBuffer createDoubleBuffer(int);
public static java.nio.LongBuffer createLongBuffer(int);
public static org.lwjgl.PointerBuffer createPointerBuffer(int);
```

### `org.lwjgl.glfw.Callbacks`

```java
public static org.lwjgl.glfw.GLFWErrorCallback glfwSetErrorCallback(org.lwjgl.glfw.GLFWErrorCallbackI);
public static org.lwjgl.glfw.GLFWKeyCallback glfwSetKeyCallback(long, org.lwjgl.glfw.GLFWKeyCallbackI);
public static org.lwjgl.glfw.GLFWMouseButtonCallback glfwSetMouseButtonCallback(long, org.lwjgl.glfw.GLFWMouseButtonCallbackI);
public static org.lwjgl.glfw.GLFWCursorPosCallback glfwSetCursorPosCallback(long, org.lwjgl.glfw.GLFWCursorPosCallbackI);
```

### `org.lwjgl.glfw.CubeWindowBridge`

```java
public static long createFromNativeHandle(long, int, int);
public static long createPbuffer(int, int);
public static java.lang.String contextInfo(long);
public static int readPixels(long, int, int, int, int, java.nio.ByteBuffer);
public static int readPixels(long, int, int, int, int, long);
public static void pushEvent(long, int, int, int, int, double, double);
```

### `org.lwjgl.glfw.GLFW`

```java
public static boolean glfwInit();
public static void glfwTerminate();
public static void glfwDefaultWindowHints();
public static void glfwWindowHint(int, int);
public static long glfwCreateWindow(int, int, java.lang.CharSequence, long, long);
public static long glfwCreateWindow(int, int, java.lang.CharSequence);
public static void glfwDestroyWindow(long);
public static void glfwMakeContextCurrent(long);
public static long glfwGetCurrentContext();
public static void glfwSwapBuffers(long);
public static void glfwSwapInterval(int);
public static void glfwPollEvents();
public static void glfwWaitEvents();
public static boolean glfwWindowShouldClose(long);
public static void glfwSetWindowShouldClose(long, boolean);
public static void glfwGetFramebufferSize(long, int[], int[]);
public static void glfwGetFramebufferSize(long, java.nio.IntBuffer, java.nio.IntBuffer);
public static void glfwGetWindowSize(long, int[], int[]);
public static void glfwGetWindowSize(long, java.nio.IntBuffer, java.nio.IntBuffer);
public static void glfwSetWindowSize(long, int, int);
public static double glfwGetTime();
public static void glfwSetWindowTitle(long, java.lang.CharSequence);
public static void glfwShowWindow(long);
public static void glfwHideWindow(long);
public static long glfwGetProcAddress(java.lang.CharSequence);
public static java.lang.String glfwGetVersionString();
public static void glfwGetVersion(int[], int[], int[]);
public static int glfwGetError(java.nio.ByteBuffer);
public static java.lang.String glfwGetClipboardString(long);
public static void glfwSetClipboardString(long, java.lang.CharSequence);
public static void glfwGetCursorPos(long, double[], double[]);
public static void glfwGetCursorPos(long, java.nio.DoubleBuffer, java.nio.DoubleBuffer);
public static void glfwSetCursorPos(long, double, double);
public static int glfwGetKey(long, int);
public static int glfwGetMouseButton(long, int);
public static void glfwSetInputMode(long, int, int);
public static int glfwGetInputMode(long, int);
public static java.lang.String glfwGetKeyName(int, int);
public static org.lwjgl.glfw.GLFWErrorCallback glfwSetErrorCallback(org.lwjgl.glfw.GLFWErrorCallbackI);
public static org.lwjgl.glfw.GLFWKeyCallback glfwSetKeyCallback(long, org.lwjgl.glfw.GLFWKeyCallbackI);
public static org.lwjgl.glfw.GLFWMouseButtonCallback glfwSetMouseButtonCallback(long, org.lwjgl.glfw.GLFWMouseButtonCallbackI);
public static org.lwjgl.glfw.GLFWCursorPosCallback glfwSetCursorPosCallback(long, org.lwjgl.glfw.GLFWCursorPosCallbackI);
```

### `org.lwjgl.glfw.GLFWCursorPosCallback`

```java
public org.lwjgl.glfw.GLFWCursorPosCallback(org.lwjgl.glfw.GLFWCursorPosCallbackI);
public static org.lwjgl.glfw.GLFWCursorPosCallback create(org.lwjgl.glfw.GLFWCursorPosCallbackI);
public void invoke(long, double, double);
public org.lwjgl.glfw.GLFWCursorPosCallback set(long);
public void free();
```

### `org.lwjgl.glfw.GLFWCursorPosCallbackI`

```java
public abstract void invoke(long, double, double);
```

### `org.lwjgl.glfw.GLFWErrorCallback`

```java
public org.lwjgl.glfw.GLFWErrorCallback(org.lwjgl.glfw.GLFWErrorCallbackI);
public static org.lwjgl.glfw.GLFWErrorCallback create();
public static org.lwjgl.glfw.GLFWErrorCallback create(org.lwjgl.glfw.GLFWErrorCallbackI);
public void invoke(int, long);
public org.lwjgl.glfw.GLFWErrorCallback set();
public void free();
public static java.lang.String getDescription(long);
```

### `org.lwjgl.glfw.GLFWErrorCallbackI`

```java
public abstract void invoke(int, long);
```

### `org.lwjgl.glfw.GLFWKeyCallback`

```java
public org.lwjgl.glfw.GLFWKeyCallback(org.lwjgl.glfw.GLFWKeyCallbackI);
public static org.lwjgl.glfw.GLFWKeyCallback create(org.lwjgl.glfw.GLFWKeyCallbackI);
public void invoke(long, int, int, int, int);
public org.lwjgl.glfw.GLFWKeyCallback set(long);
public void free();
```

### `org.lwjgl.glfw.GLFWKeyCallbackI`

```java
public abstract void invoke(long, int, int, int, int);
```

### `org.lwjgl.glfw.GLFWMouseButtonCallback`

```java
public org.lwjgl.glfw.GLFWMouseButtonCallback(org.lwjgl.glfw.GLFWMouseButtonCallbackI);
public static org.lwjgl.glfw.GLFWMouseButtonCallback create(org.lwjgl.glfw.GLFWMouseButtonCallbackI);
public void invoke(long, int, int, int);
public org.lwjgl.glfw.GLFWMouseButtonCallback set(long);
public void free();
```

### `org.lwjgl.glfw.GLFWMouseButtonCallbackI`

```java
public abstract void invoke(long, int, int, int);
```

### `org.lwjgl.openal.AL10`

```java
public static void alGenSources(java.nio.IntBuffer);
public static void alDeleteSources(java.nio.IntBuffer);
public static void alSourcePlay(int);
public static void alSourcePause(int);
public static void alSourceStop(int);
public static void alSourceRewind(int);
public static void alGenBuffers(java.nio.IntBuffer);
public static void alDeleteBuffers(java.nio.IntBuffer);
public static void alBufferData(int, int, java.nio.ByteBuffer, int);
public static void alSourcei(int, int, int);
public static int alGetError();
```

### `org.lwjgl.openal.AL11`

```java
public static void alSourcePlayv(java.nio.IntBuffer);
public static void alSourcePausev(java.nio.IntBuffer);
public static void alSourceStopv(java.nio.IntBuffer);
```

### `org.lwjgl.opengl.GL`

```java
public static org.lwjgl.opengl.GLCapabilities createCapabilities();
public static org.lwjgl.opengl.GLCapabilities getCapabilities();
public static void glGetIntegerv(int, java.nio.IntBuffer);
public static void glGetIntegerv(int, int[]);
public static void glGetFloatv(int, java.nio.FloatBuffer);
public static java.lang.String glGetString(int);
```

### `org.lwjgl.opengl.GL11`

```java
public static native void nglClear(int);
public static native void nglClearColor(float, float, float, float);
public static native void nglClearDepth(double);
public static native void nglClearDepthf(float);
public static native void nglViewport(int, int, int, int);
public static native void nglScissor(int, int, int, int);
public static native void nglEnable(int);
public static native void nglDisable(int);
public static native void nglBlendFunc(int, int);
public static native void nglBlendFuncSeparate(int, int, int, int);
public static native void nglDepthFunc(int);
public static native void nglDepthMask(boolean);
public static native void nglMatrixMode(int);
public static native void nglLoadIdentity();
public static native void nglPushMatrix();
public static native void nglPopMatrix();
public static native void nglTranslatef(float, float, float);
public static native void nglRotatef(float, float, float, float);
public static native void nglScalef(float, float, float);
public static native void nglOrtho(double, double, double, double, double, double);
public static native void nglFrustum(double, double, double, double, double, double);
public static native void nglBegin(int);
public static native void nglEnd();
public static native void nglVertex2f(float, float);
public static native void nglVertex3f(float, float, float);
public static native void nglColor3f(float, float, float);
public static native void nglColor4f(float, float, float, float);
public static native void nglTexCoord2f(float, float);
public static native void nglNormal3f(float, float, float);
public static native void nglReadPixels(int, int, int, int, int, int, long);
public static native java.lang.String nglGetString(int);
public static native int nglGetError();
public static native void nglGetIntegerv(int, long);
public static native void nglGetFloatv(int, long);
public static native void nglFinish();
public static native void nglFlush();
public static native void nglLineWidth(float);
public static native void nglGenTextures(int, long);
public static native void nglDeleteTextures(int, long);
public static native void nglBindTexture(int, int);
public static native void nglTexImage2D(int, int, int, int, int, int, int, int, long);
public static native void nglTexParameteri(int, int, int);
public static native void nglTexParameterf(int, int, float);
public static native void nglPixelStorei(int, int);
public static native void nglDrawArrays(int, int, int);
public static native void nglDrawElements(int, int, int, long);
public static void glClear(int);
public static void glClearColor(float, float, float, float);
public static void glClearDepth(double);
public static void glClearDepthf(float);
public static void glViewport(int, int, int, int);
public static void glScissor(int, int, int, int);
public static void glEnable(int);
public static void glDisable(int);
public static void glBlendFunc(int, int);
public static void glBlendFuncSeparate(int, int, int, int);
public static void glDepthFunc(int);
public static void glDepthMask(boolean);
public static void glMatrixMode(int);
public static void glLoadIdentity();
public static void glPushMatrix();
public static void glPopMatrix();
public static void glTranslatef(float, float, float);
public static void glRotatef(float, float, float, float);
public static void glScalef(float, float, float);
public static void glOrtho(double, double, double, double, double, double);
public static void glFrustum(double, double, double, double, double, double);
public static void glBegin(int);
public static void glEnd();
public static void glVertex2f(float, float);
public static void glVertex3f(float, float, float);
public static void glColor3f(float, float, float);
public static void glColor4f(float, float, float, float);
public static void glTexCoord2f(float, float);
public static void glNormal3f(float, float, float);
public static void glReadPixels(int, int, int, int, int, int, java.nio.ByteBuffer);
public static void glReadPixels(int, int, int, int, int, int, long);
public static java.lang.String glGetString(int);
public static int glGetError();
public static void glGetIntegerv(int, java.nio.IntBuffer);
public static void glGetIntegerv(int, int[]);
public static void glGetFloatv(int, java.nio.FloatBuffer);
public static void glFinish();
public static void glFlush();
public static void glLineWidth(float);
public static void glGenTextures(int, java.nio.IntBuffer);
public static void glDeleteTextures(int, java.nio.IntBuffer);
public static void glBindTexture(int, int);
public static void glTexImage2D(int, int, int, int, int, int, int, int, java.nio.ByteBuffer);
public static void glTexParameteri(int, int, int);
public static void glTexParameterf(int, int, float);
public static void glPixelStorei(int, int);
public static void glDrawArrays(int, int, int);
public static void glDrawElements(int, int, int, java.nio.ByteBuffer);
public static void glDrawElements(int, int, int, long);
```

### `org.lwjgl.opengl.GL20`

```java
public static native int nglCreateShader(int);
public static native void nglShaderSource(int, long, int);
public static native void nglCompileShader(int);
public static native int nglGetShaderi(int, int);
public static native java.lang.String nglGetShaderInfoLog(int);
public static native int nglCreateProgram();
public static native void nglAttachShader(int, int);
public static native void nglLinkProgram(int);
public static native int nglGetProgrami(int, int);
public static native java.lang.String nglGetProgramInfoLog(int);
public static native void nglUseProgram(int);
public static native void nglDeleteShader(int);
public static native void nglDeleteProgram(int);
public static native int nglGetUniformLocation(int, long);
public static native void nglUniform1i(int, int);
public static native void nglUniform1f(int, float);
public static native void nglUniform2f(int, float, float);
public static native void nglUniform3f(int, float, float, float);
public static native void nglUniform4f(int, float, float, float, float);
public static native void nglUniformMatrix4fv(int, int, boolean, long);
public static native int nglGetAttribLocation(int, long);
public static native void nglBindAttribLocation(int, int, long);
public static native void nglGenBuffers(int, long);
public static native void nglBindBuffer(int, int);
public static native void nglBufferData(int, long, long, int);
public static native void nglDeleteBuffers(int, long);
public static native void nglEnableVertexAttribArray(int);
public static native void nglVertexAttribPointer(int, int, int, boolean, int, long);
public static int glCreateShader(int);
public static void glShaderSource(int, java.lang.CharSequence);
public static void glShaderSource(int, java.nio.ByteBuffer);
public static void glCompileShader(int);
public static int glGetShaderi(int, int);
public static java.lang.String glGetShaderInfoLog(int);
public static void glGetShaderInfoLog(int, java.nio.IntBuffer, java.nio.ByteBuffer);
public static int glCreateProgram();
public static void glAttachShader(int, int);
public static void glLinkProgram(int);
public static int glGetProgrami(int, int);
public static java.lang.String glGetProgramInfoLog(int);
public static void glGetProgramInfoLog(int, java.nio.IntBuffer, java.nio.ByteBuffer);
public static void glUseProgram(int);
public static void glDeleteShader(int);
public static void glDeleteProgram(int);
public static int glGetUniformLocation(int, java.lang.CharSequence);
public static void glUniform1i(int, int);
public static void glUniform1f(int, float);
public static void glUniform2f(int, float, float);
public static void glUniform3f(int, float, float, float);
public static void glUniform4f(int, float, float, float, float);
public static void glUniformMatrix4fv(int, int, boolean, java.nio.FloatBuffer);
public static void glUniformMatrix4fv(int, int, boolean, float[]);
public static int glGetAttribLocation(int, java.lang.CharSequence);
public static void glBindAttribLocation(int, int, java.lang.CharSequence);
public static void glGenBuffers(int, java.nio.IntBuffer);
public static void glBindBuffer(int, int);
public static void glBufferData(int, long, java.nio.ByteBuffer, int);
public static void glBufferData(int, long, long, int);
public static void glDeleteBuffers(int, java.nio.IntBuffer);
public static void glEnableVertexAttribArray(int);
public static void glVertexAttribPointer(int, int, int, boolean, int, java.nio.FloatBuffer);
public static void glVertexAttribPointer(int, int, int, boolean, int, long);
```

### `org.lwjgl.opengl.GL30`

```java
public static native void nglGenVertexArrays(int, long);
public static native void nglBindVertexArray(int);
public static native void nglDeleteVertexArrays(int, long);
public static void glGenVertexArrays(int, java.nio.IntBuffer);
public static void glBindVertexArray(int);
public static void glDeleteVertexArrays(int, java.nio.IntBuffer);
```

### `org.lwjgl.opengl.GLCapabilities`

```java
public int glVersionMajor;
public int glVersionMinor;
public java.lang.String GL_VERSION;
public java.lang.String GL_RENDERER;
public java.lang.String GL_VENDOR;
public java.lang.String GL_EXTENSIONS;
public boolean OpenGL11;
public boolean OpenGL12;
public boolean OpenGL13;
public boolean OpenGL14;
public boolean OpenGL15;
public boolean OpenGL20;
public boolean OpenGL21;
public boolean OpenGL30;
public boolean OpenGL31;
public boolean OpenGL32;
public boolean OpenGL33;
public boolean OpenGL40;
public boolean OpenGL41;
public boolean OpenGL42;
public boolean OpenGL43;
public boolean OpenGL44;
public boolean OpenGL45;
public boolean OpenGL46;
public boolean GLES;
public boolean GL_ES_VERSION_2_0;
public boolean GL_ES_VERSION_3_0;
public boolean GL_ES_VERSION_3_1;
public boolean GL_ES_VERSION_3_2;
public org.lwjgl.opengl.GLCapabilities();
public java.lang.String toString();
```

### `org.lwjgl.PointerBuffer`

```java
public org.lwjgl.PointerBuffer(int);
public static org.lwjgl.PointerBuffer allocateDirect(int);
public int capacity();
public int position();
public org.lwjgl.PointerBuffer position(int);
public int limit();
public org.lwjgl.PointerBuffer limit(int);
public int remaining();
public boolean hasRemaining();
public long get();
public long get(int);
public org.lwjgl.PointerBuffer put(long);
public org.lwjgl.PointerBuffer put(int, long);
public org.lwjgl.PointerBuffer get(long[], int, int);
public org.lwjgl.PointerBuffer put(org.lwjgl.PointerBuffer);
public long[] array();
public java.nio.LongBuffer longBuffer();
public org.lwjgl.PointerBuffer slice();
```

### `org.lwjgl.stb.STBImage`

```java
public static java.nio.ByteBuffer stbi_load(java.nio.ByteBuffer, java.nio.IntBuffer, java.nio.IntBuffer, java.nio.IntBuffer, int);
public static java.nio.ByteBuffer stbi_load_from_memory(java.nio.ByteBuffer, java.nio.IntBuffer, java.nio.IntBuffer, java.nio.IntBuffer, int);
public static void stbi_image_free(java.nio.ByteBuffer);
public static java.lang.String stbi_failure_reason();
```

### `org.lwjgl.stb.STBVorbis`

```java
public static long stb_vorbis_open_memory(java.nio.ByteBuffer, java.nio.IntBuffer, java.nio.IntBuffer, java.nio.IntBuffer);
public static void stb_vorbis_close(long);
public static int stb_vorbis_get_samples(long, java.nio.IntBuffer, java.nio.ByteBuffer);
```

### `org.lwjgl.system.Configuration`

```java
public static java.lang.String get(java.lang.String);
public static boolean getBoolean(java.lang.String, boolean);
public static int getInt(java.lang.String, int);
```

### `org.lwjgl.system.Loader`

```java
public static synchronized void load();
```

### `org.lwjgl.system.MemoryStack`

```java
public org.lwjgl.system.MemoryStack(int);
public static org.lwjgl.system.MemoryStack stackPush();
public void stackPop();
public long nMalloc(long);
public long ncalloc(long, int);
public void nfree(long);
public java.nio.ByteBuffer malloc(int);
public java.nio.IntBuffer mallocInts(int);
public java.nio.FloatBuffer mallocFloats(int);
public java.nio.LongBuffer mallocPointers(int);
public java.nio.IntBuffer ints(int...);
public java.nio.FloatBuffer floats(float...);
public java.nio.LongBuffer pointers(long...);
public int getCapacity();
```

### `org.lwjgl.system.MemoryUtil`

```java
public static native long nmemAlloc(long);
public static native void nmemFree(long);
public static long memAlloc(long);
public static long memAlloc(int);
public static void memFree(long);
public static java.nio.ByteBuffer memAllocByteBuffer(int);
public static java.nio.IntBuffer memAllocIntBuffer(int);
public static java.nio.FloatBuffer memAllocFloatBuffer(int);
public static java.nio.LongBuffer memAllocLongBuffer(int);
public static long memAddress(java.nio.Buffer);
public static long memAddress(java.nio.ByteBuffer);
public static long memAddress(java.nio.IntBuffer);
public static long memAddress(java.nio.FloatBuffer);
public static long memAddress(java.nio.ShortBuffer);
public static long memAddress(java.nio.DoubleBuffer);
public static long memAddress(java.nio.LongBuffer);
public static java.nio.ByteBuffer memByteBuffer(long, int);
public static java.nio.ByteBuffer memByteBufferDirect(java.nio.ByteBuffer);
public static java.nio.ShortBuffer memShortBuffer(long, int);
public static java.nio.IntBuffer memIntBuffer(long, int);
public static java.nio.FloatBuffer memFloatBuffer(long, int);
public static java.nio.DoubleBuffer memDoubleBuffer(long, int);
public static java.nio.LongBuffer memLongBuffer(long, int);
public static byte memGetByte(long);
public static short memGetShort(long);
public static int memGetInt(long);
public static long memGetLong(long);
public static float memGetFloat(long);
public static double memGetDouble(long);
public static void memPutByte(long, byte);
public static void memPutShort(long, short);
public static void memPutInt(long, int);
public static void memPutLong(long, long);
public static void memPutFloat(long, float);
public static void memPutDouble(long, double);
public static void memSetMemory(long, long, byte);
public static void memCopy(long, long, long);
public static void memCopy(java.nio.ByteBuffer, java.nio.ByteBuffer, int);
public static java.lang.String memUTF8(long);
public static java.lang.String memUTF8(long, int);
public static java.lang.String memASCII(long);
public static java.lang.String memASCII(long, int);
public static long memAllocUTF8(java.lang.CharSequence);
public static long memAllocUTF8(java.lang.CharSequence, int);
public static long memAllocASCII(java.lang.CharSequence);
public static int strlen(long);
public static java.nio.ByteOrder getByteOrder();
```
