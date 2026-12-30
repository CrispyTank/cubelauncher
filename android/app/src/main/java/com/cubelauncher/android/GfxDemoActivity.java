package com.cubelauncher.android;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;

/**
 * 图形演示页：把一块真正的 Surface 交给自研图形层（ANativeWindow → EGL/GLES → GL4ES →
 * 自写 LWJGL3 兼容层），由 GfxDemo 在进程内 JVM 里逐帧画三角形。
 *
 * <p>这个页面是第 2 块（图形层）的实机验收入口：画出来 = 通路打通；画不出来 = 屏幕上直接
 * 说卡在哪一步，绝不假装成功。</p>
 */
public class GfxDemoActivity extends Activity implements SurfaceHolder.Callback {

    public static final String EXTRA_GAME_DIR = "gameDir";
    public static final String EXTRA_HEAP_MB = "heapMb";

    private final Handler ui = new Handler(Looper.getMainLooper());

    private SurfaceView surfaceView;
    private TextView overlay;
    private TextView status;
    private Button replay;
    private Thread worker;
    private volatile boolean running;

    private File gameDir;
    private int heapMb = 2048;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String dir = getIntent().getStringExtra(EXTRA_GAME_DIR);
        gameDir = new File(dir != null ? dir : getFilesDir().getAbsolutePath());
        heapMb = getIntent().getIntExtra(EXTRA_HEAP_MB, 2048);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        surfaceView = new SurfaceView(this);
        surfaceView.getHolder().addCallback(this);
        root.addView(surfaceView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xAA1E1F22);

        status = new TextView(this);
        status.setText("图形层演示：等待 Surface …");
        status.setTextColor(0xFFE9EAEC);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        status.setPadding(dp(10), dp(6), dp(10), dp(6));
        panel.addView(status);

        overlay = new TextView(this);
        overlay.setTextColor(0xFFB6BCC4);
        overlay.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        overlay.setPadding(dp(10), 0, dp(10), dp(6));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(overlay);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(150)));
        panel.addView(scroll);

        replay = new Button(this);
        replay.setText("重播 / 重新渲染");
        replay.setOnClickListener(v -> startRender());
        panel.addView(replay);

        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        pp.setMargins(dp(8), dp(8), 0, 0);
        root.addView(panel, pp);

        setContentView(root);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    // ---- SurfaceHolder.Callback ----

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        startRender();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        running = false;
        androidJvmCloseRequest();
    }

    /** 通知图形层「用户要关了」——通过 GLFW 的 shouldClose 语义走事件队列。 */
    private void androidJvmCloseRequest() {
        // GfxDemo 的帧循环自己按 300 帧上限退出；这里只是尽快放弃后续启动，避免 Surface 失效后继续画
        running = false;
    }

    private void startRender() {
        if (running) return;
        final Surface surface = surfaceView.getHolder().getSurface();
        if (surface == null || !surface.isValid()) {
            status.setText("Surface 还没就绪（等 surfaceCreated 回调）");
            return;
        }
        running = true;
        status.setText("图形层演示：正在进程内 JVM 里初始化 EGL/GLES …");
        overlay.setText("");
        final int w = surfaceView.getWidth();
        final int h = surfaceView.getHeight();
        worker = new Thread(() -> {
            GfxRuntime.Result r = GfxRuntime.runOnSurface(GfxDemoActivity.this, gameDir, heapMb,
                    surface, Math.max(1, w), Math.max(1, h));
            final String text = r.output;
            ui.post(() -> {
                running = false;
                status.setText(r.ok ? "渲染完成：" + r.message : "渲染失败：" + r.message);
                overlay.setText(text.isEmpty() ? "（没有任何输出，检查 VM 日志）" : text);
            });
        }, "cube-gfx-demo");
        worker.start();
    }

    @Override
    protected void onDestroy() {
        running = false;
        super.onDestroy();
    }
}
