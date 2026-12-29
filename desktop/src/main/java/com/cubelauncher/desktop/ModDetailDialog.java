package com.cubelauncher.desktop;

import com.cubelauncher.core.LauncherApi;
import com.cubelauncher.core.Markdown;
import com.cubelauncher.core.Modrinth;
import com.cubelauncher.core.ProgressListener;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 模组详情窗口：图标 / 画廊图片、简介（可一键汉化为中文，微软翻译）、
 * 版本列表（按游戏版本、加载器、类型筛选）并下载指定版本。
 */
public final class ModDetailDialog extends JDialog {

    private final LauncherApi api;
    private final Modrinth.Hit hit;
    private final Runnable onInstalled;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);

    private Modrinth.Project project;
    private final List<Modrinth.VersionInfo> allVersions = new ArrayList<Modrinth.VersionInfo>();
    private final List<Modrinth.VersionInfo> shown = new ArrayList<Modrinth.VersionInfo>();

    private final JLabel iconLabel = new JLabel();
    private final JLabel titleLabel = Theme.label("加载中…", 18, true, Theme.TEXT);
    private final JLabel metaLabel = Theme.label("", 12, false, Theme.MUTED);
    private final JLabel descLabel = Theme.label("", 12, false, Theme.TEXT);
    private final JEditorPane body = new JEditorPane();
    private final JLabel transStatus = Theme.label("", 11, false, Theme.MUTED);
    private final JButton translateBtn = Theme.secondary("汉化简介（微软翻译）");
    private final JButton originalBtn = Theme.secondary("显示原文");
    private final JPanel galleryPanel = new JPanel(new GridLayout(0, 3, 10, 10));
    private final VersionModel versionModel = new VersionModel();
    private final JTable versionTable = new JTable(versionModel);
    private final JTextArea changelog = new JTextArea();
    private final JComboBox<String> gameCombo = new JComboBox<String>();
    private final JComboBox<String> loaderCombo = new JComboBox<String>(
            new String[]{"全部加载器", "fabric", "forge", "neoforge", "quilt"});
    private final JComboBox<String> typeCombo = new JComboBox<String>(
            new String[]{"全部类型", "正式版", "测试版", "内测版"});
    private final JProgressBar bar = new JProgressBar(0, 100);
    private final JLabel status = Theme.label("正在读取项目详情…", 12, false, Theme.MUTED);
    private final JButton downloadBtn = Theme.primary("下载选中版本");
    private String htmlOriginal = "";
    private String htmlChinese = "";

    private ModDetailDialog(Window owner, LauncherApi api, Modrinth.Hit hit, Runnable onInstalled) {
        super(owner, "模组详情 · " + hit.title, ModalityType.MODELESS);
        this.api = api;
        this.hit = hit;
        this.onInstalled = onInstalled;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        buildUi();
        setMinimumSize(new Dimension(880, 620));
        java.awt.Dimension screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
        int w = Math.min(1000, screen.width - 40);
        int h = Math.min(720, screen.height - 60);
        setSize(w, h);
        setLocationRelativeTo(owner);
        java.awt.Point loc = getLocation();
        loc.x = Math.max(10, Math.min(loc.x, screen.width - w - 10));
        loc.y = Math.max(10, Math.min(loc.y, screen.height - h - 10));
        setLocation(loc);
        load();
    }

    public static void show(Window owner, LauncherApi api, Modrinth.Hit hit, Runnable onInstalled) {
        ModDetailDialog d = new ModDetailDialog(owner, api, hit, onInstalled);
        d.setVisible(true);
    }

    // ------------------------------------------------------------------
    // 界面
    // ------------------------------------------------------------------

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout(0, 8));
        root.setBackground(Theme.PANEL);
        root.setBorder(new javax.swing.border.EmptyBorder(14, 16, 10, 16));

        root.add(buildHeader(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setBackground(Theme.PANEL);
        tabs.setForeground(Theme.TEXT);
        tabs.addTab("  简介  ", buildBodyTab());
        tabs.addTab("  图片（" + "3）  ", buildGalleryTab());
        tabs.addTab("  版本  ", buildVersionTab());
        this.tabs = tabs;
        root.add(tabs, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(10, 0));
        bottom.setOpaque(false);
        bar.setPreferredSize(new Dimension(220, 8));
        bar.setBorderPainted(false);
        bar.setStringPainted(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(status);
        left.add(bar);
        bottom.add(left, BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        JButton close = Theme.secondary("关闭");
        close.addActionListener(e -> dispose());
        right.add(close);
        bottom.add(right, BorderLayout.EAST);
        root.add(bottom, BorderLayout.SOUTH);
        setContentPane(root);
    }

    private JTabbedPane tabs;

    private JComponent buildHeader() {
        JPanel header = new JPanel(new BorderLayout(14, 0));
        header.setOpaque(false);
        iconLabel.setPreferredSize(new Dimension(76, 76));
        iconLabel.setHorizontalAlignment(JLabel.CENTER);
        iconLabel.setVerticalAlignment(JLabel.CENTER);
        iconLabel.setOpaque(true);
        iconLabel.setBackground(Theme.CARD);
        iconLabel.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        header.add(iconLabel, BorderLayout.WEST);

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        text.add(titleLabel);
        text.add(Box.createVerticalStrut(4));
        text.add(metaLabel);
        text.add(Box.createVerticalStrut(4));
        descLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(descLabel);
        header.add(text, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        JButton web = Theme.secondary("打开网页");
        web.addActionListener(e -> openUrl(project == null ? "https://modrinth.com/mod/" + hit.idOrSlug() : project.webUrl()));
        JButton source = Theme.secondary("源码仓库");
        source.addActionListener(e -> {
            if (project != null && !project.sourceUrl.isEmpty()) openUrl(project.sourceUrl);
        });
        source.setEnabled(false);
        this.sourceBtn = source;
        JButton latest = Theme.primary("下载最新兼容版本");
        latest.addActionListener(e -> downloadLatest());
        actions.add(web);
        actions.add(source);
        actions.add(latest);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JButton sourceBtn;

    private JComponent buildBodyTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBackground(Theme.PANEL);
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tools.setOpaque(false);
        translateBtn.addActionListener(e -> translateBody());
        originalBtn.addActionListener(e -> showOriginal());
        tools.add(translateBtn);
        tools.add(originalBtn);
        tools.add(transStatus);
        panel.add(tools, BorderLayout.NORTH);

        body.setContentType("text/html");
        body.setEditable(false);
        body.setBackground(Theme.CARD);
        body.setBorder(new javax.swing.border.EmptyBorder(8, 10, 8, 10));
        body.setText("<html><body style='color:#9AA0A6;font-family:sans-serif;font-size:11px;'>正在读取简介…</body></html>");
        body.addHyperlinkListener(ev -> {
            if (ev.getEventType() == javax.swing.event.HyperlinkEvent.EventType.ACTIVATED && ev.getURL() != null) {
                openUrl(ev.getURL().toString());
            }
        });
        JScrollPane sp = new JScrollPane(body);
        sp.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        sp.getViewport().setBackground(Theme.CARD);
        panel.add(sp, BorderLayout.CENTER);
        return panel;
    }

    private JComponent buildGalleryTab() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Theme.PANEL);
        galleryPanel.setOpaque(false);
        galleryPanel.setBorder(new javax.swing.border.EmptyBorder(12, 4, 12, 4));
        JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        holder.add(galleryPanel, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(holder);
        sp.setBorder(null);
        sp.getViewport().setBackground(Theme.PANEL);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        panel.add(sp, BorderLayout.CENTER);
        return panel;
    }

    private JComponent buildVersionTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(Theme.PANEL);

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filters.setOpaque(false);
        gameCombo.setPreferredSize(new Dimension(150, 30));
        Theme.styleCombo(gameCombo);
        Theme.styleCombo(loaderCombo);
        Theme.styleCombo(typeCombo);
        loaderCombo.setPreferredSize(new Dimension(120, 30));
        typeCombo.setPreferredSize(new Dimension(110, 30));
        gameCombo.setEditable(true);
        ((JTextField) gameCombo.getEditor().getEditorComponent()).getDocument()
                .addDocumentListener(new javax.swing.event.DocumentListener() {
                    public void insertUpdate(javax.swing.event.DocumentEvent e) { applyVersionFilter(); }
                    public void removeUpdate(javax.swing.event.DocumentEvent e) { applyVersionFilter(); }
                    public void changedUpdate(javax.swing.event.DocumentEvent e) { applyVersionFilter(); }
                });
        gameCombo.addActionListener(e -> applyVersionFilter());
        loaderCombo.addActionListener(e -> applyVersionFilter());
        typeCombo.addActionListener(e -> applyVersionFilter());
        filters.add(Theme.label("游戏版本", 12, false, Theme.MUTED));
        filters.add(gameCombo);
        filters.add(loaderCombo);
        filters.add(typeCombo);
        panel.add(filters, BorderLayout.NORTH);

        versionTable.setRowHeight(26);
        versionTable.setShowVerticalLines(false);
        versionTable.getTableHeader().setReorderingAllowed(false);
        versionTable.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        versionTable.setDefaultRenderer(Object.class, new DarkCellRenderer());
        int[] w = {230, 70, 140, 150, 90, 80};
        for (int i = 0; i < w.length; i++) versionTable.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        versionTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) onVersionSelected();
        });
        JScrollPane tableScroll = new JScrollPane(versionTable);
        tableScroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        tableScroll.getViewport().setBackground(Theme.CARD);

        changelog.setEditable(false);
        changelog.setLineWrap(true);
        changelog.setWrapStyleWord(true);
        changelog.setBackground(Theme.CARD);
        changelog.setForeground(Theme.TEXT);
        changelog.setBorder(new javax.swing.border.EmptyBorder(8, 10, 8, 10));
        changelog.setText("选择上方某个版本可查看更新日志；点「下载选中版本」只下载这一版。");
        JScrollPane logScroll = new JScrollPane(changelog);
        logScroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        logScroll.getViewport().setBackground(Theme.CARD);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, logScroll);
        split.setResizeWeight(0.62);
        split.setBorder(null);
        split.setDividerSize(8);
        split.setBackground(Theme.PANEL);
        panel.add(split, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        downloadBtn.setEnabled(false);
        downloadBtn.addActionListener(e -> downloadSelected());
        actions.add(downloadBtn);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
    }

    // ------------------------------------------------------------------
    // 数据加载
    // ------------------------------------------------------------------

    private void load() {
        pool.execute(() -> {
            try {
                Modrinth.Project p = api.modProject(hit.idOrSlug());
                List<Modrinth.VersionInfo> versions = api.modVersions(hit.idOrSlug());
                SwingUtilities.invokeLater(() -> {
                    project = p;
                    titleLabel.setText(p.title);
                    metaLabel.setText("下载 " + fmt(p.downloads) + "　·　关注 " + fmt(p.followers)
                            + "　·　分类 " + (p.categories.isEmpty() ? "-" : Modrinth.join(p.categories, " / "))
                            + (p.licenseName.isEmpty() ? "" : "　·　许可 " + p.licenseName)
                            + (p.gameVersions.isEmpty() ? "" : "　·　支持 " + summarizeGames(p.gameVersions)));
                    descLabel.setText(Markdown.plain(p.description, 150));
                    sourceBtn.setEnabled(!p.sourceUrl.isEmpty());
                    htmlOriginal = Markdown.toHtml(p.body, true);
                    body.setText(htmlOriginal);
                    body.setCaretPosition(0);
                    status.setText("已读取详情：" + versions.size() + " 个版本");
                    onVersions(versions);
                    onGallery(p);
                    loadIcon(p.iconUrl);
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                SwingUtilities.invokeLater(() -> {
                    status.setText("读取详情失败：" + msg);
                    body.setText("<html><body style='color:#E5484D;font-family:sans-serif;font-size:11px;'>读取详情失败："
                            + escapeHtml(msg) + "</body></html>");
                });
            }
        });
    }

    private void onVersions(List<Modrinth.VersionInfo> versions) {
        allVersions.clear();
        allVersions.addAll(versions);
        Set<String> games = new LinkedHashSet<String>();
        for (Modrinth.VersionInfo v : allVersions) games.addAll(v.gameVersions);
        List<String> sorted = new ArrayList<String>(games);
        Collections.sort(sorted, new Comparator<String>() {
            public int compare(String a, String b) {
                return compareGameVersion(b, a);
            }
        });
        DefaultComboBoxModel<String> m = new DefaultComboBoxModel<String>();
        m.addElement("全部版本");
        for (String g : sorted) m.addElement(g);
        gameCombo.setModel(m);
        // 默认选中当前列表里选的游戏版本
        String gv = hit.latestVersion;
        applyVersionFilter();
        tabs.setTitleAt(2, "  版本（" + allVersions.size() + "）  ");
    }

    private void applyVersionFilter() {
        Object rawGame = gameCombo.isEditable()
                ? gameCombo.getEditor().getItem() : gameCombo.getSelectedItem();
        String game = rawGame == null ? "" : rawGame.toString().trim();
        String loader = (String) loaderCombo.getSelectedItem();
        String type = (String) typeCombo.getSelectedItem();
        shown.clear();
        for (Modrinth.VersionInfo v : allVersions) {
            if (!game.isEmpty() && !"全部版本".equals(game) && !matchGame(v.gameVersions, game)) continue;
            if (loader != null && !"全部加载器".equals(loader) && !v.loaders.contains(loader)) continue;
            if (type != null && !"全部类型".equals(type) && !type.equals(v.typeLabel())) continue;
            shown.add(v);
        }
        versionModel.fireTableDataChanged();
        downloadBtn.setEnabled(false);
        changelog.setText(shown.isEmpty()
                ? "没有符合筛选条件的版本，换个游戏版本或加载器试试。"
                : "共 " + shown.size() + " 个版本，选择一行查看更新日志。");
        if (!shown.isEmpty()) versionTable.setRowSelectionInterval(0, 0);
    }

    /** 支持输入前缀：1.20 命中 1.20/1.20.1/1.20.4，1.20.1 只命中 1.20.1。 */
    private static boolean matchGame(List<String> versions, String want) {
        for (String g : versions) {
            if (g.equals(want) || g.startsWith(want + ".")) return true;
        }
        return "全部版本".equals(want) ? true : false;
    }

    private void onVersionSelected() {
        int row = versionTable.getSelectedRow();
        if (row < 0 || row >= shown.size()) {
            downloadBtn.setEnabled(false);
            return;
        }
        Modrinth.VersionInfo v = shown.get(row);
        downloadBtn.setEnabled(true);
        downloadBtn.setText("下载 " + v.versionNumber);
        String log = v.changelog == null ? "" : Markdown.plain(v.changelog, 4000);
        changelog.setText((log.isEmpty() ? "该版本没有填写更新日志。" : "更新日志（" + v.versionNumber + "）：\n" + log)
                + "\n\n文件：" + (v.primaryFile() == null ? "-" : v.primaryFile().filename));
        changelog.setCaretPosition(0);
    }

    private void onGallery(Modrinth.Project p) {
        galleryPanel.removeAll();
        List<String> urls = new ArrayList<String>();
        if (p.iconUrl != null && !p.iconUrl.isEmpty()) urls.add(p.iconUrl);
        urls.addAll(p.gallery);
        if (urls.isEmpty()) {
            galleryPanel.add(Theme.label("该项目没有上传图片", 12, false, Theme.MUTED));
        }
        tabs.setTitleAt(1, "  图片（" + urls.size() + "）  ");
        for (String url : urls) {
            JLabel thumb = new JLabel("加载中…", JLabel.CENTER);
            thumb.setOpaque(true);
            thumb.setBackground(Theme.CARD);
            thumb.setForeground(Theme.MUTED);
            thumb.setPreferredSize(new Dimension(280, 160));
            thumb.setBorder(BorderFactory.createLineBorder(Theme.LINE));
            thumb.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            final String u = url;
            thumb.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    openPreview(u);
                }
            });
            galleryPanel.add(thumb);
            pool.execute(() -> {
                try {
                    BufferedImage src = loadImage(u, 700);
                    BufferedImage scale = fit(src, 280, 160);
                    SwingUtilities.invokeLater(() -> {
                        thumb.setIcon(new javax.swing.ImageIcon(scale));
                        thumb.setText("");
                    });
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() -> thumb.setText("加载失败"));
                }
            });
        }
        galleryPanel.revalidate();
        galleryPanel.repaint();
    }

    /** 先按原图解码；WebP 等 Java 不支持的格式改走 PNG 转换通道。 */
    private BufferedImage loadImage(String url, int maxSize) throws java.io.IOException {
        try {
            byte[] data = api.image(url);
            BufferedImage img = ImageIO.read(new java.io.ByteArrayInputStream(data));
            if (img != null) return img;
        } catch (java.io.IOException ignored) {
        }
        byte[] png = api.imagePng(url, maxSize);
        BufferedImage img = ImageIO.read(new java.io.ByteArrayInputStream(png));
        if (img == null) throw new java.io.IOException("无法解析图片：" + url);
        return img;
    }

    private void loadIcon(String url) {
        if (url == null || url.isEmpty()) {
            iconLabel.setText(hit.title.isEmpty() ? "?" : hit.title.substring(0, 1));
            iconLabel.setFont(Theme.font(28, true));
            iconLabel.setForeground(Theme.ACCENT);
            return;
        }
        pool.execute(() -> {
            try {
                BufferedImage src = loadImage(url, 192);
                BufferedImage scale = fit(src, 72, 72);
                SwingUtilities.invokeLater(() -> {
                    iconLabel.setIcon(new javax.swing.ImageIcon(scale));
                    iconLabel.setText("");
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    iconLabel.setText(hit.title.isEmpty() ? "?" : hit.title.substring(0, 1));
                });
            }
        });
    }

    // ------------------------------------------------------------------
    // 操作
    // ------------------------------------------------------------------

    private void translateBody() {
        if (project == null) return;
        if (!htmlChinese.isEmpty()) {
            showChinese();
            return;
        }
        translateBtn.setEnabled(false);
        transStatus.setText(api.hasTranslatorKey()
                ? "正在用微软翻译（Azure）汉化…" : "正在用微软翻译（Edge 免费通道）汉化…");
        final String md = "**" + project.description + "**\n\n" + project.body;
        pool.execute(() -> {
            try {
                String zh = api.translateToChinese(md);
                String html = Markdown.toHtml(zh, true);
                SwingUtilities.invokeLater(() -> {
                    htmlChinese = html;
                    translateBtn.setEnabled(true);
                    transStatus.setText("已汉化（微软翻译），可切回原文");
                    showChinese();
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                SwingUtilities.invokeLater(() -> {
                    translateBtn.setEnabled(true);
                    transStatus.setText("汉化失败");
                    int r = JOptionPane.showConfirmDialog(this,
                            "汉化失败：\n" + msg + "\n\n是否现在去「设置 → 微软翻译 Key / 区域」填写 Azure Translator 的 Key？\n"
                                    + "（Azure 门户创建 Translator 资源即可，F0 免费层每月 200 万字符）",
                            "微软翻译", JOptionPane.YES_NO_OPTION);
                    if (r == JOptionPane.YES_OPTION) {
                        JOptionPane.showMessageDialog(this,
                                "请关闭本窗口，在「设置」页填写 Key 与区域（例如 eastasia），保存后重新打开详情再点汉化。");
                    }
                });
            }
        });
    }

    private void showChinese() {
        if (htmlChinese.isEmpty()) return;
        body.setText(htmlChinese);
        body.setCaretPosition(0);
    }

    private void showOriginal() {
        if (htmlOriginal.isEmpty()) return;
        body.setText(htmlOriginal);
        body.setCaretPosition(0);
        transStatus.setText("当前显示英文原文");
    }

    private void downloadSelected() {
        int row = versionTable.getSelectedRow();
        if (row < 0 || row >= shown.size()) return;
        final Modrinth.VersionInfo v = shown.get(row);
        downloadVersion(v);
    }

    private void downloadLatest() {
        if (shown.isEmpty()) {
            JOptionPane.showMessageDialog(this, "没有可下载的版本");
            return;
        }
        downloadVersion(shown.get(0));
    }

    private void downloadVersion(final Modrinth.VersionInfo v) {
        if (v.primaryFile() == null) {
            JOptionPane.showMessageDialog(this, "该版本没有可下载文件");
            return;
        }
        downloadBtn.setEnabled(false);
        status.setText("正在下载 " + v.primaryFile().filename + " …");
        pool.execute(() -> {
            try {
                final File f = api.installModVersion(v, new ProgressListener() {
                    public void onLog(String line) {
                        SwingUtilities.invokeLater(() -> status.setText(line));
                    }

                    public void onTaskProgress(String label, long done, long total) {
                        final int pct = total <= 0 ? 0 : (int) (done * 100 / total);
                        SwingUtilities.invokeLater(() -> bar.setValue(pct));
                    }

                    public void onOverall(long doneBytes, long totalBytes, int doneFiles, int totalFiles) {
                    }

                    public void onFileFailed(String label, String reason) {
                        SwingUtilities.invokeLater(() -> status.setText("失败：" + label + " " + reason));
                    }
                });
                SwingUtilities.invokeLater(() -> {
                    bar.setValue(100);
                    downloadBtn.setEnabled(true);
                    status.setText("已下载 " + f.getName() + " → mods/");
                    if (onInstalled != null) onInstalled.run();
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                SwingUtilities.invokeLater(() -> {
                    downloadBtn.setEnabled(true);
                    status.setText("下载失败：" + msg);
                    JOptionPane.showMessageDialog(this, "下载失败：\n" + msg);
                });
            }
        });
    }

    private void openUrl(String url) {
        try {
            java.awt.Desktop.getDesktop().browse(java.net.URI.create(url));
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "无法打开浏览器：\n" + url);
        }
    }

    @Override
    public void dispose() {
        pool.shutdownNow();
        super.dispose();
    }

    // ------------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------------

    /** 点缩略图：按原始尺寸重新拉图，弹窗查看（点任意处或按 Esc 关闭）。 */
    private void openPreview(final String url) {
        status.setText("正在加载大图…");
        pool.execute(() -> {
            try {
                BufferedImage img = loadImage(url, 1600);
                SwingUtilities.invokeLater(() -> {
                    status.setText("已读取详情：" + allVersions.size() + " 个版本");
                    showPreview(img, project == null ? hit.title : project.title);
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                SwingUtilities.invokeLater(() -> {
                    status.setText("大图加载失败：" + msg);
                });
            }
        });
    }

    private void showPreview(BufferedImage img, String title) {
        final JDialog d = new JDialog(this, title, ModalityType.APPLICATION_MODAL);
        java.awt.Dimension screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
        int maxW = Math.min(1200, screen.width - 80);
        int maxH = Math.min(820, screen.height - 100);
        BufferedImage scale = fit(img, maxW, maxH);
        JLabel label = new JLabel(new javax.swing.ImageIcon(scale));
        label.setHorizontalAlignment(JLabel.CENTER);
        label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        label.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                d.dispose();
            }
        });
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Theme.BG);
        p.setBorder(new javax.swing.border.EmptyBorder(10, 10, 10, 10));
        p.add(label, BorderLayout.CENTER);
        d.setContentPane(p);
        d.setUndecorated(true);
        d.setSize(Math.min(maxW + 20, scale.getWidth() + 20), Math.min(maxH + 20, scale.getHeight() + 20));
        d.setLocationRelativeTo(this);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.setVisible(true);
    }

    private static BufferedImage fit(BufferedImage src, int maxW, int maxH) {
        double sx = (double) maxW / src.getWidth();
        double sy = (double) maxH / src.getHeight();
        double s = Math.min(1.0, Math.min(sx, sy));
        int w = Math.max(1, (int) Math.round(src.getWidth() * s));
        int h = Math.max(1, (int) Math.round(src.getHeight() * s));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(Theme.CARD);
        g.fillRect(0, 0, w, h);
        g.drawImage(src.getScaledInstance(w, h, Image.SCALE_SMOOTH), 0, 0, null);
        g.dispose();
        return out;
    }

    private static String fmt(long n) {
        if (n >= 100000000L) return (n / 10000000L / 10.0) + " 亿";
        if (n >= 10000L) return (n / 10000L) + " 万";
        return String.valueOf(n);
    }

    private static String summarizeGames(List<String> games) {
        List<String> sorted = new ArrayList<String>(games);
        Collections.sort(sorted, new Comparator<String>() {
            public int compare(String a, String b) {
                return compareGameVersion(b, a);
            }
        });
        String first = sorted.isEmpty() ? "" : sorted.get(0);
        String last = sorted.isEmpty() ? "" : sorted.get(sorted.size() - 1);
        return games.size() <= 1 ? first : (first + " ~ " + last + "（" + games.size() + " 个）");
    }

    /** 游戏版本降序比较：先比数字段，再比后缀。 */
    static int compareGameVersion(String a, String b) {
        String[] pa = a.split("[^0-9]+");
        String[] pb = b.split("[^0-9]+");
        int n = Math.min(pa.length, pb.length);
        for (int i = 0; i < n; i++) {
            int x = parseInt(pa[i]);
            int y = parseInt(pb[i]);
            if (x != y) return x < y ? -1 : 1;
        }
        return a.compareTo(b);
    }

    private static int parseInt(String s) {
        try {
            return s.isEmpty() ? 0 : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private final class VersionModel extends AbstractTableModel {
        private final String[] cols = {"版本号", "类型", "游戏版本", "加载器", "发布时间", "下载量"};

        public int getRowCount() {
            return shown.size();
        }

        public int getColumnCount() {
            return cols.length;
        }

        public String getColumnName(int c) {
            return cols[c];
        }

        public Object getValueAt(int r, int c) {
            if (r < 0 || r >= shown.size()) return "";
            Modrinth.VersionInfo v = shown.get(r);
            switch (c) {
                case 0: return v.versionNumber;
                case 1: return v.typeLabel();
                case 2: return Modrinth.join(shortList(v.gameVersions), ", ");
                case 3: return Modrinth.join(v.loaders, ", ");
                case 4: return v.dateText();
                case 5: return fmt(v.downloads);
                default: return "";
            }
        }

        private List<String> shortList(List<String> in) {
            if (in.size() <= 4) return in;
            List<String> out = new ArrayList<String>(in.subList(0, 4));
            out.add("+" + (in.size() - 4));
            return out;
        }
    }

    /** 深色表格渲染（与主界面一致）。 */
    private static final class DarkCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected) {
                c.setBackground(row % 2 == 0 ? Theme.CARD : Theme.PANEL);
                c.setForeground(Theme.TEXT);
            } else {
                c.setBackground(Theme.ACCENT_DARK);
                c.setForeground(Color.WHITE);
            }
            return c;
        }
    }

    // 供外部测试：把详情数据渲染成 HTML
    static String renderForTest(String body, boolean dark) {
        return Markdown.toHtml(body, dark);
    }
}
