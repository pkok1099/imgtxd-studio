package com.onlasdan.studio.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.atomic.AtomicLong

object StorageHelper {

    /**
     * Upper bound for a single provider copy. Mobile game archives are far below
     * this (the largest shipped data files are well under a few hundred MB), so
     * 2 GiB leaves room for rebuilds while stopping an unbounded provider stream
     * from filling the cache partition.
     */
    private const val MAX_COPY_BYTES = 2L * 1024L * 1024L * 1024L

    /** Staged files older than this are removed before a new copy starts. */
    private const val STAGING_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    /** Aggregate size cap for the `opened_archives` staging directory. */
    private const val STAGING_MAX_TOTAL_BYTES = 4L * 1024L * 1024L * 1024L

    private val stagingCounter = AtomicLong(0)
    private val sessionNonce = java.lang.Long.toHexString(System.nanoTime())

    /**
     * Checks if the app has full file access (MANAGE_EXTERNAL_STORAGE).
     * On Android 11+ (API 30+), including Android 16 (API 36), this is required
     * for direct modding of game folders in /sdcard/Android/data or custom directories.
     */
    fun hasManageStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    /**
     * Returns an intent to prompt the user to grant MANAGE_APP_ALL_FILES_ACCESS_PERMISSION.
     */
    fun getManageStorageIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            } catch (e: Exception) {
                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    /**
     * Copies a content URI (from SAF Storage Access Framework) into a local file
     * in the app's cache directory so that high-performance FileChannel and random-access operations can run.
     *
     * SECURITY: `uri.lastPathSegment` is attacker-controlled (any app offering
     * a content URI can return arbitrary text). It is reduced to a single
     * component and validated by [PathGuard.requireSafeComponent] before being
     * composed under `cacheDir/opened_archives`.
     *
     * Staging is unique per call (sanitized stem + session nonce + counter,
     * keeping a `.txd` suffix because the TXD loader keys off it) and created
     * exclusively, so a caller can never reopen or truncate a staging file that
     * a live session already has open. Stale staging files are pruned (older
     * than 24 h, then oldest-first under a 4 GiB aggregate cap) before the new
     * file is created; the file created by this call is never a prune target.
     * The copy is bounded by [MAX_COPY_BYTES] and a partial file is deleted when
     * the cap is exceeded or the stream fails.
     */
    fun copyUriToTempFile(context: Context, uri: Uri, fileName: String? = null): File {
        val resolvedRaw = fileName ?: (uri.lastPathSegment?.substringAfterLast('/') ?: "archive.img")
        // Reduce to one path component first, then reject anything that is still
        // not a safe component (e.g. "." / ".." / control bytes).
        val candidateName = File(resolvedRaw).name.ifBlank { "archive.img" }
        val safeName = PathGuard.requireSafeComponent(candidateName)

        val cacheDir = File(context.cacheDir, "opened_archives").apply { mkdirs() }
        pruneStaging(cacheDir)

        val suffix = if (safeName.length >= 4 && safeName.regionMatches(safeName.length - 4, ".txd", 0, 4, ignoreCase = true)) {
            safeName.substring(safeName.length - 4)
        } else {
            ""
        }
        val stem = safeName.dropLast(suffix.length)

        val tempFile = createUniqueStagingFile(cacheDir, stem, suffix)

        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not open input stream from URI: $uri")
            input.use { stream ->
                FileOutputStream(tempFile).use { output ->
                    copyBounded(stream, output)
                }
            }
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        }

        return tempFile
    }

    /**
     * Creates a fresh staging file without ever reopening an existing entry.
     * `createNewFile` is an exclusive create; on collision the counter advances.
     */
    private fun createUniqueStagingFile(cacheDir: File, stem: String, suffix: String): File {
        val canonicalCache = cacheDir.canonicalPath
        repeat(64) {
            val uniqueName = "$stem-$sessionNonce-${stagingCounter.incrementAndGet()}$suffix"
            val candidate = File(cacheDir, uniqueName)
            // Defense-in-depth: the composed name must stay under cacheDir.
            val canonicalCandidate = candidate.canonicalPath
            if (!canonicalCandidate.startsWith(canonicalCache + File.separator)) {
                throw SecurityException("Resolved path escapes cache directory: $canonicalCandidate")
            }
            if (candidate.createNewFile()) return candidate
        }
        throw IOException("Could not create a unique staging file in ${cacheDir.absolutePath}")
    }

    /** Copies [input] to [output], enforcing [MAX_COPY_BYTES]. */
    private fun copyBounded(input: InputStream, output: FileOutputStream) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_COPY_BYTES) {
                throw IOException("Provider stream exceeds the ${MAX_COPY_BYTES} byte staging limit")
            }
            output.write(buffer, 0, read)
        }
    }

    /**
     * Deletes stale staging files: first anything older than [STAGING_MAX_AGE_MS],
     * then oldest-first until the directory is under [STAGING_MAX_TOTAL_BYTES].
     */
    private fun pruneStaging(cacheDir: File) {
        val now = System.currentTimeMillis()
        val remaining = ArrayList<File>()
        cacheDir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            if (now - file.lastModified() > STAGING_MAX_AGE_MS) {
                file.delete()
            } else {
                remaining.add(file)
            }
        }
        var total = remaining.sumOf { it.length() }
        if (total <= STAGING_MAX_TOTAL_BYTES) return
        remaining.sortBy { it.lastModified() }
        for (file in remaining) {
            if (total <= STAGING_MAX_TOTAL_BYTES) break
            val length = file.length()
            if (file.delete()) total -= length
        }
    }

    /**
     * Resolves a URI to a local File if it is a file:// URI or accessible.
     */
    fun resolveFileFromUri(context: Context, uri: Uri): File? {
        if (uri.scheme == "file") {
            uri.path?.let { return File(it) }
        }
        return null
    }
}
