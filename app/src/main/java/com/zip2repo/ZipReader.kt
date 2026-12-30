package com.zip2repo

import android.content.Context
import android.net.Uri
import java.util.zip.ZipInputStream

data class ZipFileEntry(val path: String, val bytes: ByteArray)

object ZipReader {
    fun read(context: Context, uri: Uri): List<ZipFileEntry> {
        val result = mutableListOf<ZipFileEntry>()
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { "ZIP file open nahi hui." }
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val safe = entry.name.replace('\\', '/').trimStart('/')
                        require(safe.isNotBlank() && safe.split('/').none { it == ".." }) {
                            "ZIP mein unsafe file path mila: ${entry.name}"
                        }
                        val bytes = zip.readBytes()
                        result += ZipFileEntry(safe, bytes)
                        require(result.size <= 500) { "MVP limit: maximum 500 files per ZIP." }
                        require(bytes.size <= 90 * 1024 * 1024) { "A single file is too large for this uploader." }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        require(result.isNotEmpty()) { "ZIP mein upload karne layak files nahi mili." }
        return result
    }
}
