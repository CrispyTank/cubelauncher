package com.cubelauncher.android;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.Html;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.cubelauncher.core.LauncherApi;
import com.cubelauncher.core.Markdown;
import com.cubelauncher.core.Modrinth;
import com.cubelauncher.core.ProgressListener;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 手机端模组详情弹窗：图标、简介（可汉化为中文，微软翻译）、
 * 版本列表（按游戏版本筛选）与指定版本下载。
 */
final class ModDetailSheet {

    private static final int BG = 0xFF2B2D31, CARD = 0xFF313338, TEXT = 0xFFE9EAEC, MUTED = 0xFF9AA0A6;
    private static final int ACCENT = 0xFFE8762A;

    private final Activity act;
    private final LauncherApi api;
    private final Modrinth.Hit hit;
    private final Runnable onInstalled;
    private final Dialog dialog;

    private Modrinth.Project project;
    private final List<Modrinth.VersionInfo> all = new ArrayList<Modrinth.VersionInfo>();
    private final List<Modrinth.VersionInfo> shown = new ArrayList<Modrinth.VersionInfo>();

    private ImageView icon;
    private TextView title;
    private TextView meta;
    private TextView body;
    private TextView status;
    private Spinner gameSpinner;
    private LinearLayout versionBox;
    private ProgressBar progress;
    private String htmlOriginal = "";
    private String textChinese = "";
    private String textOriginal = "";

    static void show(Activity act, LauncherApi api, Modrinth.Hit hit, Runnable onInstalled) {
        new ModDetailSheet(act, api, hit, onInstalled).open();
    }

    private ModDetailSheet(Activity act, LauncherApi api, Modrinth.Hit hit, Runnable onInstalled) {
        this.act = act;
        this.api = api;
        this.hit = hit;
        this.onInstalled = onInstalled;
        this.dialog = new Dialog(act);
    }

