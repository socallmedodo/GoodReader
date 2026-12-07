package com.goodreader.app.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Exports GoodReader's library metadata, reading settings, AI endpoint and custom fonts.
 * Original documents selected through Android's Storage Access Framework are not copied.
 */
object LibraryBackupManager {
    data class BackupSummary(
        val books: Int,
        val folders: Int,
        val fonts: Int,
    )

    private const val SCHEMA_VERSION = 1
    private const val MAX_BACKUP_BYTES = 64L * 1024L * 1024L
    private const val MAX_FONT_BYTES = 16L * 1024L * 1024L
    private val preferenceFiles = listOf(
        "goodreader_library",
        "goodreader_settings",
        "goodreader_ai_settings",
        "goodreader_reading_stats",
    )
    private val fontNamePattern = Regex("^[A-Za-z0-9._-]{1,120}\\.(?i:ttf|otf)$")

    suspend fun export(context: Context, destination: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val fontsDirectory = java.io.File(context.filesDir, "reader-fonts")
        val fontFiles = fontsDirectory.listFiles()
            .orEmpty()
            .filter { it.isFile && fontNamePattern.matches(it.name) }
            .take(20)

        val summary = summaryFrom(context)
        val output = resolver.openOutputStream(destination, "w")
            ?: throw IOException("Could not create the backup file.")

        ZipOutputStream(output.buffered()).use { zip ->
            writeEntry(zip, "manifest.json", JSONObject()
                .put("product", "GoodReader")
                .put("schemaVersion", SCHEMA_VERSION)
                .put("createdAt", System.currentTimeMillis())
                .put("includesOriginalBooks", false)
                .toString().toByteArray(StandardCharsets.UTF_8))

            preferenceFiles.forEach { fileName ->
                val data = encodePreferences(context.getSharedPreferences(fileName, Context.MODE_PRIVATE))
                    .toByteArray(StandardCharsets.UTF_8)
                writeEntry(zip, "preferences/$fileName.json", data)
            }

            var fontBytes = 0L
            fontFiles.forEach { file ->
                val length = file.length()
                require(length in 1..MAX_FONT_BYTES) { "A custom font is larger than the backup limit." }
                fontBytes += length
                require(fontBytes <= MAX_BACKUP_BYTES) { "Custom fonts exceed the backup size limit." }
                writeEntry(zip, "fonts/" + file.name, file.readBytes())
            }
        }
        summary.copy(fonts = fontFiles.size)
    }

