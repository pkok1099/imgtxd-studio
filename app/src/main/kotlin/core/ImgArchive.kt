package com.onlasdan.studio.core

import com.onlasdan.studio.Constants

import com.onlasdan.studio.util.AppIntegrity
import com.onlasdan.studio.util.PathGuard
import java.io.File
import java.io.IOException

enum class ImgVersion {
    VER1,
    VER2
}

/**
 * Facade over the Rust IMG engine (`rust-core/src/img.rs`) via [NativeCore].
 *
 * Since 2026-10-23 (user decision: "Kotlin hanya untuk UI"), all .img parsing
 * and writing — VER1 + VER2 open/list/extract/add/replace/delete/rename/
 * rebuild/create — runs in Rust. This class only holds the latest entry
 * snapshot for the UI and forwards every operation to the engine; after each
 * mutation the snapshot is re-listed from Rust, which stays the source of
 * truth. Entry identity is value-based (see [ImgEntry.equals]); operations
 * resolve the snapshot index of the passed entry before calling the engine.
 */
class ImgArchive private constructor(
    val imgFile: File,
    val dirFile: File?,
    val version: ImgVersion,
    private var entriesList: ArrayList<ImgEntry>,
    private var totalDataSize: Long
) {
    private var indexByEntry: Map<ImgEntry, Int>? = null
    companion object {
        const val SECTOR_SIZE = Constants.RenderWare.SECTOR_SIZE
        const val ENTRY_SIZE = Constants.RenderWare.ENTRY_SIZE
        const val NAME_SIZE = Constants.RenderWare.NAME_SIZE

        /**
         * Checks if the specified file starts with the "VER2" magic string.
         */
        fun isVer2(file: File): Boolean {
            if (!file.exists() || file.length() < 4) return false
            return NativeCore.imgIsVer2(file.absolutePath)
        }

        /**
         * Opens a RenderWare .img archive via the Rust engine. Auto-detects VER1 vs
         * VER2; for VER1 the corresponding .dir file is resolved by the engine
         * when not provided.
         */
        @Throws(IOException::class)
        fun open(imgFile: File, dirFile: File? = null): ImgArchive {
            AppIntegrity.verifyOrThrow()
            if (!imgFile.exists()) {
                throw IOException("IMG archive file not found: ${imgFile.absolutePath}")
            }
            val snap = loadSnapshot(imgFile, dirFile)
            return ImgArchive(imgFile, snap.dirFile, snap.version, ArrayList(snap.entries), snap.totalDataSize)
        }

        /**
         * Creates a fresh empty archive.
         */
        @Throws(IOException::class)
        fun createEmpty(imgFile: File, version: ImgVersion, dirFile: File? = null): ImgArchive {
            requireOk(
                NativeCore.imgCreate(
                    imgFile.absolutePath,
                    if (version == ImgVersion.VER1) 1 else 2,
                    dirFile?.absolutePath
                )
            )
            val snap = loadSnapshot(imgFile, dirFile)
            return ImgArchive(imgFile, snap.dirFile, snap.version, ArrayList(snap.entries), snap.totalDataSize)
        }

        private data class Snapshot(
            val version: ImgVersion,
            val dirFile: File?,
            val entries: List<ImgEntry>,
            val totalDataSize: Long
        )

        @Throws(IOException::class)
        private fun loadSnapshot(imgFile: File, dirFile: File?): Snapshot {
            val lines = NativeCore.imgList(imgFile.absolutePath, dirFile?.absolutePath)
                ?: throw IOException("Rust engine unavailable (libimgtxd_core failed to load)")
            return snapshotFromLines(lines, dirFile)
        }

        /** Parses the engine's listing wire format into a [Snapshot]. */
        @Throws(IOException::class)
        private fun snapshotFromLines(lines: Array<String>, dirFile: File?): Snapshot {
            if (lines.isEmpty()) throw IOException("Engine Rust mengembalikan daftar kosong")
            val header = lines[0].split('\t', limit = 5)
            if (header[0] == "ERROR") {
                throw IOException(header.getOrNull(1) ?: "Archive can't be opened")
            }
            if (header.size < 5 || header[0] != "OK") {
                throw IOException("Unknown engine response: ${lines[0]}")
            }
            val version = if (header[1] == "VER1") ImgVersion.VER1 else ImgVersion.VER2
            val total = header[3].toLongOrNull() ?: 0L
            val resolvedDir = header[4].takeIf { it.isNotEmpty() }?.let { File(it) } ?: dirFile
            val entries = ArrayList<ImgEntry>(maxOf(lines.size - 1, 0))
            for (i in 1 until lines.size) {
                val parts = lines[i].split('\t', limit = 3)
                if (parts.size < 3) continue
                val offset = parts[0].toIntOrNull() ?: continue
                val size = parts[1].toIntOrNull() ?: continue
                entries.add(ImgEntry(offset, size, parts[2]))
            }
            return Snapshot(version, if (version == ImgVersion.VER1) resolvedDir else null, entries, total)
        }

        @Throws(IOException::class)
        private fun requireOk(result: String?) {
            when {
                result == null ->
                    throw IOException("Rust engine unavailable (libimgtxd_core failed to load)")
                result.startsWith("ERROR ") -> {
                    val msg = result.removePrefix("ERROR ")
                    // Match the old Kotlin engine's exception type for duplicates.
                    if (msg.startsWith("Entry already exists")) throw IllegalArgumentException(msg)
                    throw IOException(msg)
                }
            }
        }
    }

    /**
     * Immutable snapshot of all current entries.
     */
    val entries: List<ImgEntry>
        @Synchronized get() = ArrayList(entriesList)

    val entryCount: Int
        @Synchronized get() = entriesList.size

    val archiveName: String
        get() = imgFile.name

    /**
     * Total data size across all entries (sector-padded, plus the VER2 header),
     * as reported by the engine at the last listing.
     */
    @Synchronized
    fun calculateTotalDataSize(): Long = totalDataSize

    /** Re-lists the archive from the engine, replacing the snapshot. */
    @Synchronized
    @Throws(IOException::class)
    fun refresh() {
        val snap = loadSnapshot(imgFile, dirFile)
        entriesList = ArrayList(snap.entries)
        indexByEntry = null
        totalDataSize = snap.totalDataSize
    }

    /**
     * Value → snapshot index, built once per listing. A linear `indexOf` per
     * operation made batch work (extract N, delete N) O(N²) equality checks
     * over up to 13k entries.
     */
    private fun indexLookup(): Map<ImgEntry, Int> {
        indexByEntry?.let { return it }
        val map = HashMap<ImgEntry, Int>(entriesList.size * 2)
        for ((i, e) in entriesList.withIndex()) map.putIfAbsent(e, i)
        indexByEntry = map
        return map
    }

    private fun indexOfEntry(entry: ImgEntry): Int {
        val idx = indexLookup()[entry]
        if (idx == null) throw IOException("Entry not found in archive: ${entry.cleanName}")
        return idx
    }

    /**
     * Extracts an entry to the given destination file.
     *
     * Defense-in-depth: the native engine creates the destination parent chain
     * and truncates the resolved leaf, so an unsafe entry name or a destination
     * that already contains a `..` component is rejected here before the path
     * reaches Rust.
     */
    @Synchronized
    @Throws(IOException::class)
    fun extract(entry: ImgEntry, destinationFile: File) {
        PathGuard.requireSafeComponent(entry.cleanName)
        val destPath = destinationFile.path
        if (destPath.split(File.separatorChar).any { it == ".." }) {
            throw SecurityException("Destination path contains a parent reference: $destPath")
        }
        if (destinationFile.isDirectory) {
            throw IOException("Destination is a directory: $destPath")
        }
        val idx = indexOfEntry(entry)
        requireOk(
            NativeCore.imgExtract(
                imgFile.absolutePath, dirFile?.absolutePath, idx, destinationFile.absolutePath
            )
        )
    }

    /**
     * Extracts several entries with one engine call: one archive open and a
     * parallel copy pass in Rust, instead of one JNI round-trip (each of which
     * re-parses the directory) per file. Destination checks match [extract].
     */
    @Synchronized
    @Throws(IOException::class)
    fun extractMany(entries: List<ImgEntry>, destinationFiles: List<File>) {
        require(entries.size == destinationFiles.size) {
            "entries and destinations differ in size (${entries.size} vs ${destinationFiles.size})"
        }
        if (entries.isEmpty()) return
        val lookup = indexLookup()
        val indices = IntArray(entries.size)
        val dests = Array(entries.size) { "" }
        for (i in entries.indices) {
            val entry = entries[i]
            val destinationFile = destinationFiles[i]
            PathGuard.requireSafeComponent(entry.cleanName)
            val destPath = destinationFile.path
            if (destPath.split(File.separatorChar).any { it == ".." }) {
                throw SecurityException("Destination path contains a parent reference: $destPath")
            }
            if (destinationFile.isDirectory) {
                throw IOException("Destination is a directory: $destPath")
            }
            indices[i] = lookup[entry]
                ?: throw IOException("Entry not found in archive: ${entry.cleanName}")
            dests[i] = destPath
        }
        requireOk(
            NativeCore.imgExtractMany(
                imgFile.absolutePath, dirFile?.absolutePath, indices, dests
            )
        )
    }

    /**
     * Adds a new file into the archive.
     */
    @Synchronized
    @Throws(IOException::class)
    fun add(fileToAdd: File, entryName: String? = null) {
        AppIntegrity.verifyOrThrow()
        requireOk(
            NativeCore.imgAdd(imgFile.absolutePath, dirFile?.absolutePath, fileToAdd.absolutePath, entryName)
        )
        refresh()
    }

    /**
     * Replaces an existing entry with the contents of replacementFile.
     * If the replacement fits into the existing allocated sectors, it is replaced in-place.
     * Otherwise, it is appended to the end of the archive.
     */
    @Synchronized
    @Throws(IOException::class)
    fun replace(entry: ImgEntry, replacementFile: File) {
        AppIntegrity.verifyOrThrow()
        val idx = indexOfEntry(entry)
        requireOk(
            NativeCore.imgReplace(imgFile.absolutePath, dirFile?.absolutePath, idx, replacementFile.absolutePath)
        )
        refresh()
    }

    /**
     * Deletes the specified entry.
     */
    @Synchronized
    @Throws(IOException::class)
    fun delete(entry: ImgEntry) {
        delete(listOf(entry))
    }

    /**
     * Batch deletes entries.
     */
    @Synchronized
    @Throws(IOException::class)
    fun delete(entriesToDelete: List<ImgEntry>) {
        AppIntegrity.verifyOrThrow()
        val lookup = indexLookup()
        val indices = entriesToDelete.mapNotNull { lookup[it] }.distinct()
        if (indices.isEmpty()) return
        requireOk(NativeCore.imgDelete(imgFile.absolutePath, dirFile?.absolutePath, indices.toIntArray()))
        refresh()
    }

    /**
     * Renames an existing entry.
     */
    @Synchronized
    @Throws(IOException::class)
    fun rename(entry: ImgEntry, newName: String) {
        val idx = indexOfEntry(entry)
        requireOk(NativeCore.imgRename(imgFile.absolutePath, dirFile?.absolutePath, idx, newName))
        refresh()
    }

    /**
     * Rebuilds the archive by repacking all active entries sequentially into a contiguous
     * layout without gaps, reclaiming all dead space from deleted or replaced entries.
     * The engine returns the post-rebuild listing with the same call, so the
     * snapshot is replaced from it directly — no second archive open.
     * The Rust engine reports no per-entry progress, so the listener fires at start and end.
     */
    @Synchronized
    @Throws(IOException::class)
    fun rebuild(progressListener: ((current: Int, total: Int) -> Unit)? = null) {
        AppIntegrity.verifyOrThrow()
        progressListener?.invoke(0, entryCount)
        val lines = NativeCore.imgRebuild(imgFile.absolutePath, dirFile?.absolutePath)
            ?: throw IOException("Rust engine unavailable (libimgtxd_core failed to load)")
        val snap = snapshotFromLines(lines, dirFile)
        entriesList = ArrayList(snap.entries)
        indexByEntry = null
        totalDataSize = snap.totalDataSize
        progressListener?.invoke(entryCount, entryCount)
    }
}
