package com.massbim.core.common.util

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Pembungkus aman operasi File standar agar setiap nilai balik Boolean
 * dibaca dan dikembalikan secara eksplisit (patuh Unused Return Value Checker Kotlin 2.5.0).
 */
public object FileSafeguards {
    private const val COPY_BUFFER_SIZE: Int = 64 * 1024

    public fun ensureDirectoryExists(directory: File): Boolean {
        if (directory.exists()) {
            return directory.isDirectory
        }
        val created: Boolean = directory.mkdirs()
        return created || directory.isDirectory
    }

    public fun safeCreateNewFile(target: File): Boolean {
        if (target.exists()) {
            return target.isFile
        }
        val parent = target.parentFile
        if (parent != null && !ensureDirectoryExists(parent)) {
            return false
        }
        val created: Boolean = runCatching { target.createNewFile() }.getOrDefault(false)
        return created || target.isFile
    }

    public fun safeDelete(target: File): Boolean {
        if (!target.exists()) {
            return false
        }
        return target.delete()
    }

    public fun safeRename(
        source: File,
        destination: File,
    ): Boolean {
        if (!source.exists()) {
            return false
        }
        val parent = destination.parentFile
        if (parent != null && !ensureDirectoryExists(parent)) {
            return false
        }
        return source.renameTo(destination)
    }

    public fun safeDeleteRecursively(target: File): Boolean {
        if (!target.exists()) {
            return false
        }
        if (target.isDirectory) {
            val children = target.listFiles() ?: emptyArray()
            for (child in children) {
                if (!safeDeleteRecursively(child)) {
                    return false
                }
            }
        }
        return target.delete()
    }

    public fun safeMoveFileOrDirectory(
        source: File,
        destination: File,
    ): Boolean {
        if (!source.exists()) return false
        val parent = destination.parentFile
        if (parent != null && !ensureDirectoryExists(parent)) {
            return false
        }
        if (!destination.exists() && safeRename(source, destination)) {
            return true
        }
        if (destination.exists()) {
            return false
        }
        return if (source.isDirectory) {
            moveDirectoryCrossPartition(source, destination)
        } else {
            moveFileCrossPartition(source, destination)
        }
    }

    public fun safeCopyAndVerify(
        source: File,
        destination: File,
    ): Boolean {
        if (!source.isFile) return false
        val parent = destination.parentFile
        if (parent != null && !ensureDirectoryExists(parent)) {
            return false
        }
        val expectedLength = source.length()
        val copyOk =
            runCatching {
                val buffer = ByteArray(COPY_BUFFER_SIZE)
                FileInputStream(source).use { input ->
                    FileOutputStream(destination, false).use { output ->
                        var bytesRead = input.read(buffer)
                        while (bytesRead >= 0) {
                            if (bytesRead > 0) {
                                output.write(buffer, 0, bytesRead)
                            }
                            bytesRead = input.read(buffer)
                        }
                        output.fd.sync()
                    }
                }
                destination.isFile && destination.length() == expectedLength
            }.getOrDefault(false)

        if (!copyOk) {
            safeDelete(destination).discard()
        }
        return copyOk
    }

    public fun sanitizeFileName(
        rawName: String,
        fallback: String = "file",
    ): String {
        val baseName =
            rawName
                .replace('\\', '/')
                .substringAfterLast('/')
                .replace(Regex("""[\u0000-\u001F<>:"|?*]"""), "_")
                .trim()
                .trim('.')
        return baseName.ifEmpty { fallback }
    }

    public fun resolveInside(
        baseDir: File,
        relativeName: String,
    ): File? {
        if (relativeName.isBlank()) return null
        return runCatching {
            val canonicalBase = baseDir.canonicalFile
            val candidate = File(canonicalBase, relativeName).canonicalFile
            val basePath = canonicalBase.path
            val candidatePath = candidate.path
            if (candidatePath == basePath || candidatePath.startsWith(basePath + File.separator)) {
                candidate
            } else {
                null
            }
        }.getOrNull()
    }
}

private fun moveFileCrossPartition(
    source: File,
    destination: File,
): Boolean {
    val copied = FileSafeguards.safeCopyAndVerify(source, destination)
    if (!copied) {
        FileSafeguards.safeDelete(destination).discard()
        return false
    }
    val sourceDeleted = FileSafeguards.safeDelete(source)
    if (!sourceDeleted) {
        FileSafeguards.safeDelete(destination).discard()
        return false
    }
    return true
}

private fun moveDirectoryCrossPartition(
    source: File,
    destination: File,
): Boolean {
    if (!FileSafeguards.ensureDirectoryExists(destination)) return false
    val children = source.listFiles() ?: return false
    var allCopied = true
    for (child in children) {
        val childDest = File(destination, child.name)
        val ok =
            if (child.isDirectory) {
                moveDirectoryCrossPartition(child, childDest)
            } else {
                FileSafeguards.safeCopyAndVerify(child, childDest)
            }
        if (!ok) {
            FileSafeguards.safeDeleteRecursively(destination).discard()
            allCopied = false
            break
        }
    }
    val removedSource = allCopied && FileSafeguards.safeDeleteRecursively(source)
    if (allCopied && !removedSource) {
        FileSafeguards.safeDeleteRecursively(destination).discard()
    }
    return removedSource
}

private fun Boolean.discard() = Unit
