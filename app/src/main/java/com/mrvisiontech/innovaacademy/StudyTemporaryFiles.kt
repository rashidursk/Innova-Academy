package com.mrvisiontech.innovaacademy

import java.io.File

// Only app-owned temporary files; never touch exported documents or offline caches.
internal fun cleanupStudyTemporaryFiles(cache: File) {
    val now = System.currentTimeMillis()
    fun clean(dir: File, prefix: String, suffix: String?, age: Long) {
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.startsWith(prefix) &&
                    (suffix == null || file.name.endsWith(suffix)) &&
                    file.canonicalFile.parentFile == dir.canonicalFile &&
                    file.lastModified() > 0 && now - file.lastModified() > age) file.delete()
            }
        }
    }
    clean(File(cache, "study-share"), "study-", null, 3600000L)
    clean(File(cache, "study-camera"), "capture-", ".jpg", 86400000L)
    clean(cache, "local-study-", ".pdf", 86400000L)
    clean(cache, "study", ".pdf", 86400000L)
    clean(cache, "private-profile-", ".pdf", 0L)
    clean(cache, "profile-preview-", ".pdf", 0L)
    clean(File(cache, "study-camera"), "profile-", ".jpg", 86400000L)
    clean(cache, "receipt-preview-", ".pdf", 86400000L)
    clean(File(cache, "receipt-share"), "receipt-", ".pdf", 86400000L)
}
