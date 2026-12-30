/*
 * GLCapabilities.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.opengl.GLCapabilities）
 * 由 GL.createCapabilities() 根据实际 glGetString 结果填充。
 */
package org.lwjgl.opengl;

public final class GLCapabilities {

    public int glVersionMajor;
    public int glVersionMinor;

    public String GL_VERSION;
    public String GL_RENDERER;
    public String GL_VENDOR;
    public String GL_EXTENSIONS;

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

    public GLCapabilities() {
    }

    @Override
    public String toString() {
        return "GLCapabilities{major=" + glVersionMajor + ", minor=" + glVersionMinor
                + ", renderer=" + GL_RENDERER + ", vendor=" + GL_VENDOR
                + ", GLES=" + GLES + ", ES2=" + GL_ES_VERSION_2_0
                + ", ES3=" + GL_ES_VERSION_3_0 + "}";
    }
}
