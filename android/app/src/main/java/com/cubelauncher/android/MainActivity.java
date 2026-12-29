package com.cubelauncher.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.cubelauncher.core.Auth;
import com.cubelauncher.core.DownloadTask;
import com.cubelauncher.core.FabricInstaller;
import com.cubelauncher.core.Installer;
import com.cubelauncher.core.JavaRuntime;
import com.cubelauncher.core.Launch;
import com.cubelauncher.core.LaunchExport;
import com.cubelauncher.core.LauncherApi;
import com.cubelauncher.core.Manifest;
import com.cubelauncher.core.Mirror;
import com.cubelauncher.core.Modrinth;
import com.cubelauncher.core.ProgressListener;
import com.cubelauncher.core.Rules;
import com.cubelauncher.core.VersionMeta;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 手机版：版本清单 / 下载安装 / 模组下载 / 启动参数导出。 */
public class MainActivity extends Activity {

    private static final int BG = 0xFF1E1F22;
    private static final int PANEL = 0xFF2B2D31;
    private static final int CARD = 0xFF313338;
    private static final int ACCENT = 0xFFE8762A;
    private static final int TEXT = 0xFFE9EAEC;
    private static final int MUTED = 0xFF9AA0A6;

    private LauncherApi api;
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Handler ui = new Handler(Looper.getMainLooper());

    private TextView statusText;
    private ProgressBar progress;
    private TextView logText;
    private TextView versionCount;
    private TextView detailTitle;
    private TextView detailMeta;
    private TextView modDetail;
    private TextView installedMods;

    private EditText search;
    private Spinner typeSpinner;
    private ListView versionList;
    private VersionAdapter versionAdapter;
    private List<Manifest.Entry> shown = new ArrayList<Manifest.Entry>();
    private Manifest.Entry selected;

    private EditText modQuery;
    private EditText modGameVersion;
    private Spinner loaderSpinner;
    private ListView modList;
    private ModAdapter modAdapter;
    private List<Modrinth.Hit> modHits = new ArrayList<Modrinth.Hit>();
    private Modrinth.Hit selectedMod;

    private EditText gameDirField;
    private EditText userField;
    private EditText threadField;
    private EditText memField;

