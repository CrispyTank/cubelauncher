/*
 * test_egl_smoke.c —— host 冒烟测试：
 *   覆盖 EGL 初始化 → pbuffer → 清屏取色 → 着色器三角形取色 → 事件队列 →
 *   输入状态 → 单调时钟 → proc 解析 → 销毁，整条链路真跑一遍。
 *
 * 每条用例打印 PASS <描述>；任一失败打印 FAIL <描述> 并以非零码退出。
 */
#define _GNU_SOURCE

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

#include <EGL/egl.h>
#include <GLES2/gl2.h>

#include "cube_window.h"

static int g_failures = 0;

#define CHECK(cond, desc) do { \
    if (cond) { printf("PASS %s\n", desc); fflush(stdout); } \
    else { printf("FAIL %s\n", desc); g_failures++; fflush(stdout); } \
} while (0)

/* ---- GL 入口（全部经 cube_window_get_proc 解析） ---- */
static void* P(const char* name) { return cube_window_get_proc(name); }

typedef void   (*PFN_glViewport)(GLint, GLint, GLsizei, GLsizei);
typedef void   (*PFN_glClearColor)(GLfloat, GLfloat, GLfloat, GLfloat);
typedef void   (*PFN_glClear)(GLbitfield);
typedef void   (*PFN_glReadPixels_fn)(GLint, GLint, GLsizei, GLsizei, GLenum, GLenum, void*);
typedef GLuint (*PFN_glCreateShader)(GLenum);
typedef void   (*PFN_glShaderSource)(GLuint, GLsizei, const GLchar* const*, const GLint*);
typedef void   (*PFN_glCompileShader)(GLuint);
typedef void   (*PFN_glGetShaderiv)(GLuint, GLenum, GLint*);
typedef void   (*PFN_glGetShaderInfoLog)(GLuint, GLsizei, GLsizei*, GLchar*);
typedef GLuint (*PFN_glCreateProgram)(void);
typedef void   (*PFN_glAttachShader)(GLuint, GLuint);
typedef void   (*PFN_glLinkProgram)(GLuint);
typedef void   (*PFN_glGetProgramiv)(GLuint, GLenum, GLint*);
typedef void   (*PFN_glUseProgram)(GLuint);
typedef GLint  (*PFN_glGetAttribLocation)(GLuint, const GLchar*);
typedef void   (*PFN_glBindBuffer)(GLenum, GLuint);
typedef void   (*PFN_glGenBuffers)(GLsizei, GLuint*);
typedef void   (*PFN_glBufferData)(GLenum, GLsizeiptr, const void*, GLenum);
typedef void   (*PFN_glEnableVertexAttribArray)(GLuint);
typedef void   (*PFN_glVertexAttribPointer)(GLuint, GLint, GLenum, GLboolean, GLsizei, const void*);
typedef void   (*PFN_glDrawArrays)(GLenum, GLint, GLsizei);
typedef GLenum (*PFN_glGetError_fn)(void);

static int read_center(unsigned char px[4])
{
    PFN_glReadPixels_fn glReadPixels = (PFN_glReadPixels_fn)P("glReadPixels");
    if (!glReadPixels) return -1;
    glReadPixels(160, 120, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, px);
    return 0;
}

