package com.salisalvia.salviabrowxer.engine

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

/**
 * Single place that knows how finished downloads are stored and exposed to other apps.
 *
 * - Android 10+: rows in MediaStore Downloads (content:// URIs owned by the system).
 * - Android 7–9: files in app-specific external storage exposed through [FileProvider].
 *   Raw file:// URIs are never handed to other apps (FileUriExposedException on API 24+);
 *   records written by older versions are transparently converted.
 */
object DownloadFileAccess {
    const val DOWNLOAD_FOLDER = "SalviaBrowxer"

    fun authority(context: Context): String = context.packageName + ".fileprovider"

    fun shareableUriForFile(
        context: Context,
        file: File,
    ): Uri =
        runCatching { FileProvider.getUriForFile(context, authority(context), file) }
            .getOrElse { Uri.fromFile(file) }

    /** Converts a stored localUri into a URI that is safe to pass in an Intent. */
    fun shareableUri(
        context: Context,
        storedUri: String,
    ): Uri? {
        if (storedUri.isBlank()) return null
        val parsed = runCatching { Uri.parse(storedUri) }.getOrNull() ?: return null
        return when (parsed.scheme) {
            ContentResolver.SCHEME_CONTENT -> {
                parsed
            }

            ContentResolver.SCHEME_FILE -> {
                val file = File(parsed.path ?: return null)
                if (!file.exists()) return null
                runCatching { FileProvider.getUriForFile(context, authority(context), file) }.getOrNull()
            }

            else -> {
                null
            }
        }
    }

