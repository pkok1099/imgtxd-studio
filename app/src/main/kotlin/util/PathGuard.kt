package com.onlasdan.studio.util

import java.io.File

/**
 * Validates untrusted names before they become filesystem path components.
 *
 * Archive entry names (.img directory records), texdb manifest names and TXD
 * texture names are attacker-controlled: an untrusted archive or a provider
 * supplying a content URI can carry '/', '\\', '..' or control bytes. Passing
 * such a name to `File(parent, child)` lets the OS resolve a destination
 * outside the folder the user selected (the native engines also create the
 * missing parent chain). These helpers reject unsafe components and enforce
 * canonical containment for composed paths.
 */
object PathGuard {

    /**
     * Longest accepted name component. IMG entry names are at most 24 bytes and
     * TXD texture names at most 32, so normal content is unaffected.
     */
    const val MAX_NAME_LENGTH = 100

    /**
     * Returns [name] unchanged when it is a single safe path component.
     *
     * Rejects blank/empty names, the special components `.` and `..`, any path
     * separator (`/` or `\\`), NUL, other ISO control characters, and names
     * longer than [maxLength]. An absolute name is covered by the '/' rule.
     *
     * @throws SecurityException when the name is not safe to use as a component.
     */
    fun requireSafeComponent(name: String, maxLength: Int = MAX_NAME_LENGTH): String {
        if (name.isEmpty() || name.isBlank()) {
            throw SecurityException("Unsafe path component (blank): \"${display(name)}\"")
        }
        if (name == "." || name == "..") {
            throw SecurityException("Unsafe path component (parent reference): \"${display(name)}\"")
        }
        if (name.length > maxLength) {
            throw SecurityException("Unsafe path component (too long, ${name.length} > $maxLength): \"${display(name)}\"")
        }
        for (c in name) {
            when {
                c == '/' || c == '\\' ->
                    throw SecurityException("Unsafe path component (separator): \"${display(name)}\"")
                c == '\u0000' ->
                    throw SecurityException("Unsafe path component (NUL): \"${display(name)}\"")
                c.isISOControl() ->
                    throw SecurityException("Unsafe path component (control character): \"${display(name)}\"")
            }
        }
        return name
    }

    /**
     * Resolves [name] as a direct child of [parentDir], rejecting traversal.
     *
     * The name is validated with [requireSafeComponent], then the canonical
     * child path is required to stay under the canonical parent path, so a
     * symlink, junction or `..` segment cannot escape. Does not create
     * anything on disk.
     *
     * @throws SecurityException when the name is unsafe or the resolved child
     *   leaves [parentDir].
     */
    fun resolveChild(parentDir: File, name: String, maxLength: Int = MAX_NAME_LENGTH): File {
        requireSafeComponent(name, maxLength)
        val child = File(parentDir, name)
        val canonicalParent = parentDir.canonicalFile
        val canonicalChild = child.canonicalFile
        val parentPath = canonicalParent.path
        val prefix = if (parentPath.endsWith(File.separator)) parentPath else parentPath + File.separator
        if (canonicalChild.path == parentPath || !canonicalChild.path.startsWith(prefix)) {
            throw SecurityException("Resolved path escapes parent directory: ${canonicalChild.path}")
        }
        return child
    }

    /** Keeps the offending name from injecting control characters into a message. */
    private fun display(name: String): String =
        name.take(48).map { if (it.isISOControl()) '?' else it }.joinToString("")
}