int main(void)
{
    /* a) init */
    int rc = cube_window_init();
    CHECK(rc == 0, "cube_window_init() 返回 0");
    if (rc != 0) {
        printf("  last_error: %s\n", cube_window_last_error());
        return 2;
    }

    /* b) pbuffer 窗口 + context_info 真值 */
    CubeWindow* w = cube_window_create_pbuffer(320, 240);
    CHECK(w != NULL, "cube_window_create_pbuffer(320,240) 非 NULL");
    if (!w) {
        printf("  last_error: %s\n", cube_window_last_error());
        return 2;
    }
    int ww = 0, wh = 0, fw = 0, fh = 0;
    cube_window_size(w, &ww, &wh);
    cube_window_framebuffer_size(w, &fw, &fh);
    CHECK(ww == 320 && wh == 240 && fw == 320 && fh == 240,
          "size / framebuffer_size 返回 320x240");

    /* c) make_current → 清屏 → 读回像素比对 */
    cube_window_make_current(w);
    CHECK(glGetError() == GL_NO_ERROR, "make_current 后无 GL 错误");

    const char* info = cube_window_context_info(w);
    printf("  context_info: %s\n", info);
    CHECK(info != NULL && strstr(info, "EGL") != NULL && strstr(info, "?") == NULL,
          "context_info 为真实 EGL/GLES/渲染器信息（非占位符）");

    PFN_glViewport glViewport = (PFN_glViewport)P("glViewport");
    PFN_glClearColor glClearColor = (PFN_glClearColor)P("glClearColor");
    PFN_glClear glClear = (PFN_glClear)P("glClear");
    PFN_glReadPixels_fn glReadPixels = (PFN_glReadPixels_fn)P("glReadPixels");
    CHECK(glViewport && glClearColor && glClear && glReadPixels,
          "glViewport/glClearColor/glClear/glReadPixels 经 get_proc 解析成功");

    glViewport(0, 0, 320, 240);
    glClearColor(0.2f, 0.4f, 0.6f, 1.0f);
    glClear(GL_COLOR_BUFFER_BIT);

    unsigned char px[4] = { 0, 0, 0, 0 };
    read_center(px);
    int dr = abs((int)px[0] - 51), dg = abs((int)px[1] - 102), db = abs((int)px[2] - 153);
    CHECK(dr <= 2 && dg <= 2 && db <= 2,
          "清屏后中心像素 ≈ (51,102,153)，通道误差 ±2 内");
    printf("  clear px = (%d,%d,%d,%d)\n", px[0], px[1], px[2], px[3]);

    /* d) GLES2 着色器 + VBO 全屏三角形（顶点色），中心像素颜色必须改变 */
    PFN_glCreateShader glCreateShader = (PFN_glCreateShader)P("glCreateShader");
    PFN_glShaderSource glShaderSource = (PFN_glShaderSource)P("glShaderSource");
    PFN_glCompileShader glCompileShader = (PFN_glCompileShader)P("glCompileShader");
    PFN_glGetShaderiv glGetShaderiv = (PFN_glGetShaderiv)P("glGetShaderiv");
    PFN_glGetShaderInfoLog glGetShaderInfoLog = (PFN_glGetShaderInfoLog)P("glGetShaderInfoLog");
    PFN_glCreateProgram glCreateProgram = (PFN_glCreateProgram)P("glCreateProgram");
    PFN_glAttachShader glAttachShader = (PFN_glAttachShader)P("glAttachShader");
    PFN_glLinkProgram glLinkProgram = (PFN_glLinkProgram)P("glLinkProgram");
    PFN_glGetProgramiv glGetProgramiv = (PFN_glGetProgramiv)P("glGetProgramiv");
    PFN_glUseProgram glUseProgram = (PFN_glUseProgram)P("glUseProgram");
    PFN_glGetAttribLocation glGetAttribLocation = (PFN_glGetAttribLocation)P("glGetAttribLocation");
    PFN_glBindBuffer glBindBuffer = (PFN_glBindBuffer)P("glBindBuffer");
    PFN_glGenBuffers glGenBuffers = (PFN_glGenBuffers)P("glGenBuffers");
    PFN_glBufferData glBufferData = (PFN_glBufferData)P("glBufferData");
    PFN_glEnableVertexAttribArray glEnableVertexAttribArray = (PFN_glEnableVertexAttribArray)P("glEnableVertexAttribArray");
    PFN_glVertexAttribPointer glVertexAttribPointer = (PFN_glVertexAttribPointer)P("glVertexAttribPointer");
    PFN_glDrawArrays glDrawArrays = (PFN_glDrawArrays)P("glDrawArrays");
    PFN_glGetError_fn glGetError_fn = (PFN_glGetError_fn)P("glGetError");
    CHECK(glCreateShader && glLinkProgram && glDrawArrays && glGetError_fn,
          "着色器/VBO 所需 GL 入口经 get_proc 解析成功");

    const GLchar* vsrc =
        "attribute vec4 aPos;\n"
        "attribute vec3 aColor;\n"
        "varying vec3 vColor;\n"
        "void main() { gl_Position = aPos; vColor = aColor; }\n";
    const GLchar* fsrc =
        "precision mediump float;\n"
        "varying vec3 vColor;\n"
        "void main() { gl_FragColor = vec4(vColor, 1.0); }\n";

    GLuint vs = glCreateShader(GL_VERTEX_SHADER);
    glShaderSource(vs, 1, &vsrc, NULL);
    glCompileShader(vs);
    GLint vs_ok = 0;
    glGetShaderiv(vs, GL_COMPILE_STATUS, &vs_ok);
    if (!vs_ok) {
        char log[512] = { 0 };
        glGetShaderInfoLog(vs, 512, NULL, log);
        printf("  vs log: %s\n", log);
    }
    GLuint fs = glCreateShader(GL_FRAGMENT_SHADER);
    glShaderSource(fs, 1, &fsrc, NULL);
    glCompileShader(fs);
    GLint fs_ok = 0;
    glGetShaderiv(fs, GL_COMPILE_STATUS, &fs_ok);
    if (!fs_ok) {
        char log[512] = { 0 };
        glGetShaderInfoLog(fs, 512, NULL, log);
        printf("  fs log: %s\n", log);
    }
    CHECK(vs_ok && fs_ok, "顶点/片元着色器编译成功");

    GLuint prog = glCreateProgram();
    glAttachShader(prog, vs);
    glAttachShader(prog, fs);
    glLinkProgram(prog);
    GLint link_ok = 0;
    glGetProgramiv(prog, GL_LINK_STATUS, &link_ok);
    CHECK(link_ok, "着色器程序链接成功");

    glUseProgram(prog);

    /* 三角形：A(-1,-1) 红, B(3,-1) 绿, C(-1,3) 蓝；中心(0,0) 重心 0.5/0.25/0.25 */
    const GLfloat verts[] = {
        -1.0f, -1.0f,  1.0f, 0.0f, 0.0f,
         3.0f, -1.0f,  0.0f, 1.0f, 0.0f,
        -1.0f,  3.0f,  0.0f, 0.0f, 1.0f,
    };
    GLuint vbo = 0;
    glGenBuffers(1, &vbo);
    glBindBuffer(GL_ARRAY_BUFFER, vbo);
    glBufferData(GL_ARRAY_BUFFER, sizeof(verts), verts, GL_STATIC_DRAW);

    GLint locPos = glGetAttribLocation(prog, "aPos");
    GLint locCol = glGetAttribLocation(prog, "aColor");
    glEnableVertexAttribArray((GLuint)locPos);
    glVertexAttribPointer((GLuint)locPos, 2, GL_FLOAT, GL_FALSE, 5 * sizeof(GLfloat), (const void*)0);
    glEnableVertexAttribArray((GLuint)locCol);
    glVertexAttribPointer((GLuint)locCol, 3, GL_FLOAT, GL_FALSE, 5 * sizeof(GLfloat),
                          (const void*)(2 * sizeof(GLfloat)));
    glDrawArrays(GL_TRIANGLES, 0, 3);
    CHECK(glGetError_fn() == GL_NO_ERROR, "三角形绘制无 GL 错误");

    unsigned char px2[4] = { 0, 0, 0, 0 };
    read_center(px2);
    printf("  triangle px = (%d,%d,%d,%d)\n", px2[0], px2[1], px2[2], px2[3]);
    int changed = (abs((int)px2[0] - 51) > 20) || (abs((int)px2[1] - 102) > 20) ||
                  (abs((int)px2[2] - 153) > 20);
    CHECK(changed && px2[0] > px2[1] && px2[0] > px2[2],
          "着色器三角形绘制后中心像素颜色相对清屏发生改变（真走渲染管线）");

    /* e) 事件队列：KEY/CHAR/CURSOR/SCROLL/RESIZE/CLOSE 逐条取回核对 */
    CubeEvent ev;
    memset(&ev, 0, sizeof(ev));
    ev.type = CUBE_EV_KEY; ev.a = 65; ev.b = 1; ev.c = 0;
    cube_window_push_event(w, &ev);

    ev.type = CUBE_EV_CHAR; ev.a = 65;
    cube_window_push_event(w, &ev);

    ev.type = CUBE_EV_CURSOR_POS; ev.x = 12.5; ev.y = 34.5;
    cube_window_push_event(w, &ev);

    ev.type = CUBE_EV_SCROLL; ev.x = 0.0; ev.y = 1.0;
    cube_window_push_event(w, &ev);

    ev.type = CUBE_EV_RESIZE; ev.a = 640; ev.b = 480;
    cube_window_push_event(w, &ev);

    ev.type = CUBE_EV_CLOSE; ev.a = 1;
    cube_window_push_event(w, &ev);

    CubeEvent out;
    int ok;
    ok = cube_window_next_event(w, &out);
    CHECK(ok && out.type == CUBE_EV_KEY && out.a == 65 && out.b == 1, "取回 KEY 事件（type/a/b）");
    ok = cube_window_next_event(w, &out);
    CHECK(ok && out.type == CUBE_EV_CHAR && out.a == 65, "取回 CHAR 事件（type/a）");
    ok = cube_window_next_event(w, &out);
    CHECK(ok && out.type == CUBE_EV_CURSOR_POS && out.x == 12.5 && out.y == 34.5,
          "取回 CURSOR_POS 事件（x/y）");
    ok = cube_window_next_event(w, &out);
    CHECK(ok && out.type == CUBE_EV_SCROLL && out.y == 1.0, "取回 SCROLL 事件（y）");
    ok = cube_window_next_event(w, &out);
    CHECK(ok && out.type == CUBE_EV_RESIZE && out.a == 640 && out.b == 480,
          "取回 RESIZE 事件（a/b）");
    ok = cube_window_next_event(w, &out);
    CHECK(ok && out.type == CUBE_EV_CLOSE, "取回 CLOSE 事件（type）");
    ok = cube_window_next_event(w, &out);
    CHECK(!ok, "事件队列取空后 next_event 返回 0");

    /* 按键状态：按下/释放/未知键 */
    ev.type = CUBE_EV_KEY; ev.a = 65; ev.b = 1; ev.c = 0;
    cube_window_push_event(w, &ev);
    CHECK(cube_window_get_key(w, 65) == 1, "get_key 按下后返回 1");
    ev.b = 0;
    cube_window_push_event(w, &ev);
    CHECK(cube_window_get_key(w, 65) == 0, "get_key 释放后返回 0");
    CHECK(cube_window_get_key(w, 9999) == -1, "get_key 未知键返回 -1");

    ev.type = CUBE_EV_MOUSE_BUTTON; ev.a = 0; ev.b = 1;
    cube_window_push_event(w, &ev);
    CHECK(cube_window_get_mouse_button(w, 0) == 1, "get_mouse_button 按下后返回 1");
    CHECK(cube_window_get_mouse_button(w, 99) == -1, "get_mouse_button 未知按钮返回 -1");

    cube_window_get_cursor(w, &ev.x, &ev.y);
    CHECK(ev.x == 12.5 && ev.y == 34.5, "get_cursor 记录上次光标位置");
    cube_window_set_cursor(w, 20.0, 40.0);
    cube_window_get_cursor(w, &ev.x, &ev.y);
    CHECK(ev.x == 20.0 && ev.y == 40.0, "set_cursor 更新内部光标位置");

    /* 剪贴板进程内语义 */
    cube_window_clipboard_set("hello-cube");
    CHECK(strcmp(cube_window_clipboard_get(), "hello-cube") == 0, "剪贴板 set/get 往返一致");

    /* f) 单调时钟 */
    double t1 = cube_window_time();
    usleep(2000);
    double t2 = cube_window_time();
    CHECK(t2 > t1, "cube_window_time 两次采样单调递增");

    /* g) proc 解析：存在 / 不存在 */
    CHECK(P("glClear") != NULL, "get_proc(\"glClear\") 非 NULL");
    CHECK(P("no_such_gl_function_xyz") == NULL, "get_proc(不存在的函数) 返回 NULL");

    /* h) destroy 不崩溃 */
    cube_window_destroy(w);
    CHECK(1, "cube_window_destroy 后未崩溃");

    cube_window_terminate();

    if (g_failures == 0) {
        printf("ALL PASS\n");
        return 0;
    }
    printf("FAILURES: %d\n", g_failures);
    return 1;
}
