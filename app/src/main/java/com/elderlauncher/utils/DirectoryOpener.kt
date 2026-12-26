package com.elderlauncher.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Environment
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import java.io.File

/**
 * Safely opens a local directory in Android's file manager via `content://` `ACTION_VIEW` intents.
 * Returns a structured [DirectoryOpenResult] so callers never crash on Android 11+ scoped storage
 * (e.g., Samsung My Files) and always show a Copy Path fallback dialog when no external file
 * manager can browse the target folder directly.
 */
sealed interface DirectoryOpenResult {
    data class Opened(val path: String) : DirectoryOpenResult
    data class FallbackNeeded(val path: String, val reason: String) : DirectoryOpenResult
}

object DirectoryOpener {

    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
    private const val DIR_READ_WRITE_FLAGS =
        Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION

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
     * Returns true when [absolutePath] resides inside app-private storage that external file
     * managers (such as Samsung My Files on Android 11+) generally block from direct browsing.
     */
    fun isAppPrivatePath(absolutePath: String): Boolean {
        val normalized = absolutePath.replace('\\', '/')
        return normalized.contains("/Android/data/") ||
            normalized.contains("/data/user/") ||
            normalized.contains("/data/data/")
    }

    /**
     * Attempts to open [directory] via scoped `FileProvider` `content://` URI first, then SAF
     * `vnd.android.document/directory` for public shared storage paths. Never exposes raw
     * `file://` URIs and never silently falls back to opening an unrelated root directory.
     */
    fun openDirectory(context: Context, directory: File): DirectoryOpenResult {
        runCatching { if (!directory.exists()) directory.mkdirs() }
        val absPath = runCatching { directory.canonicalPath }.getOrDefault(directory.absolutePath)
        val isPrivate = isAppPrivatePath(absPath)

        val candidates = mutableListOf<Intent>()

        // 1. Scoped FileProvider content:// URI with read+write grants (safe across Android 7–16+)
        runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                directory
            )
        }.getOrNull()?.let { contentUri ->
            candidates.add(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(contentUri, DocumentsContract.Document.MIME_TYPE_DIR)
                    addFlags(DIR_READ_WRITE_FLAGS)
                }
            )
        }

        // 2. SAF ExternalStorage document URI for public shared storage directories only
        if (!isPrivate) {
            val extRoot = runCatching { Environment.getExternalStorageDirectory().absolutePath }
                .getOrDefault("/storage/emulated/0")
            val docId = toPrimaryDocumentId(absPath, extRoot)
                ?: toPrimaryDocumentId(absPath, "/storage/emulated/0")
            if (docId != null) {
                val docUri = DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, docId)
                candidates.add(
                    Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(docUri, DocumentsContract.Document.MIME_TYPE_DIR)
                        addFlags(DIR_READ_WRITE_FLAGS)
                    }
                )
            }
        }

        val pm = context.packageManager
        for (intent in candidates) {
            val handlers = runCatching {
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrDefault(emptyList())
            if (handlers.isEmpty()) continue

            val uri = intent.data
            if (uri != null && uri.scheme == "content") {
                handlers.forEach { resolveInfo ->
                    val pkg = resolveInfo.activityInfo?.packageName ?: return@forEach
                    runCatching {
                        context.grantUriPermission(
                            pkg,
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    }
                }
            }

            try {
                context.startActivity(intent)
                return DirectoryOpenResult.Opened(absPath)
            } catch (_: ActivityNotFoundException) {
                continue
            } catch (_: SecurityException) {
                continue
            } catch (_: Throwable) {
                continue
            }
        }

        val reason = if (isPrivate) {
            "Android 11+ restricts file managers like Samsung My Files from opening app-private folders directly. Copy the path below to navigate there."
        } else {
            "No compatible file manager app was found to open this folder directly. Copy the path below to open it manually."
        }
        return DirectoryOpenResult.FallbackNeeded(path = absPath, reason = reason)
    }
}
