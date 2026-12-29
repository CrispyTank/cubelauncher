package com.cubelauncher.desktop;

import com.cubelauncher.core.Auth;
import com.cubelauncher.core.DownloadTask;
import com.cubelauncher.core.FabricInstaller;
import com.cubelauncher.core.GamePaths;
import com.cubelauncher.core.Installer;
import com.cubelauncher.core.JavaRuntime;
import com.cubelauncher.core.Launch;
import com.cubelauncher.core.LauncherApi;
import com.cubelauncher.core.Manifest;
import com.cubelauncher.core.Mirror;
import com.cubelauncher.core.Modrinth;
import com.cubelauncher.core.ProgressListener;
import com.cubelauncher.core.VersionMeta;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 桌面启动器主窗口。 */
public final class MainFrame extends JFrame {

    private final LauncherApi api;
    private final ExecutorService pool = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "cube-worker");
        t.setDaemon(true);
        return t;
    });

    // 版本页
    private final VersionTableModel versionModel = new VersionTableModel();
    private JTable versionTable;
    private JTextField searchField;
    private final List<JButton> typeChips = new ArrayList<JButton>();
    private String typeValue = "all";
    /** 界面用清单：远端全量 + 本地派生版本（WE / Fabric / 手动放置），由 api.manifestForUi 生成。 */
    private Manifest uiManifest;
    private JComboBox<String> mirrorCombo;
    private JLabel versionCount;
    private JLabel detailTitle;
    private JLabel detailMeta;
    private JLabel detailLink;
    private JButton installBtn;
    private JButton launchBtn;
    private JButton fabricBtn;
    private JButton weBtn;
    private Manifest.Entry selected;

    // 模组页
    private final ModTableModel modModel = new ModTableModel();
    private JTable modTable;
    private JTextField modQuery;
    private JTextField modGameVersion;
    private JComboBox<String> modLoader;
    private JComboBox<String> modSource;
    private JLabel modDetail;
    private JLabel installedModsLabel;
    private List<Modrinth.Hit> modHits = new ArrayList<Modrinth.Hit>();

    // 设置页
    private JTextField gameDirField;
    private JComboBox<String> mirrorBox;
    private JTextField customMirrorField;
    private JCheckBox fallbackBox;
    private JSpinner threadSpinner;
    private JSpinner memorySpinner;
    private JTextField userField;
    private JTextField javaField;
    private JSpinner widthSpinner;
    private JSpinner heightSpinner;
    private JPasswordField cfKeyField;
    private JPasswordField trKeyField;
    private JTextField trRegionField;
    private JList<String> javaList;

    // 状态栏
    private JProgressBar progressBar;
    private JLabel statusLabel;
    private JTextArea logArea;
    private JButton logToggle;
    private boolean busy;

    public MainFrame(LauncherApi api) {
        super("CubeLauncher · 积木启动器");
        this.api = api;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1080, 700));
        setSize(1180, 760);
        setLocationRelativeTo(null);
        buildUi();
        loadSettingsToUi();
        refreshJavaList();
        refreshManifest(false);
        refreshInstalledMods();
    }

    // ------------------------------------------------------------------
    // 界面搭建
    // ------------------------------------------------------------------

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.add(buildHeader(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setBackground(Theme.PANEL);
        tabs.setForeground(Theme.TEXT);
        tabs.setFont(Theme.font(14, false));
        tabs.setBorder(BorderFactory.createEmptyBorder());
        tabs.addTab("  版本与下载  ", buildVersionTab());
        tabs.addTab("  模组下载  ", buildModTab());
        tabs.addTab("  设置  ", buildSettingsTab());
        root.add(tabs, BorderLayout.CENTER);
        root.add(buildStatusBar(), BorderLayout.SOUTH);
        setContentPane(root);
    }

    private JComponent buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.SIDEBAR);
        header.setBorder(new javax.swing.border.EmptyBorder(14, 20, 14, 20));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        JLabel mark = new JLabel("■");
        mark.setForeground(Theme.ACCENT);
        mark.setFont(Theme.font(22, true));
        JLabel title = Theme.label("CubeLauncher", 20, true, Theme.TEXT);
        JLabel sub = Theme.label("积木启动器 · 全量版本清单 / 多镜像下载 / 模组安装 / 一键启动", 12, false, Theme.MUTED);
        left.add(mark);
        left.add(title);
        left.add(sub);
        header.add(left, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        right.add(Theme.label("下载源", 12, false, Theme.MUTED));
        mirrorCombo = new JComboBox<String>();
        for (Mirror m : Mirror.BUILTIN) mirrorCombo.addItem(m.name);
        mirrorCombo.setPreferredSize(new Dimension(210, 32));
        Theme.styleCombo(mirrorCombo);
        mirrorCombo.addActionListener(e -> onMirrorChanged());
        right.add(mirrorCombo);
        JButton refresh = Theme.primary("刷新清单");
        refresh.addActionListener(e -> refreshManifest(true));
        right.add(refresh);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JComponent buildVersionTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(Theme.PANEL);
        panel.setBorder(new javax.swing.border.EmptyBorder(14, 16, 10, 16));

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toolbar.setOpaque(false);
        searchField = Theme.field("搜索版本号，例如 1.20.1");
        searchField.setPreferredSize(new Dimension(220, 32));
        searchField.setToolTipText("按版本号搜索，例如 1.20.1 / 26.4");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                applyFilter();
            }

            public void changedUpdate(DocumentEvent e) {
                applyFilter();
            }

            public void removeUpdate(DocumentEvent e) {
                applyFilter();
            }
        });
        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        chips.setOpaque(false);
        String[] chipLabels = {"全部", "正式版", "快照", "远古"};
        String[] chipValues = {"all", "release", "snapshot", "old"};
        for (int i = 0; i < chipLabels.length; i++) {
            final String value = chipValues[i];
            final JButton chip = Theme.secondary(chipLabels[i]);
            chip.setBorder(new javax.swing.border.EmptyBorder(5, 12, 5, 12));
            chip.addActionListener(e -> {
                typeValue = value;
                for (JButton b : typeChips) {
                    boolean on = value.equals(b.getClientProperty("value"));
                    b.setBackground(on ? Theme.ACCENT : Theme.CARD);
                    b.setForeground(on ? java.awt.Color.WHITE : Theme.TEXT);
                }
                applyFilter();
            });
            chip.putClientProperty("value", value);
            typeChips.add(chip);
            chips.add(chip);
        }
        typeChips.get(0).setBackground(Theme.ACCENT);
        typeChips.get(0).setForeground(java.awt.Color.WHITE);
        versionCount = Theme.label("尚未加载清单", 12, false, Theme.MUTED);
        JButton export = Theme.secondary("导出全量清单 CSV");
        export.addActionListener(e -> exportCsv());
        toolbar.add(searchField);
        toolbar.add(chips);
        toolbar.add(Box.createHorizontalStrut(6));
        toolbar.add(export);
        toolbar.add(versionCount);
        panel.add(toolbar, BorderLayout.NORTH);

        versionTable = new JTable(versionModel);
        versionTable.setRowHeight(26);
        versionTable.setShowVerticalLines(false);
        versionTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        versionTable.getTableHeader().setReorderingAllowed(false);
        versionTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) onSelectVersion();
        });
        versionTable.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) installSelected();
            }
        });
        int[] widths = {170, 90, 210, 90, 420};
        for (int i = 0; i < widths.length; i++) versionTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        DefaultTableCellRenderer muted = new DefaultTableCellRenderer();
        muted.setForeground(Theme.MUTED);

        JScrollPane scroll = new JScrollPane(versionTable);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, scroll, buildVersionDetail());
        split.setResizeWeight(0.66);
        split.setBorder(null);
        split.setDividerSize(8);
        split.setBackground(Theme.PANEL);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private JComponent buildVersionDetail() {
        JPanel card = new JPanel(new BorderLayout(0, 8));
        Theme.card(card);
        card.setPreferredSize(new Dimension(10, 122));
        card.setMinimumSize(new Dimension(10, 122));
        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        detailTitle = Theme.label("选择一个版本", 18, true, Theme.TEXT);
        detailMeta = Theme.label("左侧列表展示的是 Mojang 全量版本清单，包含正式版、快照与远古版本", 12,
                false, Theme.MUTED);
        detailLink = Theme.label("", 12, false, new Color(0x7AB8FF));
        detailLink.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        detailLink.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                openLink();
            }
        });
        info.add(detailTitle);
        info.add(Box.createVerticalStrut(6));
        info.add(detailMeta);
        info.add(Box.createVerticalStrut(4));
        info.add(detailLink);
        card.add(info, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        fabricBtn = Theme.secondary("安装 Fabric");
        fabricBtn.addActionListener(e -> installFabric());
        weBtn = Theme.secondary("安装 WE Loader");
        weBtn.setToolTipText("安装同组织自研模组加载器 WE Loader（Java Agent 形态，基于 1.20.1）");
        weBtn.addActionListener(e -> installWeLoader());
        launchBtn = Theme.secondary("启动游戏");
        launchBtn.addActionListener(e -> launchSelected());
        installBtn = Theme.primary("下载并安装");
        installBtn.addActionListener(e -> installSelected());
        actions.add(weBtn);
        actions.add(fabricBtn);
        actions.add(launchBtn);
        actions.add(installBtn);
        card.add(actions, BorderLayout.EAST);
        return card;
    }

    private JComponent buildModTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(Theme.PANEL);
        panel.setBorder(new javax.swing.border.EmptyBorder(14, 16, 10, 16));

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toolbar.setOpaque(false);
        modSource = new JComboBox<String>(new String[]{"Modrinth", "CurseForge"});
        modSource.setPreferredSize(new Dimension(120, 30));
        modQuery = Theme.field("搜索模组，例如 sodium / jei");
        modQuery.setPreferredSize(new Dimension(240, 32));
        modQuery.addActionListener(e -> searchMods());
        modGameVersion = Theme.field("1.20.1");
        modGameVersion.setPreferredSize(new Dimension(110, 32));
        modGameVersion.setToolTipText("游戏版本，例如 1.20.1");
        modLoader = new JComboBox<String>(new String[]{"fabric", "forge", "neoforge", "quilt", "any"});
        modLoader.setPreferredSize(new Dimension(110, 32));
        Theme.styleCombo(modLoader);
        Theme.styleCombo(modSource);
        JButton search = Theme.primary("搜索模组");
        search.addActionListener(e -> searchMods());
        installedModsLabel = Theme.label("", 12, false, Theme.MUTED);
        toolbar.add(modSource);
        toolbar.add(modQuery);
        toolbar.add(Theme.label("游戏版本", 12, false, Theme.MUTED));
        toolbar.add(modGameVersion);
        toolbar.add(modLoader);
        toolbar.add(search);
        toolbar.add(installedModsLabel);
        panel.add(toolbar, BorderLayout.NORTH);

        modTable = new JTable(modModel);
        modTable.setRowHeight(28);
        modTable.setShowVerticalLines(false);
        modTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        modTable.getTableHeader().setReorderingAllowed(false);
        modTable.setRowHeight(30);
        modTable.getColumnModel().getColumn(0).setMaxWidth(34);
        modTable.getColumnModel().getColumn(0).setPreferredWidth(34);
        modTable.getColumnModel().getColumn(1).setPreferredWidth(240);
        modTable.getColumnModel().getColumn(2).setPreferredWidth(150);
        modTable.getColumnModel().getColumn(3).setPreferredWidth(90);
        modTable.getColumnModel().getColumn(4).setPreferredWidth(420);
        modTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) onSelectMod();
        });
        modTable.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent ev) {
                if (ev.getClickCount() == 2) openModDetail();
            }
        });
        JScrollPane scroll = new JScrollPane(modTable);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));

        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        Theme.card(bottom);
        modDetail = Theme.label("输入关键词搜索模组；模组会自动按游戏版本与加载器筛选", 12, false, Theme.MUTED);
        bottom.add(modDetail, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton detail = Theme.secondary("查看详情");
        detail.addActionListener(e -> openModDetail());
        JButton open = Theme.secondary("打开项目网页");
        open.addActionListener(e -> openModPage());
        JButton install = Theme.primary("安装到 mods");
        install.addActionListener(e -> installMod());
        actions.add(detail);
        actions.add(open);
        actions.add(install);
        bottom.add(actions, BorderLayout.EAST);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, scroll, bottom);
        split.setResizeWeight(0.75);
        split.setBorder(null);
        split.setDividerSize(8);
        split.setBackground(Theme.PANEL);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private JComponent buildSettingsTab() {
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setBackground(Theme.PANEL);
        wrap.setBorder(new javax.swing.border.EmptyBorder(16, 16, 16, 16));

        JPanel form = new JPanel(new GridBagLayout());
        Theme.card(form);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6, 6, 6, 6);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;

        int row = 0;
        gameDirField = Theme.field("游戏目录");
        JButton browse = Theme.secondary("浏览…");
        browse.addActionListener(e -> browseGameDir());
        JButton openDir = Theme.secondary("打开目录");
        openDir.addActionListener(e -> openInFileManager(api.paths().root));
        addRow(form, c, row++, "游戏目录", gameDirField, browse, openDir);

        mirrorBox = new JComboBox<String>();
        for (Mirror m : Mirror.BUILTIN) mirrorBox.addItem(m.name);
        Theme.styleCombo(mirrorBox);
        customMirrorField = Theme.field("自定义镜像根地址（可选）");
        customMirrorField.setToolTipText("自定义镜像根地址，留空则使用上面的内置源");
        addRow(form, c, row++, "下载源", mirrorBox, customMirrorField, null);

        fallbackBox = new JCheckBox("镜像失败或校验不一致时自动回落官方源");
        fallbackBox.setOpaque(false);
        fallbackBox.setForeground(Theme.TEXT);
        addWide(form, c, row++, fallbackBox);
        fallbackBox.setSelected(true);

        threadSpinner = new JSpinner(new SpinnerNumberModel(8, 1, 32, 1));
        Theme.styleSpinner(threadSpinner);
        memorySpinner = new JSpinner(new SpinnerNumberModel(2048, 512, 16384, 256));
        Theme.styleSpinner(memorySpinner);
        addRow(form, c, row++, "并发下载线程 / 最大内存(MB)", threadSpinner, memorySpinner, null);

        userField = Theme.field("离线游戏名，例如 Steve");
        addRow(form, c, row++, "离线游戏名", userField, null, null);

        javaField = Theme.field("留空自动探测");
        JButton scan = Theme.secondary("重新扫描");
        scan.addActionListener(e -> refreshJavaList());
        JButton getJre = Theme.secondary("自动安装 JRE 17");
        getJre.addActionListener(e -> installJre());
        addRow(form, c, row++, "Java 路径（留空自动探测）", javaField, scan, getJre);

        javaList = new JList<String>();
        javaList.setBackground(Theme.SIDEBAR);
        javaList.setForeground(Theme.TEXT);
        JScrollPane javaScroll = new JScrollPane(javaList);
        javaScroll.setPreferredSize(new Dimension(400, 90));
        javaScroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        addWide(form, c, row++, javaScroll);

        widthSpinner = new JSpinner(new SpinnerNumberModel(854, 320, 3840, 10));
        heightSpinner = new JSpinner(new SpinnerNumberModel(480, 240, 2160, 10));
        Theme.styleSpinner(widthSpinner);
        Theme.styleSpinner(heightSpinner);
        addRow(form, c, row++, "窗口宽 / 高", widthSpinner, heightSpinner, null);

        cfKeyField = new JPasswordField();
        cfKeyField.setBackground(Theme.SIDEBAR);
        cfKeyField.setForeground(Theme.TEXT);
        cfKeyField.setCaretColor(Theme.ACCENT);
        cfKeyField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.LINE), new javax.swing.border.EmptyBorder(5, 8, 5, 8)));
        cfKeyField.setToolTipText("获得 CurseForge 官方 Key 后填入即可启用 CurseForge 搜索");
        addRow(form, c, row++, "CurseForge API Key（可选）", cfKeyField, null, null);

        trKeyField = new JPasswordField();
        trKeyField.setBackground(Theme.SIDEBAR);
        trKeyField.setForeground(Theme.TEXT);
        trKeyField.setCaretColor(Theme.ACCENT);
        trKeyField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.LINE), new javax.swing.border.EmptyBorder(5, 8, 5, 8)));
        trKeyField.setToolTipText("微软翻译 Azure Translator 的 Key；留空则使用 Edge 免费通道（中国大陆网络可能不可用）");
        trRegionField = Theme.field("区域，例如 eastasia（可选）");
        trRegionField.setPreferredSize(new Dimension(200, 32));
        addRow(form, c, row++, "微软翻译 Key / 区域（可选）", trKeyField, trRegionField, null);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        JButton save = Theme.primary("保存设置");
        save.addActionListener(e -> saveSettingsFromUi());
        actions.add(save);
        addWide(form, c, row, actions);

        JScrollPane sp = new JScrollPane(form);
        sp.setBorder(null);
        sp.getViewport().setBackground(Theme.PANEL);
        wrap.add(sp, BorderLayout.CENTER);
        return wrap;
    }

    private void addRow(JPanel form, GridBagConstraints c, int row, String label,
                        JComponent field1, JComponent field2, JComponent field3) {
        c.gridy = row;
        c.gridx = 0;
        c.weightx = 0;
        form.add(Theme.label(label, 12, false, Theme.MUTED), c);
        c.gridx = 1;
        c.weightx = 1;
        form.add(field1, c);
        if (field2 != null) {
            c.gridx = 2;
            c.weightx = 0;
            form.add(field2, c);
        }
        if (field3 != null) {
            c.gridx = 3;
            c.weightx = 0;
            form.add(field3, c);
        }
    }

    private void addWide(JPanel form, GridBagConstraints c, int row, JComponent comp) {
        c.gridy = row;
        c.gridx = 1;
        c.gridwidth = 3;
        c.weightx = 1;
        form.add(comp, c);
        c.gridwidth = 1;
    }

    private JComponent buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout(10, 4));
        bar.setBackground(Theme.SIDEBAR);
        bar.setBorder(new javax.swing.border.EmptyBorder(8, 16, 8, 16));

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        statusLabel = Theme.label("就绪", 12, false, Theme.MUTED);
        progressBar = new JProgressBar(0, 100);
        progressBar.setPreferredSize(new Dimension(260, 8));
        progressBar.setBorderPainted(false);
        progressBar.setStringPainted(false);
        top.add(statusLabel, BorderLayout.WEST);
        top.add(progressBar, BorderLayout.EAST);

        logArea = new JTextArea(5, 80);
        logArea.setEditable(false);
        logArea.setLineWrap(true);
        logArea.setBorder(new javax.swing.border.EmptyBorder(6, 8, 6, 8));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        logScroll.setVisible(false);

        logToggle = Theme.secondary("显示日志");
        logToggle.addActionListener(e -> {
            boolean show = !logScroll.isVisible();
            logScroll.setVisible(show);
            logToggle.setText(show ? "隐藏日志" : "显示日志");
            pack0();
        });

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(top, BorderLayout.CENTER);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.setOpaque(false);
        right.add(logToggle);
        head.add(right, BorderLayout.EAST);

        bar.add(head, BorderLayout.NORTH);
        bar.add(logScroll, BorderLayout.CENTER);
        return bar;
    }

    private void pack0() {
        revalidate();
        repaint();
    }

    // ------------------------------------------------------------------
    // 设置
    // ------------------------------------------------------------------

    private void loadSettingsToUi() {
        gameDirField.setText(api.settings.gameDir);
        int idx = Mirror.BUILTIN.indexOf(Mirror.byId(api.settings.mirrorId));
        mirrorCombo.setSelectedIndex(Math.max(0, idx));
        mirrorBox.setSelectedIndex(Math.max(0, idx));
        customMirrorField.setText(api.settings.customMirrorUrl);
        fallbackBox.setSelected(api.settings.allowOfficialFallback);
        threadSpinner.setValue(api.settings.threads);
        memorySpinner.setValue(api.settings.maxMemoryMb);
        userField.setText(api.settings.username);
        javaField.setText(api.settings.javaPath);
        widthSpinner.setValue(api.settings.windowWidth);
        heightSpinner.setValue(api.settings.windowHeight);
        cfKeyField.setText(api.settings.curseForgeApiKey);
        trKeyField.setText(api.settings.translatorKey);
        trRegionField.setText(api.settings.translatorRegion);
        modGameVersion.setText(api.settings.selectedVersion.isEmpty() ? "1.20.1" : api.settings.selectedVersion);
    }

    private void saveSettingsFromUi() {
        api.settings.gameDir = gameDirField.getText().trim();
        api.settings.mirrorId = Mirror.BUILTIN.get(Math.max(0, mirrorBox.getSelectedIndex())).id;
        api.settings.customMirrorUrl = customMirrorField.getText().trim();
        api.settings.allowOfficialFallback = fallbackBox.isSelected();
        api.settings.threads = ((Number) threadSpinner.getValue()).intValue();
        api.settings.maxMemoryMb = ((Number) memorySpinner.getValue()).intValue();
        api.settings.username = userField.getText().trim().isEmpty() ? "Steve" : userField.getText().trim();
        api.settings.javaPath = javaField.getText().trim();
        api.settings.windowWidth = ((Number) widthSpinner.getValue()).intValue();
        api.settings.windowHeight = ((Number) heightSpinner.getValue()).intValue();
        api.settings.curseForgeApiKey = new String(cfKeyField.getPassword()).trim();
        api.settings.translatorKey = new String(trKeyField.getPassword()).trim();
        api.settings.translatorRegion = trRegionField.getText().trim();
        api.saveSettings();
        mirrorCombo.setSelectedIndex(Math.max(0, mirrorBox.getSelectedIndex()));
        log("设置已保存：" + api.settingsFile().getAbsolutePath());
        refreshInstalledMods();
    }

    private void browseGameDir() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("选择游戏目录（.minecraft 结构）");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            gameDirField.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void refreshJavaList() {
        pool.execute(() -> {
            List<JavaRuntime.Jvm> list = api.javaList();
            SwingUtilities.invokeLater(() -> {
                DefaultComboBoxModel<String> m = new DefaultComboBoxModel<String>();
                for (JavaRuntime.Jvm j : list) m.addElement(j.label());
                if (m.getSize() == 0) m.addElement("未发现 Java，请指定路径或自动安装 JRE");
                javaList.setModel(m);
            });
        });
    }

    private void installJre() {
        String[] options = {"Java 8（老版本 1.8.9 及更早）", "Java 17（1.17–1.20.4）", "Java 21（1.20.5+）"};
        int[] majors = {8, 17, 21};
        String choice = (String) JOptionPane.showInputDialog(this, "选择要下载的 Java 运行时（Adoptium Temurin）",
                "自动安装 Java 运行时", JOptionPane.QUESTION_MESSAGE, null, options, options[1]);
        if (choice == null) return;
        int major = majors[java.util.Arrays.asList(options).indexOf(choice)];
        int ok = JOptionPane.showConfirmDialog(this,
                "将从 Adoptium（Temurin）下载 JRE " + major + " 到游戏目录的 runtime/ 下，约 40–90 MB。继续？",
                "自动安装 Java 运行时", JOptionPane.OK_CANCEL_OPTION);
        if (ok != JOptionPane.OK_OPTION) return;
        runTask("安装 JRE " + major, listener -> {
            JavaRuntime.Jvm jvm = JavaRuntime.installJre(api.paths(), major, listener);
            listener.onLog("JRE 已就绪：" + jvm.javaExecutable.getAbsolutePath());
            return "Java " + jvm.major + " 已安装：" + jvm.javaExecutable.getParentFile().getParent();
        });
    }

    // ------------------------------------------------------------------
    // 版本清单
    // ------------------------------------------------------------------

    private void onMirrorChanged() {
        int idx = mirrorCombo.getSelectedIndex();
        if (idx < 0) return;
        Mirror m = Mirror.BUILTIN.get(idx);
        api.settings.mirrorId = m.id;
        api.saveSettings();
        SwingUtilities.invokeLater(() -> mirrorBox.setSelectedIndex(idx));
    }

    private void refreshManifest(boolean force) {
        runTask("获取版本清单", listener -> {
            Manifest m = api.manifestForUi(force, listener);
            SwingUtilities.invokeLater(() -> {
                uiManifest = m;
                versionModel.setAll(m.versions);
                applyFilter();
                versionCount.setText("共 " + m.versions.size() + " 个版本 · 最新正式版 " + m.latestRelease
                        + " · 最新快照 " + m.latestSnapshot + (m.fromCache ? "（离线缓存）" : ""));
                log("清单来源：" + m.sourceUrl);
            });
            return "已加载 " + m.versions.size() + " 个版本";
        });
    }

    private void applyFilter() {
        Manifest src = uiManifest != null ? uiManifest : api.manifest();
        if (src == null) return;
        String type = typeValue;
        List<Manifest.Entry> filtered;
        if ("old".equals(type)) {
            filtered = new ArrayList<Manifest.Entry>();
            for (Manifest.Entry e : src.filter(searchField.getText(), "all")) {
                if (e.type.startsWith("old")) filtered.add(e);
            }
        } else if ("all".equals(type) || "release".equals(type)) {
            // 本地派生版本（WE / Fabric）归到「全部 / 正式版」里，便于直接选中启动
            filtered = src.filter(searchField.getText(), "all");
            if ("release".equals(type)) {
                filtered.removeIf(e -> !"release".equals(e.type) && !e.isLocal());
            }
        } else {
            filtered = src.filter(searchField.getText(), type);
        }
        versionModel.setRows(filtered);
    }

    private void onSelectVersion() {
        int row = versionTable.getSelectedRow();
        if (row < 0) return;
        Manifest.Entry e = versionModel.at(row);
        selected = e;
        detailTitle.setText(e.id);
        boolean installed = isInstalled(e.id);
        detailMeta.setText((e.typeLabel()) + "　·　发布于 " + shortTime(e.releaseTime)
                + "　·　" + (installed ? "已安装" : "未安装") + "　·　合规等级 " + e.complianceLevel);
        detailLink.setText("<html><u>" + e.url + "</u></html>");
        detailLink.setToolTipText(e.url);
        installBtn.setText(installed ? "重新校验安装" : "下载并安装");
        launchBtn.setEnabled(installed);
    }

    private void openLink() {
        if (selected == null) return;
        openUrl(selected.url);
    }

    private void installSelected() {
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "请先在列表中选择一个版本");
            return;
        }
        final String id = selected.id;
        runTask("安装 " + id, listener -> {
            Installer.Result r = api.install(id, listener);
            SwingUtilities.invokeLater(() -> {
                if (selected != null && selected.id.equals(id)) onSelectVersion();
            });
            if (!r.ok) {
                return "安装未完全成功：" + r.failures.size() + " 项失败（" + r.failures.get(0) + "）";
            }
            return id + " 安装完成，共 " + r.files + " 个文件";
        });
    }

    private void launchSelected() {
        if (selected == null) return;
        final String id = selected.id;
        runTask("启动 " + id, listener -> {
            Launch.Plan plan = api.plan(id, api.settings.windowWidth, api.settings.windowHeight, listener);
            listener.onLog("启动命令：" + plan.preview());
            Process p = Launch.startStreaming(plan, null);
            int exit = p.waitFor();
            return "游戏进程已退出，退出码 " + exit;
        });
    }

    private void installWeLoader() {
        int go = JOptionPane.showConfirmDialog(this,
                "WE Loader " + com.cubelauncher.core.WeLoader.VERSION + " 会下载官方分发包（约 3.2 MB），\n"
                        + "解压到游戏目录的 versions/ 与 libraries/，并补齐它继承的 1.20.1 依赖。\n\n继续安装？",
                "安装 WE Loader", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (go != JOptionPane.OK_OPTION) return;
        runTask("安装 WE Loader " + com.cubelauncher.core.WeLoader.VERSION, listener -> {
            String id = api.installWeLoader(listener);
            SwingUtilities.invokeLater(() -> {
                log("WE Loader 已安装：" + id + "（版本列表已置顶，可直接启动）");
                refreshManifest(true);
                JOptionPane.showMessageDialog(this,
                        "WE Loader 已安装：\n" + id + "\n\n游戏目录：" + api.paths().root.getAbsolutePath()
                                + "\n\n在版本列表选中它即可启动；模组放到 mods/ 目录。",
                        "完成", JOptionPane.INFORMATION_MESSAGE);
            });
            return "WE Loader " + com.cubelauncher.core.WeLoader.VERSION + " 安装完成";
        });
    }

    private void installFabric() {
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "请先选择原版版本，再安装 Fabric");
            return;
        }
        final String game = selected.id;
        pool.execute(() -> {
            try {
                List<FabricInstaller.Loader> loaders = api.fabricLoaders(game);
                SwingUtilities.invokeLater(() -> {
                    if (loaders.isEmpty()) {
                        JOptionPane.showMessageDialog(this, "Fabric 没有适配 " + game + " 的加载器");
                        return;
                    }
                    String[] options = new String[loaders.size()];
                    for (int i = 0; i < loaders.size(); i++) options[i] = loaders.get(i).toString();
                    String choice = (String) JOptionPane.showInputDialog(this, "选择 Fabric 加载器版本",
                            "安装 Fabric", JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
                    if (choice == null) return;
                    int idx = java.util.Arrays.asList(options).indexOf(choice);
                    FabricInstaller.Loader loader = loaders.get(idx);
                    runTask("安装 Fabric " + loader.version, listener -> {
                        String id = api.installFabric(game, loader.version, listener);
                        SwingUtilities.invokeLater(() -> {
                            log("Fabric 版本已安装：" + id + "，可在版本列表搜索该 id 启动");
                            JOptionPane.showMessageDialog(this,
                                    "Fabric 已安装：\n" + id + "\n\n游戏目录：" + api.paths().root.getAbsolutePath(),
                                    "完成", JOptionPane.INFORMATION_MESSAGE);
                        });
                        return "Fabric " + loader.version + " 安装完成";
                    });
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "获取 Fabric 版本失败：" + e.getMessage()));
            }
        });
    }

    private boolean isInstalled(String id) {
        GamePaths p = api.paths();
        File marker = new File(p.versionDir(id), "cubelauncher-installed.json");
        if (marker.isFile()) {
            try {
                return com.cubelauncher.core.Json.bool(
                        com.cubelauncher.core.Json.parseObject(readText(marker)), "installed", false);
            } catch (Exception ignored) {
            }
        }
        return p.versionJson(id).isFile() && new File(p.versionDir(id), id + ".jar").isFile();
    }

    private void exportCsv() {
        Manifest m = api.manifest();
        if (m == null) {
            JOptionPane.showMessageDialog(this, "清单尚未加载");
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("minecraft-versions.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File out = chooser.getSelectedFile();
        try {
            java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
            fos.write(("\ufeff" + m.toCsv()).getBytes("UTF-8"));
            fos.close();
            log("已导出全量清单：" + out.getAbsolutePath());
            JOptionPane.showMessageDialog(this, "已导出 " + m.versions.size() + " 个版本：" + out.getAbsolutePath());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "导出失败：" + e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // 模组
    // ------------------------------------------------------------------

    private void searchMods() {
        final String query = modQuery.getText().trim();
        String gvRaw = modGameVersion.getText().trim();
        final String gv = gvRaw.matches("\\d+(\\.\\d+)*") ? gvRaw : "";  // 只接受 1.20.1 这种版本号
        final String loader = String.valueOf(modLoader.getSelectedItem());
        final String source = String.valueOf(modSource.getSelectedItem());
        runTask("搜索模组", listener -> {
            if ("CurseForge".equals(source)) {
                if (api.settings.curseForgeApiKey.trim().isEmpty()) {
                    SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this,
                            "CurseForge 需要官方 API Key。\n可在设置里填入，或先用 Modrinth，或打开网页检索：\n"
                                    + com.cubelauncher.core.CurseForge.webSearchUrl(query)));
                    return "CurseForge 未配置 Key";
                }
                throw new java.io.IOException("CurseForge 搜索需在设置中填入 Key（当前版本已预留接口）");
            }
            List<Modrinth.Hit> hits = api.searchMods(query, gv, loader);
            modHits = hits;
            SwingUtilities.invokeLater(() -> {
                modModel.setAll(hits);
                modDetail.setText("命中 " + hits.size() + " 个模组（" + gv + " / " + loader + "）");
            });
            return "Modrinth 命中 " + hits.size() + " 个模组";
        });
    }

    private void onSelectMod() {
        int row = modTable.getSelectedRow();
        if (row < 0 || row >= modHits.size()) return;
        Modrinth.Hit h = modHits.get(row);
        modDetail.setText(h.title + "　·　下载 " + h.downloads + "　·　分类 " + Modrinth.join(h.categories, " / ")
                + "　·　" + h.description);
    }

    private void installMod() {
        int row = modTable.getSelectedRow();
        if (row < 0 || row >= modHits.size()) {
            JOptionPane.showMessageDialog(this, "请先搜索并选择一个模组");
            return;
        }
        Modrinth.Hit h = modHits.get(row);
        String gvRaw = modGameVersion.getText().trim();
        final String gv = gvRaw.matches("\\d+(\\.\\d+)*") ? gvRaw : "";  // 只接受 1.20.1 这种版本号
        final String loader = String.valueOf(modLoader.getSelectedItem());
        runTask("安装模组 " + h.title, listener -> {
            File f = api.installMod(h.slug.isEmpty() ? h.projectId : h.slug, gv, loader, listener);
            SwingUtilities.invokeLater(() -> refreshInstalledMods());
            return "已安装：" + f.getName() + " → " + f.getParent();
        });
    }

    /** 调试入口：按 slug 搜索并直接打开详情窗口（等清单加载完再搜索）。 */
    public void openModDetailForTest(String slug) {
        modQuery.setText(slug);
        modGameVersion.setText("1.20.1");
        javax.swing.Timer timer = new javax.swing.Timer(1200, null);
        timer.addActionListener(ev -> {
            if (!modHits.isEmpty()) {
                timer.stop();
                modTable.setRowSelectionInterval(0, 0);
                openModDetail();
                return;
            }
            if (busy) return;  // 清单还在加载，稍后重试
            timer.stop();
            searchMods();
            new javax.swing.Timer(6000, ev2 -> {
                ((javax.swing.Timer) ev2.getSource()).stop();
                if (!modHits.isEmpty()) {
                    modTable.setRowSelectionInterval(0, 0);
                    openModDetail();
                }
            }).start();
        });
        timer.start();
    }

    private void openModDetail() {
        int row = modTable.getSelectedRow();
        if (row < 0 || row >= modHits.size()) {
            JOptionPane.showMessageDialog(this, "请先搜索并选择一个模组");
            return;
        }
        Modrinth.Hit h = modHits.get(row);
        ModDetailDialog.show(this, api, h, this::refreshInstalledMods);
    }

    private void openModPage() {
        int row = modTable.getSelectedRow();
        if (row < 0 || row >= modHits.size()) return;
        Modrinth.Hit h = modHits.get(row);
        openUrl("https://modrinth.com/mod/" + (h.slug.isEmpty() ? h.projectId : h.slug));
    }

    private void refreshInstalledMods() {
        int n = Modrinth.installedMods(api.paths().modsDir()).size();
        installedModsLabel.setText("已安装模组 " + n + " 个");
    }

    // ------------------------------------------------------------------
    // 后台任务 & 日志
    // ------------------------------------------------------------------

    interface TaskBody {
        String run(ProgressListener listener) throws Exception;
    }

    private void runTask(String name, TaskBody body) {
        if (busy) {
            JOptionPane.showMessageDialog(this, "已有任务在执行，请等待完成");
            return;
        }
        busy = true;
        progressBar.setValue(0);
        statusLabel.setText(name + " …");
        pool.execute(() -> {
            UiListener listener = new UiListener();
            try {
                String msg = body.run(listener);
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText(msg);
                    busy = false;
                });
            } catch (Exception e) {
                final String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText(name + " 失败：" + msg);
                    log("[失败] " + name + "：" + msg);
                    busy = false;
                    JOptionPane.showMessageDialog(this, name + " 失败：\n" + msg);
                });
            }
        });
    }

    private void log(String line) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(line + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    private final class UiListener implements ProgressListener {
        private long lastOverall;

        public void onLog(String line) {
            log(line);
        }

        public void onTaskProgress(String label, long done, long total) {
            if (total <= 0) return;
            final int pct = (int) (done * 100 / total);
            SwingUtilities.invokeLater(() -> {
                progressBar.setValue(pct);
                statusLabel.setText(label + "  " + pct + "%");
            });
        }

        public void onOverall(long doneBytes, long totalBytes, int doneFiles, int totalFiles) {
            long now = System.currentTimeMillis();
            if (totalFiles <= 0) return;
            if (doneFiles != totalFiles && doneFiles % 20 != 0 && now - lastOverall < 400) return;
            lastOverall = now;
            SwingUtilities.invokeLater(() -> {
                progressBar.setValue((int) (doneFiles * 100L / totalFiles));
                statusLabel.setText("文件 " + doneFiles + "/" + totalFiles + "，已下载 "
                        + DownloadTask.Human.bytes(doneBytes));
            });
        }

        public void onFileFailed(String label, String reason) {
            log("[失败] " + label + "：" + reason);
        }
    }

    // ------------------------------------------------------------------
    // 杂项
    // ------------------------------------------------------------------

    private void openInFileManager(File dir) {
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(dir);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "无法打开目录：" + e.getMessage());
        }
    }

    private void openUrl(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new java.net.URI(url));
            } else {
                JOptionPane.showMessageDialog(this, url);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, url);
        }
    }

    private static String readText(File f) throws java.io.IOException {
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), "UTF-8");
    }

    private static String shortTime(String t) {
        if (t == null) return "-";
        return t.length() >= 10 ? t.substring(0, 10) : t;
    }

    // ------------------------------------------------------------------
    // 表格模型
    // ------------------------------------------------------------------

    private final class VersionTableModel extends AbstractTableModel {
        private final String[] cols = {"版本", "类型", "发布时间", "状态", "详情链接"};
        private List<Manifest.Entry> rows = new ArrayList<Manifest.Entry>();

        void setAll(List<Manifest.Entry> all) {
            rows = new ArrayList<Manifest.Entry>(all);
            fireTableDataChanged();
        }

        void setRows(List<Manifest.Entry> newRows) {
            rows = new ArrayList<Manifest.Entry>(newRows);
            fireTableDataChanged();
        }

        Manifest.Entry at(int i) {
            return rows.get(i);
        }

        public int getRowCount() {
            return rows.size();
        }

        public int getColumnCount() {
            return cols.length;
        }

        public String getColumnName(int c) {
            return cols[c];
        }

        public boolean isCellEditable(int r, int c) {
            return false;
        }

        public Object getValueAt(int r, int c) {
            Manifest.Entry e = rows.get(r);
            switch (c) {
                case 0: return e.id;
                case 1: return e.typeLabel();
                case 2: return shortTime(e.releaseTime);
                case 3: return isInstalled(e.id) ? "已安装" : "";
                case 4: return e.url;
                default: return "";
            }
        }
    }

    private final class ModTableModel extends AbstractTableModel {
        private final String[] cols = {"", "模组", "分类", "下载量", "简介"};
        private List<Modrinth.Hit> rows = new ArrayList<Modrinth.Hit>();

        void setAll(List<Modrinth.Hit> all) {
            rows = new ArrayList<Modrinth.Hit>(all);
            fireTableDataChanged();
            for (int i = 0; i < rows.size(); i++) ensureModIcon(rows.get(i), i);
        }

        public int getRowCount() {
            return rows.size();
        }

        public int getColumnCount() {
            return cols.length;
        }

        public String getColumnName(int c) {
            return cols[c];
        }

        public boolean isCellEditable(int r, int c) {
            return false;
        }

        public Class<?> getColumnClass(int c) {
            return c == 0 ? javax.swing.ImageIcon.class : Object.class;
        }

        public Object getValueAt(int r, int c) {
            Modrinth.Hit h = rows.get(r);
            switch (c) {
                case 0: return modIcons.get(h.projectId);
                case 1: return h.title;
                case 2: return Modrinth.join(h.categories, ", ");
                case 3: return h.downloads;
                case 4: return h.description;
                default: return "";
            }
        }

        void iconLoaded() {
            fireTableDataChanged();
        }
    }

    private final java.util.Map<String, javax.swing.ImageIcon> modIcons =
            new java.util.concurrent.ConcurrentHashMap<String, javax.swing.ImageIcon>();
    private final java.util.Set<String> modIconLoading =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<String, Boolean>());

    /** 异步加载模组小图标（WebP 走 PNG 转换），加载完刷新表格。 */
    private void ensureModIcon(final Modrinth.Hit h, final int row) {
        final String key = h.projectId;
        if (key == null || key.isEmpty() || modIcons.containsKey(key) || modIconLoading.contains(key)) return;
        if (h.iconUrl == null || h.iconUrl.isEmpty()) return;
        modIconLoading.add(key);
        pool.execute(() -> {
            try {
                java.awt.image.BufferedImage src = null;
                try {
                    byte[] data = api.image(h.iconUrl);
                    src = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(data));
                } catch (Exception ignored) {
                }
                if (src == null) {
                    byte[] png = api.imagePng(h.iconUrl, 64);
                    src = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
                }
                if (src != null) {
                    java.awt.image.BufferedImage scaled = new java.awt.image.BufferedImage(24, 24,
                            java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    java.awt.Graphics2D g = scaled.createGraphics();
                    g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                            java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                            java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                    g.drawImage(src, 0, 0, 24, 24, null);
                    g.dispose();
                    modIcons.put(key, new javax.swing.ImageIcon(scaled));
                    SwingUtilities.invokeLater(() -> modModel.iconLoaded());
                }
            } catch (Exception ignored) {
            } finally {
                modIconLoading.remove(key);
            }
        });
    }
}