    fun openIntent(
        context: Context,
        storedUri: String,
        mimeType: String,
        fileName: String,
    ): Intent? {
        val uri = shareableUri(context, storedUri) ?: return null
        val type = DownloadFilePolicy.outputMimeType(mimeType, fileName)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, type)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun shareIntent(
        context: Context,
        storedUri: String,
        mimeType: String,
        fileName: String,
    ): Intent? {
        val uri = shareableUri(context, storedUri) ?: return null
        val type = DownloadFilePolicy.outputMimeType(mimeType, fileName)
        val send =
            Intent(Intent.ACTION_SEND).apply {
                this.type = type
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TITLE, fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        return Intent.createChooser(send, fileName).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    }

    /**
     * Deletes the published file behind a download record. Returns true when nothing is left
     * behind (deleted, or already gone). Only files this app published are touched: a content
     * URI is removed through the resolver (the app owns its own MediaStore rows), a legacy
     * file only when it lives inside this app's download folder.
     *
     * When [fileName] is provided and the stored URI cannot be deleted directly (for example
     * a MediaStore entry published by an earlier install), this app's own MediaStore rows for
     * the same folder and display name are removed as a fallback so the file never survives
     * its record.
     */
    fun deletePublishedFile(
        context: Context,
        storedUri: String,
        fileName: String = "",
    ): Boolean {
        // Neither a location nor a name: nothing can be left behind.
        if (storedUri.isBlank() && fileName.isBlank()) return true
        val parsed = runCatching { Uri.parse(storedUri) }.getOrNull()
        val deleted = parsed?.let { deleteUriDirectly(context, it) } ?: false
        // The name-based fallback is only allowed for records that own a published location:
        // a blank URI (FAILED/incomplete) never published a file, and deleting by display
        // name could destroy a *different* completed download that shares the sanitized name.
        return deleted ||
            (storedUri.isNotBlank() && fileName.isNotBlank() && deleteMediaStoreRowsByName(context, fileName))
    }

    /**
     * Removes the file behind a single content/file URI. A content URI is removed through
     * the resolver (the app owns its own MediaStore rows); a legacy file only when it lives
     * inside this app's download folder.
     */
    private fun deleteUriDirectly(
        context: Context,
        parsed: Uri,
    ): Boolean =
        runCatching {
            when (parsed.scheme) {
                ContentResolver.SCHEME_CONTENT -> {
                    if (parsed.authority == authority(context)) {
                        legacyFileFor(context, parsed)?.let { it.delete() || !it.exists() } ?: false
                    } else {
                        context.contentResolver.delete(parsed, null, null) >= 0
                    }
                }

                ContentResolver.SCHEME_FILE -> {
                    val file = File(parsed.path ?: return@runCatching false)
                    if (!isInsideDownloadFolder(context, file)) return@runCatching false
                    file.delete() || !file.exists()
                }

                else -> {
                    false
                }
            }
        }.getOrDefault(false)

    /**
     * Deletes this app's own MediaStore download rows whose folder and display name match
     * [fileName]. Only rows under this app's download folder are targeted, and only on
     * Android 10+ where the collection exists.
     */
    private fun deleteMediaStoreRowsByName(
        context: Context,
        fileName: String,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            val selection =
                "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME}=?"
            val selectionArgs =
                arrayOf("${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOAD_FOLDER/", fileName)
            context.contentResolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI, selection, selectionArgs) > 0
        }.getOrDefault(false)
    }

    /**
     * Renames the published file behind a download record.
     *
     * MediaStore rows are updated through the resolver (this app owns the row it published) and
     * legacy files are renamed inside this app's download folder. Returns the values the record
     * must store afterwards, or null when the stored location cannot be renamed — the caller then
     * keeps the old record untouched. A rename that would replace an existing file fails rather
     * than destroy it.
     */
    fun renamePublishedFile(
        context: Context,
        storedUri: String,
        newFileName: String,
    ): RenamedFile? {
        val target = renameTarget(storedUri, newFileName) ?: return null
        return runCatching { applyRename(context, target) }.getOrNull()
    }

    /** Effective state of a finished download after a rename; what the record must store. */
    data class RenamedFile(
        /** Storage URI (a legacy file moves to a new FileProvider URI; a MediaStore row keeps its URI). */
        val storedUri: String,
        /** Name the file actually has on disk; the provider may have adjusted the requested one. */
        val fileName: String,
    )

    private class RenameTarget(
        val uri: Uri,
        val fileName: String,
    )

    private fun renameTarget(
        storedUri: String,
        newFileName: String,
    ): RenameTarget? {
        val safeName = newFileName.trim()
        if (safeName.isBlank() || safeName.contains('/') || safeName.contains('\\')) return null
        val parsed = runCatching { Uri.parse(storedUri) }.getOrNull() ?: return null
        return RenameTarget(parsed, safeName)
    }

    private fun applyRename(
        context: Context,
        target: RenameTarget,
    ): RenamedFile? =
        when (target.uri.scheme) {
            ContentResolver.SCHEME_CONTENT -> {
                if (target.uri.authority == authority(context)) {
                    renameLegacyFile(context, target)
                } else {
                    renameMediaStoreRow(context, target)
                }
            }

            ContentResolver.SCHEME_FILE -> {
                renameLegacyFile(context, target)
            }

            else -> {
                null
            }
        }

    /**
     * Renames a MediaStore row this app owns. The row URI stays stable across the update, but
     * the provider may adjust the requested display name (e.g. append " (1)" on a collision),
     * so the final name is re-read afterwards — for the same reason publishFile re-queries
     * after inserting.
     */
    private fun renameMediaStoreRow(
        context: Context,
        target: RenameTarget,
    ): RenamedFile? {
        val resolver = context.contentResolver
        val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, target.fileName) }
        return if (resolver.update(target.uri, values, null, null) > 0) {
            queryDisplayName(resolver, target.uri)?.let { finalName ->
                RenamedFile(storedUri = target.uri.toString(), fileName = finalName)
            }
        } else {
            null
        }
    }

    private fun queryDisplayName(
        resolver: ContentResolver,
        uri: Uri,
    ): String? =
        runCatching {
            resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()

    private fun renameLegacyFile(
        context: Context,
        target: RenameTarget,
    ): RenamedFile? = legacyFileToRename(context, target)?.let { file -> renameToNewName(context, file, target) }

    /** The legacy file a stored URI points at, or null when it is missing or out of bounds. */
    private fun legacyFileToRename(
        context: Context,
        target: RenameTarget,
    ): File? {
        val file =
            if (target.uri.scheme == ContentResolver.SCHEME_CONTENT) {
                legacyFileFor(context, target.uri)
            } else {
                target.uri.path?.let(::File)
            } ?: return null
        return if (file.exists() && isInsideDownloadFolder(context, file)) file else null
    }

    private fun renameToNewName(
        context: Context,
        file: File,
        target: RenameTarget,
    ): RenamedFile? {
        val destination = File(file.parentFile, target.fileName)
        // POSIX rename() silently replaces an existing destination: renaming onto another
        // download would destroy that file while its record survives. Refuse instead and keep
        // the old record untouched.
        val renameable = destination == file || !destination.exists()
        // Legacy records carry either a file:// URI from very old versions or a FileProvider
        // URI; either way the record keeps working when it names the renamed file through the
        // provider, never a raw file:// URI.
        return if (renameable && file.renameTo(destination)) {
            RenamedFile(
                storedUri = shareableUriForFile(context, destination).toString(),
                fileName = target.fileName,
            )
        } else {
            null
        }
    }

    private fun downloadRoots(context: Context): List<File> =
        listOfNotNull(
            context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS),
            File(context.filesDir, "downloads"),
        ).map { File(it, DOWNLOAD_FOLDER) }

    private fun isInsideDownloadFolder(
        context: Context,
        file: File,
    ): Boolean {
        val canonical = runCatching { file.canonicalPath }.getOrNull() ?: return false
        return downloadRoots(context).any { root ->
            val rootPath = runCatching { root.canonicalPath }.getOrNull() ?: return@any false
            canonical.startsWith(rootPath + File.separator)
        }
    }

    /** Resolves a FileProvider URI produced by [shareableUriForFile] back to its file. */
    private fun legacyFileFor(
        context: Context,
        uri: Uri,
    ): File? {
        val name = uri.lastPathSegment ?: return null
        return downloadRoots(context)
            .map { File(it, name) }
            .firstOrNull { it.exists() && isInsideDownloadFolder(context, it) }
    }
}
