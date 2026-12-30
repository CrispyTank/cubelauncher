/*
 * ALC.java — CubeLauncher 自研 LWJGL3 兼容层（org.lwjgl.openal.ALC）
 * 骨架。
 */
package org.lwjgl.openal;

public final class ALC {

    private ALC() {
    }

    public static final int ALC_FALSE = 0;
    public static final int ALC_TRUE = 1;
    public static final int ALC_NO_ERROR = 0;
    public static final int ALC_INVALID_DEVICE = 0xA001;
    public static final int ALC_INVALID_CONTEXT = 0xA002;
    public static final int ALC_INVALID_ENUM = 0xA003;
    public static final int ALC_INVALID_VALUE = 0xA004;
    public static final int ALC_OUT_OF_MEMORY = 0xA005;

    public static final int ALC_DEFAULT_DEVICE_SPECIFIER = 0x1004;
    public static final int ALC_DEVICE_SPECIFIER = 0x1005;
    public static final int ALC_EXTENSIONS = 0x1006;
    public static final int ALC_DEFAULT_ATTRIBUTES = 0x1007;
    public static final int ALC_ATTRIBUTES_SIZE = 0x1008;
    public static final int ALC_ATTRIBUTES_LIST = 0x1009;
    public static final int ALC_FREQUENCY = 0x100A;
    public static final int ALC_REFRESH = 0x100B;
    public static final int ALC_SYNC = 0x100C;
}
