package com.cubelauncher.core;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** 一个待下载文件：官方地址、落盘位置、SHA-1 与大小（后两者可为空）。 */
public final class DownloadTask {

    public final String label;
    public final String officialUrl;
    public final File dest;
    public final String sha1;
    public final long size;

    public DownloadTask(String label, String officialUrl, File dest, String sha1, long size) {
        this.label = label;
        this.officialUrl = officialUrl;
        this.dest = dest;
        this.sha1 = sha1;
        this.size = size;
    }

    @Override
    public String toString() {
        return label + " -> " + dest.getName();
    }

    /** 并发下载器：镜像优先 + SHA-1 校验 + 失败回落官方。 */
    public static final class Runner {

        private final Mirror mirror;
        private final boolean allowOfficialFallback;
        private final int threads;
        private final ProgressListener listener;
        private final List<String> failures = Collections.synchronizedList(new ArrayList<String>());

        public Runner(Mirror mirror, boolean allowOfficialFallback, int threads, ProgressListener listener) {
            this.mirror = mirror == null ? Mirror.OFFICIAL : mirror;
            this.allowOfficialFallback = allowOfficialFallback;
            this.threads = Math.max(1, Math.min(32, threads));
            this.listener = listener == null ? new ProgressListener.Adapter() : listener;
        }

        /**
         * 下载全部任务，返回失败条目（label: reason）。全部成功返回空列表。
         */
        public List<String> run(List<DownloadTask> tasks) {
            failures.clear();
            final long totalBytes = sumBytes(tasks);
            final AtomicLong doneBytes = new AtomicLong(0);
            final AtomicInteger doneFiles = new AtomicInteger(0);
            final int totalFiles = tasks.size();
            listener.onLog("开始下载 " + totalFiles + " 个文件，线程数 " + threads
                    + (totalBytes > 0 ? "，总计 " + Human.bytes(totalBytes) : ""));
            listener.onOverall(0, totalBytes, 0, totalFiles);

            ExecutorService pool = Executors.newFixedThreadPool(threads);
            final CountDownLatch latch = new CountDownLatch(totalFiles);
            for (final DownloadTask t : tasks) {
                pool.execute(new Runnable() {
                    public void run() {
                        long before = 0;
                        if (t.dest.isFile()) before = t.dest.length();
                        try {
                            Http.Result r = downloadWithFallback(t);
                            if (r == Http.Result.DOWNLOADED) {
                                listener.onLog("下载完成：" + t.label);
                            }
                        } catch (Exception e) {
                            String msg = t.label + ": " + e.getMessage();
                            failures.add(msg);
                            listener.onFileFailed(t.label, e.getMessage());
                        } finally {
                            long after = t.dest.isFile() ? t.dest.length() : 0;
                            doneBytes.addAndGet(Math.max(0, after - before));
                            int df = doneFiles.incrementAndGet();
                            listener.onOverall(doneBytes.get(), totalBytes, df, totalFiles);
                            latch.countDown();
                        }
                    }
                });
            }
            pool.shutdown();
            try {
                latch.await();
                pool.awaitTermination(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                pool.shutdownNow();
            }
            listener.onOverall(totalBytes, totalBytes, totalFiles, totalFiles);
            listener.onLog(failures.isEmpty()
                    ? "全部 " + totalFiles + " 个文件下载完成"
                    : "下载结束，失败 " + failures.size() + " 个文件");
            return new ArrayList<String>(failures);
        }

        private Http.Result downloadWithFallback(DownloadTask t) throws Exception {
            List<String> urls = orderByHealth(mirror.candidates(t.officialUrl, allowOfficialFallback));
            Exception last = null;
            for (int i = 0; i < urls.size(); i++) {
                String url = urls.get(i);
                try {
                    Http.Result r = Http.download(url, t.dest, t.sha1, t.size, new ProgressListener() {
                        public void onLog(String line) {
                        }

                        public void onTaskProgress(String l, long done, long total) {
                            listener.onTaskProgress(t.label, done, total);
                        }

                        public void onOverall(long a, long b, int c, int d) {
                        }

                        public void onFileFailed(String l, String r) {
                        }
                    }, url);
                    markHealthy(hostOf(url));
                    return r;
                } catch (Exception e) {
                    last = e;
                    markFailed(hostOf(url));
                    listener.onLog("镜像失败（" + shortHost(url) + "）：" + t.label + " -> " + e.getMessage()
                            + (i + 1 < urls.size() ? "，改用下一个源" : ""));
                }
            }
            throw last == null ? new Exception("没有可用下载地址") : last;
        }

        /**
         * 某个源连续失败后先把它排到后面（冷却 3 分钟），避免上千个资源对象逐个撞墙。
         */
        private List<String> orderByHealth(List<String> urls) {
            long now = System.currentTimeMillis();
            List<String> healthy = new ArrayList<String>();
            List<String> unhealthy = new ArrayList<String>();
            for (String u : urls) {
                Long until = BLOCKED.get(hostOf(u));
                if (until != null && until > now) unhealthy.add(u);
                else healthy.add(u);
            }
            healthy.addAll(unhealthy);
            if (healthy.isEmpty()) return urls;
            return healthy;
        }

        private void markFailed(String host) {
            Integer c = FAILS.get(host);
            int n = (c == null ? 0 : c) + 1;
            FAILS.put(host, n);
            if (n >= 5) {
                BLOCKED.put(host, System.currentTimeMillis() + 180000L);
                FAILS.put(host, 0);
                listener.onLog("源 " + host + " 连续失败 " + n + " 次，冷却 3 分钟（自动改用其它源/官方）");
            }
        }

        private void markHealthy(String host) {
            FAILS.remove(host);
            BLOCKED.remove(host);
        }

        private static String hostOf(String url) {
            return shortHost(url);
        }

        private static final java.util.Map<String, Integer> FAILS =
                new java.util.concurrent.ConcurrentHashMap<String, Integer>();
        private static final java.util.Map<String, Long> BLOCKED =
                new java.util.concurrent.ConcurrentHashMap<String, Long>();

        private static String label(String url) {
            return url;
        }

        private static String shortHost(String url) {
            try {
                int i = url.indexOf("://");
                String s = i < 0 ? url : url.substring(i + 3);
                int slash = s.indexOf('/');
                return slash < 0 ? s : s.substring(0, slash);
            } catch (Exception e) {
                return url;
            }
        }

        private static long sumBytes(List<DownloadTask> tasks) {
            long total = 0;
            for (DownloadTask t : tasks) total += Math.max(0, t.size);
            return total;
        }
    }

    public static final class Human {
        public static String bytes(long n) {
            if (n < 1024) return n + " B";
            double b = n;
            String[] units = {"KB", "MB", "GB", "TB"};
            int i = -1;
            while (b >= 1024 && i < units.length - 1) {
                b /= 1024;
                i++;
            }
            return String.format(Locale.US, "%.1f %s", b, units[i]);
        }
    }
}