    private void open() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(14), dp(12), dp(14), dp(10));

        // 头部：图标 + 标题
        LinearLayout head = new LinearLayout(act);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        icon = new ImageView(act);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(64), dp(64));
        ip.setMargins(0, 0, dp(12), 0);
        icon.setLayoutParams(ip);
        icon.setBackgroundColor(CARD);
        head.addView(icon);
        LinearLayout headText = new LinearLayout(act);
        headText.setOrientation(LinearLayout.VERTICAL);
        title = tv(hit.title, 16, TEXT, true);
        meta = tv("正在读取详情…", 11, MUTED, false);
        headText.addView(title);
        headText.addView(meta);
        head.addView(headText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(head);

        // 操作行：汉化 / 原文 / 网页
        HorizontalScrollView hscroll = new HorizontalScrollView(act);
        LinearLayout tools = new LinearLayout(act);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setPadding(0, dp(8), 0, dp(8));
        Button zh = small("汉化简介（微软翻译）", true);
        zh.setOnClickListener(v -> translate());
        Button orig = small("原文", false);
        orig.setOnClickListener(v -> showOriginal());
        Button web = small("项目网页", false);
        web.setOnClickListener(v -> openUrl(project == null ? "https://modrinth.com/mod/" + hit.idOrSlug() : project.webUrl()));
        tools.addView(zh);
        tools.addView(orig);
        tools.addView(web);
        hscroll.addView(tools);
        root.addView(hscroll);

        // 简介正文
        body = tv("", 12, TEXT, false);
        body.setLineSpacing(dp(3), 1f);
        android.widget.ScrollView bodyScroll = new android.widget.ScrollView(act);
        bodyScroll.setBackgroundColor(CARD);
        bodyScroll.addView(body);
        root.addView(bodyScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.min(dp(210), dp(210))));

        // 版本筛选
        LinearLayout filter = new LinearLayout(act);
        filter.setOrientation(LinearLayout.HORIZONTAL);
        filter.setGravity(Gravity.CENTER_VERTICAL);
        filter.setPadding(0, dp(10), 0, dp(6));
        filter.addView(tv("游戏版本", 11, MUTED, false));
        gameSpinner = new Spinner(act);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(150), dp(38));
        sp.setMargins(dp(8), 0, 0, 0);
        gameSpinner.setLayoutParams(sp);
        gameSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                applyFilter();
            }

            public void onNothingSelected(AdapterView<?> p) {
            }
        });
        filter.addView(gameSpinner);
        root.addView(filter);

        versionBox = new LinearLayout(act);
        versionBox.setOrientation(LinearLayout.VERTICAL);
        android.widget.ScrollView verScroll = new android.widget.ScrollView(act);
        verScroll.setBackgroundColor(CARD);
        verScroll.addView(versionBox);
        root.addView(verScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        progress = new ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        LinearLayout bottom = new LinearLayout(act);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(0, dp(6), 0, 0);
        status = tv("", 11, MUTED, false);
        bottom.addView(status, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        progress.setLayoutParams(new LinearLayout.LayoutParams(dp(90), dp(6)));
        bottom.addView(progress);
        Button close = small("关闭", false);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(72), dp(38));
        cp.setMargins(dp(8), 0, 0, 0);
        close.setLayoutParams(cp);
        close.setOnClickListener(v -> dialog.dismiss());
        bottom.addView(close);
        root.addView(bottom);

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(BG));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        dialog.show();
        load();
    }

    private void load() {
        status.setText("正在读取项目详情…");
        new Thread(() -> {
            try {
                final Modrinth.Project p = api.modProject(hit.idOrSlug());
                final List<Modrinth.VersionInfo> versions = api.modVersions(hit.idOrSlug());
                run(() -> {
                    project = p;
                    title.setText(p.title);
                    meta.setText("下载 " + fmt(p.downloads) + " · 分类 "
                            + (p.categories.isEmpty() ? "-" : Modrinth.join(p.categories, "/"))
                            + (p.licenseName.isEmpty() ? "" : " · 许可 " + p.licenseName));
                    textOriginal = Markdown.plain(p.description + "\n\n" + p.body, 0);
                    htmlOriginal = Markdown.toHtml(p.description + "\n\n" + p.body, true);
                    body.setText(Html.fromHtml(htmlOriginal));
                    status.setText("已读取 " + versions.size() + " 个版本");
                    fillVersions(versions);
                    loadIcon(p.iconUrl);
                });
            } catch (final Exception e) {
                run(() -> status.setText("读取失败：" + msg(e)));
            }
        }).start();
    }

    private void fillVersions(List<Modrinth.VersionInfo> versions) {
        all.clear();
        all.addAll(versions);
        Set<String> games = new LinkedHashSet<String>();
        for (Modrinth.VersionInfo v : all) games.addAll(v.gameVersions);
        List<String> sorted = new ArrayList<String>(games);
        Collections.sort(sorted, new Comparator<String>() {
            public int compare(String a, String b) {
                return compareGame(b, a);
            }
        });
        List<String> items = new ArrayList<String>();
        items.add("全部版本");
        items.addAll(sorted);
        ArrayAdapter<String> a = new ArrayAdapter<String>(act, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        gameSpinner.setAdapter(a);
        applyFilter();
    }

    private void applyFilter() {
        if (versionBox == null) return;
        Object sel = gameSpinner.getSelectedItem();
        String game = sel == null ? "全部版本" : String.valueOf(sel);
        shown.clear();
        for (Modrinth.VersionInfo v : all) {
            if (!"全部版本".equals(game) && !v.gameVersions.contains(game)) continue;
            shown.add(v);
        }
        versionBox.removeAllViews();
        int limit = Math.min(shown.size(), 60);
        for (int i = 0; i < limit; i++) {
            final Modrinth.VersionInfo v = shown.get(i);
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(8), dp(6), dp(8), dp(6));
            TextView t = tv(v.versionNumber + "\n" + Modrinth.join(v.gameVersions, ",") + " · "
                    + Modrinth.join(v.loaders, ",") + " · " + v.dateText() + " · " + v.typeLabel(), 11, TEXT, false);
            row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            Button dl = small("下载", true);
            dl.setOnClickListener(x -> download(v));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(66), dp(34));
            bp.setMargins(dp(6), 0, 0, 0);
            row.addView(dl, bp);
            versionBox.addView(row);
            View line = new View(act);
            line.setBackgroundColor(0xFF3F4147);
            versionBox.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        }
        if (shown.isEmpty()) {
            versionBox.addView(tv("没有符合该游戏版本的版本", 11, MUTED, false));
        }
    }

    private void translate() {
        if (project == null) return;
        if (!TextUtils.isEmpty(textChinese)) {
            body.setText(Html.fromHtml(Markdown.toHtml(textChinese, true)));
            status.setText("已汉化（微软翻译）");
            return;
        }
        status.setText(api.hasTranslatorKey() ? "微软翻译（Azure）汉化中…" : "微软翻译（Edge 免费通道）汉化中…");
        new Thread(() -> {
            try {
                final String zh = api.translateToChinese("**" + project.description + "**\n\n" + project.body);
                run(() -> {
                    textChinese = zh;
                    body.setText(Html.fromHtml(Markdown.toHtml(zh, true)));
                    status.setText("已汉化（微软翻译），可点原文切回");
                });
            } catch (final Exception e) {
                run(() -> {
                    status.setText("汉化失败");
                    Toast.makeText(act, "汉化失败：" + msg(e)
                            + "\n可在「设置」里填 Azure Translator 的 Key 后重试。", Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void showOriginal() {
        if (TextUtils.isEmpty(htmlOriginal)) return;
        body.setText(Html.fromHtml(htmlOriginal));
        status.setText("当前显示英文原文");
    }

    private void download(final Modrinth.VersionInfo v) {
        status.setText("正在下载 " + (v.primaryFile() == null ? "?" : v.primaryFile().filename) + " …");
        new Thread(() -> {
            try {
                File f = api.installModVersion(v, new ProgressListener() {
                    public void onLog(String line) {
                        run(() -> status.setText(line));
                    }

                    public void onTaskProgress(String label, long done, long total) {
                        final int pct = total <= 0 ? 0 : (int) (done * 100 / total);
                        run(() -> progress.setProgress(pct));
                    }

                    public void onOverall(long a, long b, int c, int d) {
                    }

                    public void onFileFailed(String label, String reason) {
                        run(() -> status.setText("失败：" + reason));
                    }
                });
                run(() -> {
                    status.setText("已下载 " + f.getName() + " → mods/");
                    progress.setProgress(100);
                    if (onInstalled != null) onInstalled.run();
                });
            } catch (final Exception e) {
                run(() -> {
                    status.setText("下载失败：" + msg(e));
                    Toast.makeText(act, "下载失败：" + msg(e), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void loadIcon(final String url) {
        if (url == null || url.isEmpty()) return;
        new Thread(() -> {
            try {
                byte[] data = api.image(url);
                final Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
                if (bmp != null) run(() -> icon.setImageBitmap(bmp));
            } catch (Exception ignored) {
            }
        }).start();
    }

    private void openUrl(String url) {
        try {
            act.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(act, "无法打开浏览器", Toast.LENGTH_SHORT).show();
        }
    }

    // ------------------------------------------------------------------

    private void run(Runnable r) {
        act.runOnUiThread(r);
    }

    private static String msg(Exception e) {
        return e.getMessage() == null ? e.toString() : e.getMessage();
    }

    private TextView tv(String text, int size, int color, boolean bold) {
        TextView t = new TextView(act);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button small(String text, boolean primary) {
        Button b = new Button(act);
        b.setText(text);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        b.setAllCaps(false);
        b.setTextColor(primary ? Color.WHITE : TEXT);
        b.setBackgroundColor(primary ? ACCENT : 0xFF3F4147);
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        return b;
    }

    private int dp(int v) {
        return (int) (v * act.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static String fmt(long n) {
        if (n >= 10000L) return (n / 10000L) + " 万";
        return String.valueOf(n);
    }

    static int compareGame(String a, String b) {
        String[] pa = a.split("[^0-9]+");
        String[] pb = b.split("[^0-9]+");
        int n = Math.min(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int x = pa[i].isEmpty() ? 0 : Integer.parseInt(pa[i]);
            int y = pb[i].isEmpty() ? 0 : Integer.parseInt(pb[i]);
            if (x != y) return x < y ? -1 : 1;
        }
        return a.compareTo(b);
    }
}