    suspend fun restore(context: Context, source: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(source)
            ?: throw IOException("Could not open the selected backup.")
        val documents = mutableMapOf<String, ByteArray>()
        var totalBytes = 0L

        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (entry.isDirectory) {
                    zip.closeEntry()
                    continue
                }
                val bytes = readEntry(zip, MAX_BACKUP_BYTES - totalBytes)
                totalBytes += bytes.size
                if (totalBytes > MAX_BACKUP_BYTES) {
                    throw IOException("This backup is larger than GoodReader's 64 MB safety limit.")
                }

                val knownEntry = name == "manifest.json" ||
                    preferenceFiles.any { name == "preferences/$it.json" } ||
                    (name.startsWith("fonts/") && fontNamePattern.matches(name.removePrefix("fonts/")))
                if (knownEntry) {
                    require(name !in documents) { "The backup contains a duplicate entry." }
                    documents[name] = bytes
                }
                zip.closeEntry()
            }
        }

        val manifest = documents["manifest.json"]?.let { JSONObject(String(it, StandardCharsets.UTF_8)) }
            ?: throw IOException("This is not a valid GoodReader backup.")
        require(manifest.optString("product") == "GoodReader") { "This backup belongs to a different app." }
        require(manifest.optInt("schemaVersion", -1) == SCHEMA_VERSION) {
            "This backup was created by an incompatible GoodReader version."
        }

        val decodedPreferences = preferenceFiles.associateWith { fileName ->
            val bytes = documents["preferences/$fileName.json"]
                ?: if (fileName == "goodreader_library") {
                    throw IOException("The backup does not contain library data.")
                } else ByteArray(0)
            if (bytes.isEmpty()) JSONObject() else JSONObject(String(bytes, StandardCharsets.UTF_8))
        }

        val libraryDocument = decodedPreferences.getValue("goodreader_library")
        val booksJson = libraryDocument.optJSONObject("books_json")
            ?.takeIf { it.optString("type") == "string" }
            ?.optString("value")
            ?: throw IOException("The backup does not contain valid library entries.")
        val booksArray = runCatching { JSONArray(booksJson) }
            .getOrElse { throw IOException("The backup's library data is damaged.") }
        require(booksArray.length() <= 10_000) { "The backup contains too many books." }
        for (index in 0 until booksArray.length()) {
            val item = booksArray.optJSONObject(index)
                ?: throw IOException("A book entry in this backup is invalid.")
            require(item.optString("uri").isNotBlank()) { "A book entry is missing its file reference." }
        }
        val foldersJson = libraryDocument.optJSONObject("folders_json")
            ?.takeIf { it.optString("type") == "string" }
            ?.optString("value")
        if (!foldersJson.isNullOrBlank()) {
            val foldersArray = runCatching { JSONArray(foldersJson) }
                .getOrElse { throw IOException("The backup's folder data is damaged.") }
            require(foldersArray.length() <= 2_000) { "The backup contains too many folders." }
        }

        val fontDirectory = java.io.File(context.filesDir, "reader-fonts")
        if (!fontDirectory.exists() && !fontDirectory.mkdirs()) {
            throw IOException("Could not prepare the custom-font folder.")
        }

        val restoredFonts = mutableSetOf<String>()
        documents.filterKeys { it.startsWith("fonts/") }.forEach { (entryName, bytes) ->
            val fileName = entryName.removePrefix("fonts/")
            require(fontNamePattern.matches(fileName)) { "The backup contains an invalid font filename." }
            require(bytes.isNotEmpty() && bytes.size.toLong() <= MAX_FONT_BYTES) { "A custom font in the backup is invalid or too large." }
            val target = java.io.File(fontDirectory, fileName)
            val temporary = java.io.File(fontDirectory, "$fileName.restore")
            temporary.writeBytes(bytes)
            try {
                Typeface.createFromFile(temporary)
                if (target.exists() && !target.delete()) throw IOException("Could not replace a custom font.")
                if (!temporary.renameTo(target)) throw IOException("Could not restore a custom font.")
                restoredFonts += fileName
            } finally {
                temporary.delete()
            }
        }

        rewriteCustomFontPaths(decodedPreferences.getValue("goodreader_settings"), fontDirectory, restoredFonts)

        preferenceFiles.forEach { fileName ->
            restorePreferences(
                context.getSharedPreferences(fileName, Context.MODE_PRIVATE),
                decodedPreferences.getValue(fileName),
            )
        }

        summaryFrom(context).copy(fonts = restoredFonts.size)
    }

    private fun encodePreferences(preferences: SharedPreferences): String {
        val root = JSONObject()
        preferences.all.toSortedMap().forEach { (key, value) ->
            val encoded = when (value) {
                is String -> JSONObject().put("type", "string").put("value", value)
                is Boolean -> JSONObject().put("type", "boolean").put("value", value)
                is Int -> JSONObject().put("type", "int").put("value", value)
                is Long -> JSONObject().put("type", "long").put("value", value)
                is Float -> JSONObject().put("type", "float").put("value", value.toDouble())
                is Set<*> -> JSONObject().put("type", "stringSet")
                    .put("value", JSONArray(value.filterIsInstance<String>().sorted()))
                else -> null
            }
            if (encoded != null) root.put(key, encoded)
        }
        return root.toString()
    }

    private fun restorePreferences(preferences: SharedPreferences, document: JSONObject) {
        val editor = preferences.edit().clear()
        val keys = document.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val item = document.optJSONObject(key) ?: continue
            when (item.optString("type")) {
                "string" -> editor.putString(key, item.optString("value"))
                "boolean" -> editor.putBoolean(key, item.optBoolean("value"))
                "int" -> editor.putInt(key, item.optInt("value"))
                "long" -> editor.putLong(key, item.optLong("value"))
                "float" -> editor.putFloat(key, item.optDouble("value").toFloat())
                "stringSet" -> {
                    val array = item.optJSONArray("value") ?: JSONArray()
                    val values = buildSet {
                        for (index in 0 until array.length()) {
                            array.optString(index).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                    editor.putStringSet(key, values)
                }
            }
        }
        if (!editor.commit()) {
            throw IOException("Could not save GoodReader backup data.")
        }
    }

    private fun rewriteCustomFontPaths(
        settings: JSONObject,
        directory: java.io.File,
        restoredFonts: Set<String>,
    ) {
        listOf("fontFamily", "persianFontFamily").forEach { key ->
            val item = settings.optJSONObject(key) ?: return@forEach
            val value = item.optString("value")
            if (!value.startsWith("custom:")) return@forEach
            val fileName = value.substringAfterLast('/').substringAfterLast('\\')
            val restored = fileName in restoredFonts
            val newValue = if (restored) "custom:" + java.io.File(directory, fileName).absolutePath
                else if (key == "fontFamily") "serif" else "naskh"
            item.put("value", newValue)
        }
    }

    private fun summaryFrom(context: Context): BackupSummary {
        val library = context.getSharedPreferences("goodreader_library", Context.MODE_PRIVATE)
        val books = runCatching { JSONArray(library.getString("books_json", "[]")).length() }.getOrDefault(0)
        val folders = runCatching { JSONArray(library.getString("folders_json", "[]")).length() }.getOrDefault(0)
        return BackupSummary(books, folders, 0)
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun readEntry(zip: ZipInputStream, remainingLimit: Long): ByteArray {
        if (remainingLimit <= 0L) throw IOException("This backup is larger than GoodReader's 64 MB safety limit.")
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var countTotal = 0L
        while (true) {
            val count = zip.read(buffer)
            if (count < 0) break
            countTotal += count
            if (countTotal > remainingLimit) {
                throw IOException("This backup is larger than GoodReader's 64 MB safety limit.")
            }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