    private LinearLayout versionPanel;
    private LinearLayout modPanel;
    private LinearLayout settingsPanel;
    private Button tabVersion;
    private Button tabMod;
    private Button tabSettings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        File settingsFile = new File(getFilesDir(), "settings.json");
        api = new LauncherApi(settingsFile);
        if (api.settings.gameDir == null || api.settings.gameDir.isEmpty()) {
            File base = getExternalFilesDir(null);
            api.settings.gameDir = new File(base == null ? getFilesDir() : base, "minecraft").getAbsolutePath();
        }
        buildUi();
        loadSettingsToUi();
        switchTab(0);
        refreshManifest(false);
        refreshInstalledMods();
    }

    // ------------------------------------------------------------------
    // 界面
    // ------------------------------------------------------------------

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.addView(buildHeader());

        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setBackgroundColor(0xFF232529);
        tabVersion = tabButton("版本");
        tabMod = tabButton("模组");
        tabSettings = tabButton("设置");
        tabBar.addView(tabVersion, weight(1));
        tabBar.addView(tabMod, weight(1));
        tabBar.addView(tabSettings, weight(1));
        root.addView(tabBar);

        versionPanel = buildVersionPanel();
        modPanel = buildModPanel();
        settingsPanel = buildSettingsPanel();

        FrameLayout content = new FrameLayout(this);
        content.addView(versionPanel, fill());
        content.addView(modPanel, fill());
        content.addView(settingsPanel, fill());
        root.addView(content, weightV(1));

        root.addView(buildFooter());
        setContentView(root);

        tabVersion.setOnClickListener(v -> switchTab(0));
        tabMod.setOnClickListener(v -> switchTab(1));
        tabSettings.setOnClickListener(v -> switchTab(2));
    }

    private View buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(0xFF232529);
        header.setPadding(dp(16), dp(14), dp(16), dp(10));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = tv("CubeLauncher", 20, TEXT, true);
        TextView sub = tv("积木启动器 · 手机版", 11, MUTED, false);
        sub.setPadding(dp(8), dp(4), 0, 0);
        row1.addView(title);
        row1.addView(sub, weight(1));
        header.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        row2.setPadding(0, dp(8), 0, 0);
        row2.addView(tv("下载源", 12, MUTED, false));
        final Spinner mirrorSpinner = new Spinner(this);
        List<String> names = new ArrayList<String>();
        int idx = 0;
        for (int i = 0; i < Mirror.BUILTIN.size(); i++) {
            names.add(Mirror.BUILTIN.get(i).name);
            if (Mirror.BUILTIN.get(i).id.equals(api.settings.mirrorId)) idx = i;
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        mirrorSpinner.setAdapter(adapter);
        mirrorSpinner.setSelection(idx);
        mirrorSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                api.settings.mirrorId = Mirror.BUILTIN.get(position).id;
                api.saveSettings();
            }

            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, dp(40), 1);
        sp.setMargins(dp(8), 0, dp(8), 0);
        row2.addView(mirrorSpinner, sp);

        Button refresh = btn("刷新清单", true);
        refresh.setOnClickListener(v -> refreshManifest(true));
        row2.addView(refresh);
        header.addView(row2);
        return header;
    }

    private LinearLayout buildVersionPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(10), dp(12), dp(6));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        search = edit("搜索版本号，例如 1.20.1");
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
                applyFilter();
            }

            public void afterTextChanged(android.text.Editable s) {
            }
        });
        row.addView(search, weight(1));
        typeSpinner = new Spinner(this);
        ArrayAdapter<String> ta = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item,
                new String[]{"全部版本", "正式版", "快照", "远古"});
        ta.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        typeSpinner.setAdapter(ta);
        typeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                applyFilter();
            }

            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(104), dp(40));
        tp.setMargins(dp(8), 0, 0, 0);
        row.addView(typeSpinner, tp);
        panel.addView(row);

        versionCount = tv("正在加载版本清单…", 11, MUTED, false);
        versionCount.setPadding(0, dp(6), 0, dp(4));
        panel.addView(versionCount);

        versionList = new ListView(this);
        versionList.setDividerHeight(1);
        versionList.setBackgroundColor(PANEL);
        versionAdapter = new VersionAdapter();
        versionList.setAdapter(versionAdapter);
        versionList.setOnItemClickListener((parent, view, position, id) -> {
            if (position < shown.size()) {
                selected = shown.get(position);
                showVersionDetail(selected);
            }
        });
        panel.addView(versionList, weightV(1));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(CARD);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        detailTitle = tv("选择一个版本", 16, TEXT, true);
        detailMeta = tv("列表为 Mojang 全量清单：正式版 / 快照 / 远古版本", 11, MUTED, false);
        detailMeta.setPadding(0, dp(4), 0, dp(6));
        card.addView(detailTitle);
        card.addView(detailMeta);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button install = btn("下载并安装", true);
        install.setOnClickListener(v -> installSelected());
        Button export = btn("导出启动参数", false);
        export.setOnClickListener(v -> exportLaunch());
        Button fabric = btn("Fabric", false);
        fabric.setOnClickListener(v -> installFabric());
        actions.addView(install, weight(1));
        LinearLayout.LayoutParams m = new LinearLayout.LayoutParams(0, dp(42), 1);
        m.setMargins(dp(6), 0, dp(6), 0);
        actions.addView(export, m);
        actions.addView(fabric, weight(1));
        card.addView(actions);
        panel.addView(card);
        return panel;
    }

    private LinearLayout buildModPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(10), dp(12), dp(6));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER_VERTICAL);
        modQuery = edit("搜索模组，例如 sodium");
        row1.addView(modQuery, weight(1));
        Button searchBtn = btn("搜索", true);
        searchBtn.setOnClickListener(v -> searchMods());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(76), dp(40));
        bp.setMargins(dp(8), 0, 0, 0);
        row1.addView(searchBtn, bp);
        panel.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        row2.setPadding(0, dp(8), 0, dp(6));
        row2.addView(tv("游戏版本", 11, MUTED, false));
        modGameVersion = edit("1.20.1");
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(100), dp(40));
        gp.setMargins(dp(6), 0, dp(10), 0);
        row2.addView(modGameVersion, gp);
        loaderSpinner = new Spinner(this);
        ArrayAdapter<String> la = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item,
                new String[]{"fabric", "forge", "neoforge", "quilt", "any"});
        la.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        loaderSpinner.setAdapter(la);
        row2.addView(loaderSpinner, new LinearLayout.LayoutParams(dp(110), dp(40)));
        installedMods = tv("", 11, MUTED, false);
        installedMods.setPadding(dp(8), 0, 0, 0);
        row2.addView(installedMods, weight(1));
        panel.addView(row2);

        modList = new ListView(this);
        modList.setDividerHeight(1);
        modList.setBackgroundColor(PANEL);
        modAdapter = new ModAdapter();
        modList.setAdapter(modAdapter);
        modList.setOnItemClickListener((parent, view, position, id) -> {
            if (position < modHits.size()) {
                selectedMod = modHits.get(position);
                modDetail.setText(selectedMod.title + "\n" + selectedMod.description
                        + "\n长按可打开详情（图片 / 汉化 / 指定版本）");
            }
        });
        modList.setOnItemLongClickListener((parent, view, position, id) -> {
            if (position < modHits.size()) {
                openModDetail(modHits.get(position));
                return true;
            }
            return false;
        });
        panel.addView(modList, weightV(1));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(CARD);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        modDetail = tv("输入关键词搜索模组，结果按游戏版本与加载器筛选（Modrinth 公开 API）", 11, MUTED, false);
        card.addView(modDetail);
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0, dp(8), 0, 0);
        Button install = btn("安装到 mods", true);
        install.setOnClickListener(v -> installMod());
        Button detail = btn("详情", false);
        detail.setOnClickListener(v -> {
            if (selectedMod == null) {
                toast("请先选择一个模组");
            } else {
                openModDetail(selectedMod);
            }
        });
        actions.addView(detail, weight(1));
        Button page = btn("项目网页", false);
        page.setOnClickListener(v -> openUrl("https://modrinth.com/mod/"
                + (selectedMod == null ? "" : (selectedMod.slug.isEmpty() ? selectedMod.projectId : selectedMod.slug))));
        actions.addView(install, weight(1));
        LinearLayout.LayoutParams m = new LinearLayout.LayoutParams(0, dp(42), 1);
        m.setMargins(dp(6), 0, 0, 0);
        actions.addView(page, m);
        card.addView(actions);
        panel.addView(card);
        return panel;
    }

    private LinearLayout buildSettingsPanel() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(12), dp(14), dp(12));

        panel.addView(tv("游戏目录", 12, MUTED, false));
        gameDirField = edit("游戏目录");
        panel.addView(gameDirField);

        panel.addView(tv("离线游戏名", 12, MUTED, false));
        userField = edit("Steve");
        panel.addView(userField);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout col1 = new LinearLayout(this);
        col1.setOrientation(LinearLayout.VERTICAL);
        col1.addView(tv("并发线程", 12, MUTED, false));
        threadField = edit("8");
        threadField.setInputType(InputType.TYPE_CLASS_NUMBER);
        col1.addView(threadField);
        LinearLayout col2 = new LinearLayout(this);
        col2.setOrientation(LinearLayout.VERTICAL);
        col2.addView(tv("最大内存 MB", 12, MUTED, false));
        memField = edit("2048");
        memField.setInputType(InputType.TYPE_CLASS_NUMBER);
        col2.addView(memField);
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        c1.setMargins(0, dp(6), dp(6), 0);
        row.addView(col1, c1);
        row.addView(col2, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        panel.addView(row);

        Button save = btn("保存设置", true);
        save.setOnClickListener(v -> saveSettings());
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        sp.setMargins(0, dp(12), 0, dp(8));
        panel.addView(save, sp);

        Button copyDir = btn("复制游戏目录路径", false);
        copyDir.setOnClickListener(v -> copy(api.settings.gameDir));
        panel.addView(copyDir);

        TextView note = tv("手机版说明：Android 上运行 Minecraft 需要 Java 运行时与 LWJGL/GL4ES 等图形层，"
                + "这些由 PojavLauncher / FCL 等运行环境提供。本启动器负责把版本文件、库、资源与模组完整下载到标准 "
                + ".minecraft 目录，并导出可直接执行的启动参数（.sh / .json），交给运行环境执行。", 11, MUTED, false);
        note.setPadding(0, dp(12), 0, 0);
        panel.addView(note);

        scroll.addView(panel);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(scroll, weightV(1));
        return wrap;
    }

    private View buildFooter() {
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setBackgroundColor(0xFF232529);
        footer.setPadding(dp(14), dp(6), dp(14), dp(6));

        statusText = tv("就绪", 11, MUTED, false);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(statusText, weight(1));
        row.addView(progress, new LinearLayout.LayoutParams(dp(110), dp(6)));
        footer.addView(row);

        logText = tv("", 10, 0xFF8B9099, false);
        logText.setMaxLines(6);
        ScrollView logScroll = new ScrollView(this);
        logScroll.addView(logText);
        logScroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
        footer.addView(logScroll);
        return footer;
    }

    private void switchTab(int index) {
        versionPanel.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        modPanel.setVisibility(index == 1 ? View.VISIBLE : View.GONE);
        settingsPanel.setVisibility(index == 2 ? View.VISIBLE : View.GONE);
        tabVersion.setTextColor(index == 0 ? ACCENT : MUTED);
        tabMod.setTextColor(index == 1 ? ACCENT : MUTED);
        tabSettings.setTextColor(index == 2 ? ACCENT : MUTED);
    }

    // ------------------------------------------------------------------
    // 业务
    // ------------------------------------------------------------------

    private void refreshManifest(boolean force) {
        run("加载版本清单", l -> {
            Manifest m = api.manifest(force, l);
            ui.post(() -> {
                versionAdapter.setAll(m.versions);
                applyFilter();
                versionCount.setText("共 " + m.versions.size() + " 个版本 · 最新正式版 " + m.latestRelease
                        + (m.fromCache ? "（离线缓存）" : ""));
            });
            return "已加载 " + m.versions.size() + " 个版本";
        });
    }

    private void applyFilter() {
        if (api.manifest() == null) return;
        String type = "all";
        switch (typeSpinner.getSelectedItemPosition()) {
            case 1: type = "release"; break;
            case 2: type = "snapshot"; break;
            case 3: type = "old"; break;
            default: type = "all";
        }
        List<Manifest.Entry> filtered;
        if ("old".equals(type)) {
            filtered = new ArrayList<Manifest.Entry>();
            for (Manifest.Entry e : api.manifest().filter(search.getText().toString(), "all")) {
                if (e.type.startsWith("old")) filtered.add(e);
            }
        } else {
            filtered = api.manifest().filter(search.getText().toString(), type);
        }
        shown = filtered;
        versionAdapter.notifyDataSetChanged();
    }

    private void showVersionDetail(Manifest.Entry e) {
        detailTitle.setText(e.id);
        boolean installed = isInstalled(e.id);
        detailMeta.setText(e.typeLabel() + " · 发布 " + shortTime(e.releaseTime) + " · "
                + (installed ? "已安装" : "未安装") + "\n" + e.url);
    }

    private void installSelected() {
        if (selected == null) {
            toast("请先选择版本");
            return;
        }
        final String id = selected.id;
        new AlertDialog.Builder(this)
                .setTitle("安装 " + id)
                .setMessage("将下载客户端、库、原生库与全部资源到：\n" + api.settings.gameDir
                        + "\n\n源：" + api.mirror().name + "（失败自动回落官方）")
                .setPositiveButton("开始", (d, w) -> run("安装 " + id, l -> {
                    Installer.Result r = api.installer(l)
                            .withRules(Rules.forAndroid(features()))
                            .install(api.manifest(false, l), id);
                    ui.post(() -> {
                        if (selected != null) showVersionDetail(selected);
                        versionAdapter.notifyDataSetChanged();
                    });
                    return r.ok ? id + " 安装完成（" + r.files + " 个文件）"
                            : "安装有 " + r.failures.size() + " 项失败：" + r.failures.get(0);
                }))
                .setNegativeButton("取消", null)
                .show();
    }

    private void exportLaunch() {
        if (selected == null) {
            toast("请先选择版本");
            return;
        }
        final String id = selected.id;
        run("导出启动参数 " + id, l -> {
            VersionMeta meta = api.installer(l).resolve(api.manifest(false, l), id);
            int mem = parseInt(memField.getText().toString(), 2048);
            Launch.Plan plan = Launch.build(meta, api.paths(), Auth.offline(userField.getText().toString()),
                    new JavaRuntime.Jvm(new File("java"), 99, ""), mem, 0, 0, Rules.forAndroid(features()));
            File sh = LaunchExport.writeShell(plan, api.paths().root, id);
            File json = LaunchExport.writeJson(plan, api.paths().root, id);
            ui.post(() -> new AlertDialog.Builder(this)
                    .setTitle("启动参数已导出")
                    .setMessage("脚本：" + sh.getAbsolutePath() + "\n配置：" + json.getAbsolutePath()
                            + "\n\n把脚本交给 PojavLauncher / FCL 等运行环境执行，或将 command 数组注入其启动流程。")
                    .setPositiveButton("复制脚本路径", (d, w) -> copy(sh.getAbsolutePath()))
                    .setNegativeButton("关闭", null)
                    .show());
            return "已导出启动参数：" + id;
        });
    }

    private void installFabric() {
        if (selected == null) {
            toast("请先选择原版版本");
            return;
        }
        final String game = selected.id;
        run("获取 Fabric 加载器", l -> {
            List<FabricInstaller.Loader> loaders = api.fabricLoaders(game);
            ui.post(() -> {
                if (loaders.isEmpty()) {
                    toast("没有适配 " + game + " 的 Fabric 加载器");
                    return;
                }
                String[] items = new String[loaders.size()];
                for (int i = 0; i < loaders.size(); i++) items[i] = loaders.get(i).toString();
                new AlertDialog.Builder(this)
                        .setTitle("选择 Fabric 版本")
                        .setItems(items, (d, which) -> {
                            final String loader = loaders.get(which).version;
                            run("安装 Fabric " + loader, l2 -> {
                                String id = api.installFabric(game, loader, l2);
                                return "Fabric 已安装：" + id + "（可在版本列表搜索该 id）";
                            });
                        })
                        .show();
            });
            return "Fabric 版本 " + loaders.size() + " 个";
        });
    }

    private void searchMods() {
        final String q = modQuery.getText().toString();
        final String gv = modGameVersion.getText().toString();
        final String loader = String.valueOf(loaderSpinner.getSelectedItem());
        run("搜索模组", l -> {
            List<Modrinth.Hit> hits = api.searchMods(q, gv, loader);
            modHits = hits;
            ui.post(() -> {
                modAdapter.notifyDataSetChanged();
                modDetail.setText("命中 " + hits.size() + " 个模组（" + gv + " / " + loader + "）");
            });
            return "Modrinth 返回 " + hits.size() + " 个模组";
        });
    }

    private void openModDetail(Modrinth.Hit hit) {
        ModDetailSheet.show(this, api, hit, this::refreshInstalledMods);
    }

    private void installMod() {
        if (selectedMod == null) {
            toast("请先搜索并选择模组");
            return;
        }
        final Modrinth.Hit hit = selectedMod;
        final String gv = modGameVersion.getText().toString();
        final String loader = String.valueOf(loaderSpinner.getSelectedItem());
        run("安装模组 " + hit.title, l -> {
            File f = api.installMod(hit.slug.isEmpty() ? hit.projectId : hit.slug, gv, loader, l);
            ui.post(() -> {
                refreshInstalledMods();
                toast("已安装：" + f.getName());
            });
            return "模组已安装：" + f.getName();
        });
    }

    private void refreshInstalledMods() {
        int n = Modrinth.installedMods(api.paths().modsDir()).size();
        installedMods.setText("已装 " + n + " 个模组");
    }

    // ------------------------------------------------------------------
    // 设置 / 工具
    // ------------------------------------------------------------------

    private void loadSettingsToUi() {
        gameDirField.setText(api.settings.gameDir);
        userField.setText(api.settings.username);
        threadField.setText(String.valueOf(api.settings.threads));
        memField.setText(String.valueOf(api.settings.maxMemoryMb));
        String v = api.settings.selectedVersion;
        modGameVersion.setText(v == null || v.isEmpty() ? "1.20.1" : v);
    }

    private void saveSettings() {
        api.settings.gameDir = gameDirField.getText().toString().trim();
        api.settings.username = userField.getText().toString().trim().isEmpty() ? "Steve"
                : userField.getText().toString().trim();
        api.settings.threads = parseInt(threadField.getText().toString(), 8);
        api.settings.maxMemoryMb = parseInt(memField.getText().toString(), 2048);
        api.saveSettings();
        toast("设置已保存");
        log("设置已保存：" + api.settingsFile().getAbsolutePath());
    }

    private boolean isInstalled(String id) {
        File marker = new File(api.paths().versionDir(id), "cubelauncher-installed.json");
        if (marker.isFile()) return true;
        return api.paths().versionJson(id).isFile();
    }

    private Map<String, Boolean> features() {
        Map<String, Boolean> f = new HashMap<String, Boolean>();
        f.put("is_demo_user", false);
        f.put("has_custom_resolution", false);
        f.put("has_quick_plays_support", false);
        f.put("is_quick_play_singleplayer", false);
        f.put("is_quick_play_multiplayer", false);
        f.put("is_quick_play_realms", false);
        return f;
    }

    interface Body {
        String run(ProgressListener listener) throws Exception;
    }

    private void run(String name, Body body) {
        statusText.setText(name + " …");
        log("=== " + name + " ===");
        pool.execute(() -> {
            try {
                String msg = body.run(new UiListener());
                ui.post(() -> {
                    statusText.setText(msg);
                    log(msg);
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                ui.post(() -> {
                    statusText.setText(name + " 失败");
                    log("[失败] " + name + "：" + msg);
                    toast(name + " 失败：" + msg);
                });
            }
        });
    }

    private final class UiListener implements ProgressListener {
        public void onLog(String line) {
            ui.post(() -> log(line));
        }

        public void onTaskProgress(String label, long done, long total) {
            if (total <= 0) return;
            int pct = (int) (done * 100 / total);
            ui.post(() -> {
                progress.setProgress(pct);
                statusText.setText(label + " " + pct + "%");
            });
        }

        public void onOverall(long doneBytes, long totalBytes, int doneFiles, int totalFiles) {
            if (totalFiles <= 0) return;
            if (doneFiles % 20 != 0 && doneFiles != totalFiles) return;
            ui.post(() -> {
                progress.setProgress((int) (doneFiles * 100L / totalFiles));
                statusText.setText("文件 " + doneFiles + "/" + totalFiles + " · "
                        + DownloadTask.Human.bytes(doneBytes));
            });
        }

        public void onFileFailed(String label, String reason) {
            ui.post(() -> log("[失败] " + label + "：" + reason));
        }
    }

    private void log(String line) {
        String cur = logText.getText().toString();
        String next = cur.isEmpty() ? line : cur + "\n" + line;
        if (next.length() > 4000) next = next.substring(next.length() - 4000);
        logText.setText(next);
    }

    private void copy(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("CubeLauncher", text));
        toast("已复制");
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            toast("无法打开链接：" + url);
        }
    }

    private void toast(String s) {
        ui.post(() -> Toast.makeText(this, s, Toast.LENGTH_SHORT).show());
    }

    private int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static String shortTime(String t) {
        return t == null ? "-" : (t.length() >= 10 ? t.substring(0, 10) : t);
    }

    private TextView tv(String text, float size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private Button btn(String text, boolean primary) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTextColor(primary ? Color.WHITE : TEXT);
        b.setBackgroundColor(primary ? ACCENT : 0xFF3D4046);
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setMinHeight(dp(40));
        return b;
    }

    private Button tabButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(MUTED);
        b.setBackgroundColor(0x00000000);
        return b;
    }

    private EditText edit(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(0xFF7A7F87);
        e.setTextColor(TEXT);
        e.setTextSize(13);
        e.setSingleLine(true);
        e.setBackgroundColor(0xFF232529);
        e.setPadding(dp(10), dp(6), dp(10), dp(6));
        e.setMinHeight(dp(40));
        return e;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    /** 横向容器里“分宽度”：宽度 0 + weight。 */
    private LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, w);
    }

    /** 纵向容器里“分高度”：高度 0 + weight（宽度必须 MATCH_PARENT，否则控件宽度为 0 会整块看不见）。 */
    private LinearLayout.LayoutParams weightV(float w) {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, w);
    }

    private FrameLayout.LayoutParams fill() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
    }

    // ------------------------------------------------------------------
    // 列表适配器
    // ------------------------------------------------------------------

    private final class VersionAdapter extends BaseAdapter {
        private List<Manifest.Entry> data = new ArrayList<Manifest.Entry>();

        void setAll(List<Manifest.Entry> all) {
            data = new ArrayList<Manifest.Entry>(all);
            notifyDataSetChanged();
        }

        public int getCount() {
            return MainActivity.this.shown.size();
        }

        public Object getItem(int position) {
            return MainActivity.this.shown.get(position);
        }

        public long getItemId(int position) {
            return position;
        }

        public View getView(int position, View convert, ViewGroup parent) {
            LinearLayout v = new LinearLayout(MainActivity.this);
            v.setOrientation(LinearLayout.VERTICAL);
            v.setPadding(dp(12), dp(8), dp(12), dp(8));
            v.setBackgroundColor(position % 2 == 0 ? PANEL : 0xFF2E3035);
            Manifest.Entry e = MainActivity.this.shown.get(position);
            TextView t1 = tv(e.id + "   ·   " + e.typeLabel() + (isInstalled(e.id) ? "   ·   已安装" : ""),
                    14, TEXT, true);
            TextView t2 = tv(shortTime(e.releaseTime) + "   " + e.url, 10, MUTED, false);
            v.addView(t1);
            v.addView(t2);
            return v;
        }
    }

    private final class ModAdapter extends BaseAdapter {
        public int getCount() {
            return modHits.size();
        }

        public Object getItem(int position) {
            return modHits.get(position);
        }

        public long getItemId(int position) {
            return position;
        }

        public View getView(int position, View convert, ViewGroup parent) {
            LinearLayout v = new LinearLayout(MainActivity.this);
            v.setOrientation(LinearLayout.VERTICAL);
            v.setPadding(dp(12), dp(8), dp(12), dp(8));
            v.setBackgroundColor(position % 2 == 0 ? PANEL : 0xFF2E3035);
            Modrinth.Hit h = modHits.get(position);
            v.addView(tv(h.title + "   ·   下载 " + h.downloads, 14, TEXT, true));
            v.addView(tv(h.description, 10, MUTED, false));
            return v;
        }
    }
}
