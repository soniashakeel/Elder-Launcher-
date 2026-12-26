package com.elderlauncher.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import java.io.File

/**
 * Safely opens a local directory in Android's file manager via `ACTION_VIEW` SAF intents.
 * Returns a structured [DirectoryOpenResult] so callers never crash on Android 11+ scoped storage
 * and can display a Copy Path fallback dialog when no external file manager handles the URI.
 */
sealed interface DirectoryOpenResult {
    data class Opened(val path: String) : DirectoryOpenResult
    data class FallbackNeeded(val path: String, val reason: String) : DirectoryOpenResult
}

object DirectoryOpener {

    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    /**
     * Converts a `/storage/emulated/0/...` path into a standard SAF `primary:` document ID.
     * Pure JVM-testable helper.
     */
    fun toPrimaryDocumentId(absolutePath: String, externalRootPath: String = "/storage/emulated/0"): String? {
        val cleanRoot = externalRootPath.trimEnd('/')
        val cleanPath = absolutePath.trimEnd('/')
        return when {
            cleanPath == cleanRoot -> "primary:"
            cleanPath.startsWith("$cleanRoot/") -> "primary:" + cleanPath.removePrefix("$cleanRoot/")
            else -> null
        }
    }

    /**
     * Attempts to open [directory] via Android's document/file manager intents.
     * Creates [directory] first if it does not yet exist and is writable.
     */
    fun openDirectory(context: Context, directory: File): DirectoryOpenResult {
        runCatching { if (!directory.exists()) directory.mkdirs() }
        val absPath = runCatching { directory.canonicalPath }.getOrDefault(directory.absolutePath)

        val extRoot = runCatching { Environment.getExternalStorageDirectory().absolutePath }
            .getOrDefault("/storage/emulated/0")
        val docId = toPrimaryDocumentId(absPath, extRoot)
            ?: toPrimaryDocumentId(absPath, "/storage/emulated/0")

        val candidates = buildList {
            if (docId != null) {
                val docUri = DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, docId)
                add(
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(docUri, DocumentsContract.Document.MIME_TYPE_DIR)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                )
            }
            add(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(Uri.parse("content://$EXTERNAL_STORAGE_AUTHORITY/document/primary%3A"), DocumentsContract.Document.MIME_TYPE_DIR)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }.takeIf { docId != null }
            )
            // Fallback generic folder intent used by third-party file managers (e.g. ZArchiver, Solid Explorer)
            add(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(Uri.fromFile(directory), "resource/folder")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.filterNotNull()

        // Skip raw file:// intents on Android 7+ if they throw FileUriExposedException, and try SAF first.
        for (intent in candidates) {
            if (intent.data?.scheme == "file") {
                val canHandle = runCatching {
                    intent.resolveActivity(context.packageManager) != null
                }.getOrDefault(false)
                if (!canHandle) continue
            }
            try {
                context.startActivity(intent)
                // If we only had a generic primary: root URI fallback, still show exact path if not matching
                if (docId == null) {
                    return DirectoryOpenResult.FallbackNeeded(
                        path = absPath,
                        reason = "Android scoped storage restricts direct browsing of app-private folders. Use the path below or copy it."
                    )
                }
                return DirectoryOpenResult.Opened(absPath)
            } catch (_: ActivityNotFoundException) {
                continue
            } catch (_: SecurityException) {
                continue
            } catch (_: Throwable) {
                continue
            }
        }

        val reason = if (absPath.contains("/Android/data/") || absPath.contains("/data/user/")) {
            "Android 11+ restricts external file managers from opening this app-private folder directly. You can copy the path below."
        } else {
            "No compatible file manager app was found to open this folder directly. You can copy the path below."
        }
        return DirectoryOpenResult.FallbackNeeded(path = absPath, reason = reason)
    }
}
