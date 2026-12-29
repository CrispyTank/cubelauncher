package com.cubelauncher.core;

/** 下载/安装过程的进度回调。实现类需要自行把回调切回 UI 线程。 */
public interface ProgressListener {

    void onLog(String line);

    /** 单个文件的字节进度。total<=0 表示未知。 */
    void onTaskProgress(String label, long done, long total);

    /** 整体进度：已下载字节 / 总字节（总字节未知时为 0），已完成文件数 / 总文件数。 */
    void onOverall(long doneBytes, long totalBytes, int doneFiles, int totalFiles);

    void onFileFailed(String label, String reason);

    /** 便捷空实现。 */
    class Adapter implements ProgressListener {
        public void onLog(String line) {
        }

        public void onTaskProgress(String label, long done, long total) {
        }

        public void onOverall(long doneBytes, long totalBytes, int doneFiles, int totalFiles) {
        }

        public void onFileFailed(String label, String reason) {
        }
    }
}
