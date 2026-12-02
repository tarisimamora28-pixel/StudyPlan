package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.model.Course
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

private const val TAG = "ScheduleImportService"
private const val MAX_INLINE_BYTES = 18 * 1024 * 1024 // Stay safely below 20MB Gemini inline limit

class ScheduleImportService(private val appContext: Context) {

    private val scheduleSchema by lazy {
        val courseSchema = Schema.obj(
            properties = mapOf(
                "code" to Schema.string("Kode mata kuliah singkat seperti IF301 atau MK"),
                "name" to Schema.string("Nama lengkap mata kuliah"),
                "lecturer" to Schema.string("Nama dosen pengampu jika tersedia, jika tidak kosongkan"),
                "room" to Schema.string("Nama atau nomor ruang kelas jika tersedia, jika tidak isi Ruang Kelas"),
                "building" to Schema.string("Nama gedung/fakultas jika tersedia, jika tidak kosongkan"),
                "dayOfWeek" to Schema.integer("Hari kuliah dalam angka: 1=Senin, 2=Selasa, 3=Rabu, 4=Kamis, 5=Jumat, 6=Sabtu, 7=Minggu"),
                "startHour" to Schema.integer("Jam mulai format 24 jam (0..23)"),
                "startMinute" to Schema.integer("Menit mulai (0..59)"),
                "endHour" to Schema.integer("Jam selesai format 24 jam (0..23)"),
                "endMinute" to Schema.integer("Menit selesai (0..59)"),
                "credits" to Schema.integer("Jumlah SKS antara 1..10, default 3 jika tidak tertulis")
            ),
            optionalProperties = listOf(
                "code",
                "lecturer",
                "room",
                "building",
                "startMinute",
                "endMinute",
                "credits"
            )
        )
        Schema.obj(
            properties = mapOf(
                "courses" to Schema.array(
                    items = courseSchema,
                    description = "Daftar seluruh mata kuliah yang ditemukan pada jadwal"
                )
            )
        )
    }

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scheduleSchema
            }
        )
    }

    private val pastelHexes = listOf(
        "#5B8DEF",
        "#E57399",
        "#43B59B",
        "#9B7EDE",
        "#F09C67",
        "#4AAEE0"
    )

    suspend fun extractScheduleFromUri(uri: Uri): Result<Pair<String, List<Course>>> {
        return try {
            val fileName = resolveDisplayName(uri) ?: "File Jadwal"
            val mimeType = appContext.contentResolver.getType(uri)?.lowercase().orEmpty()
            val ext = fileName.substringAfterLast('.', "").lowercase()

            val responseText = withTimeout(60_000L) {
                when {
                    mimeType.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "heic") -> {
                        val bitmap = withContext(Dispatchers.IO) { decodeScaledBitmap(uri) }
                            ?: throw IllegalArgumentException("Gambar tidak dapat dibuka. Coba pilih file foto/screenshot lain.")
                        val response = model.generateContent(
                            content {
                                image(bitmap)
                                text(buildExtractionPrompt("gambar jadwal kuliah / KRS"))
                            }
                        )
                        response.text
                    }

                    mimeType == "application/pdf" || ext == "pdf" -> {
                        val bytes = withContext(Dispatchers.IO) { readBoundedBytes(uri) }
                        val response = model.generateContent(
                            content {
                                inlineData(bytes, "application/pdf")
                                text(buildExtractionPrompt("dokumen PDF jadwal kuliah / KRS"))
                            }
                        )
                        response.text
                    }

                    ext == "docx" || mimeType.contains("wordprocessingml") -> {
                        val docText = withContext(Dispatchers.IO) { extractXmlTextFromOfficeZip(uri, "word/document.xml") }
                        if (docText.isBlank()) {
                            throw IllegalArgumentException("Isi dokumen Word kosong atau tidak terbaca.")
                        }
                        val response = model.generateContent(
                            "${buildExtractionPrompt("dokumen Word (.docx)")}\n\nIsi dokumen:\n${docText.take(28_000)}"
                        )
                        response.text
                    }

                    ext == "xlsx" || mimeType.contains("spreadsheetml") -> {
                        val sheetText = withContext(Dispatchers.IO) { extractXlsxText(uri) }
                        if (sheetText.isBlank()) {
                            throw IllegalArgumentException("Isi file Excel (.xlsx) kosong atau tidak terbaca.")
                        }
                        val response = model.generateContent(
                            "${buildExtractionPrompt("tabel Excel (.xlsx)")}\n\nIsi tabel:\n${sheetText.take(28_000)}"
                        )
                        response.text
                    }

                    else -> {
                        val plainText = withContext(Dispatchers.IO) {
                            val bytes = readBoundedBytes(uri)
                            String(bytes, StandardCharsets.UTF_8)
                        }
                        if (plainText.isBlank()) {
                            throw IllegalArgumentException("File kosong atau format biner tidak didukung. Gunakan PDF, Foto/Screenshot, CSV, TXT, DOCX, atau XLSX.")
                        }
                        val response = model.generateContent(
                            "${buildExtractionPrompt("file teks/CSV jadwal ($fileName)")}\n\nIsi file:\n${plainText.take(28_000)}"
                        )
                        response.text
                    }
                }
            } ?: throw IllegalStateException("AI tidak mengembalikan hasil pembacaan jadwal.")

            val parsed = parseScheduleJson(responseText)
            if (parsed.isEmpty()) {
                Result.failure(IllegalStateException("Tidak ada jadwal mata kuliah yang terdeteksi di $fileName. Pastikan file berisi daftar hari, jam, dan nama mata kuliah."))
            } else {
                Result.success(fileName to parsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Schedule extraction timed out", e)
            Result.failure(IllegalStateException("Waktu pembacaan file habis (60 detik). Pastikan koneksi internet stabil lalu coba lagi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to extract schedule from uri", e)
            Result.failure(e)
        }
    }

    suspend fun extractScheduleFromText(rawText: String): Result<List<Course>> {
        val clean = rawText.trim()
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tempel teks jadwal mata kuliah terlebih dahulu."))
        }
        return try {
            val responseText = withTimeout(60_000L) {
                model.generateContent(
                    "${buildExtractionPrompt("teks jadwal kuliah")}\n\nTeks jadwal:\n${clean.take(28_000)}"
                ).text
            } ?: throw IllegalStateException("AI tidak mengembalikan hasil pembacaan jadwal.")

            val parsed = parseScheduleJson(responseText)
            if (parsed.isEmpty()) {
                Result.failure(IllegalStateException("Tidak ada mata kuliah yang terdeteksi dari teks tersebut."))
            } else {
                Result.success(parsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Text schedule extraction timed out", e)
            Result.failure(IllegalStateException("Waktu pembacaan teks habis (60 detik). Coba lagi."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to extract schedule from text", e)
            Result.failure(e)
        }
    }

    private fun buildExtractionPrompt(sourceKind: String): String = """
        Kamu adalah asisten akademik StudyPlan. Ekstrak seluruh jadwal mata kuliah dari $sourceKind ini ke dalam JSON sesuai skema.
        Aturan:
        - dayOfWeek: 1=Senin/Monday, 2=Selasa/Tuesday, 3=Rabu/Wednesday, 4=Kamis/Thursday, 5=Jumat/Friday, 6=Sabtu/Saturday, 7=Minggu/Sunday.
        - Jika jam selesai tidak tertulis eksplisit, hitung otomatis dari jam mulai + 100 menit (atau sesuai SKS).
        - Jika ada jadwal yang berulang pada beberapa hari berbeda, buat item terpisah per hari.
        - Jangan mengarang mata kuliah yang tidak ada di sumber.
    """.trimIndent()

    private fun parseScheduleJson(jsonString: String): List<Course> {
        val root = JSONObject(jsonString)
        val arr = root.optJSONArray("courses") ?: return emptyList()
        val result = mutableListOf<Course>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim().take(100)
            if (name.isBlank()) continue
            val code = obj.optString("code", "").trim().ifBlank { "MK" }.take(20)
            val lecturer = obj.optString("lecturer", "").trim().take(80)
            val room = obj.optString("room", "").trim().ifBlank { "Ruang Kelas" }.take(60)
            val building = obj.optString("building", "").trim().take(60)
            val dayOfWeek = obj.optLong("dayOfWeek", 1L).coerceIn(1L, 7L)
            val startHour = obj.optInt("startHour", 8).coerceIn(0, 23)
            val startMin = obj.optInt("startMinute", 0).coerceIn(0, 59)
            val startTotal = (startHour * 60L + startMin).coerceIn(0L, 1439L)

            val rawEndHour = obj.optInt("endHour", (startHour + 2).coerceAtMost(23)).coerceIn(0, 23)
            val rawEndMin = obj.optInt("endMinute", startMin).coerceIn(0, 59)
            val candidateEnd = (rawEndHour * 60L + rawEndMin).coerceIn(0L, 1439L)
            val endTotal = if (candidateEnd > startTotal) candidateEnd else (startTotal + 90L).coerceAtMost(1439L)

            val credits = obj.optLong("credits", 3L).coerceIn(1L, 10L)
            result.add(
                Course(
                    code = code,
                    name = name,
                    lecturer = lecturer,
                    room = room,
                    building = building,
                    dayOfWeek = dayOfWeek,
                    startTimeMinutes = startTotal,
                    endTimeMinutes = endTotal,
                    colorHex = pastelHexes[i % pastelHexes.size],
                    credits = credits
                )
            )
        }
        return result
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull() ?: uri.lastPathSegment
    }

    private fun readBoundedBytes(uri: Uri): ByteArray {
        val stream = appContext.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("File tidak dapat diakses.")
        return stream.use { input ->
            val buffer = ByteArray(8192)
            val out = ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_INLINE_BYTES) {
                    throw IllegalArgumentException("Ukuran file melebihi batas 18 MB.")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
    }

    private fun decodeScaledBitmap(uri: Uri): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        var sample = 1
        while (maxDim / sample > 1600) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return appContext.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }

    private fun extractXmlTextFromOfficeZip(uri: Uri, targetEntry: String): String {
        val sb = StringBuilder()
        appContext.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name.equals(targetEntry, ignoreCase = true)) {
                        val xml = zip.readBytes().toString(StandardCharsets.UTF_8)
                        val cleaned = xml
                            .replace("</w:p>", "\n")
                            .replace("</w:tc>", " | ")
                            .replace(Regex("<[^>]+>"), " ")
                            .replace(Regex("[ \\t]+"), " ")
                            .replace(Regex("\\n+"), "\n")
                        sb.append(cleaned.trim())
                        break
                    }
                    entry = zip.nextEntry
                }
            }
        }
        return sb.toString().trim()
    }

    private fun extractXlsxText(uri: Uri): String {
        val sharedStrings = mutableListOf<String>()
        val sheetXmls = mutableListOf<String>()
        appContext.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name.lowercase()
                    if (name == "xl/sharedstrings.xml") {
                        val xml = zip.readBytes().toString(StandardCharsets.UTF_8)
                        Regex("<si>(.*?)</si>", RegexOption.DOT_MATCHES_ALL).findAll(xml).forEach { match ->
                            val cellText = match.groupValues[1]
                                .replace(Regex("<[^>]+>"), "")
                                .trim()
                            sharedStrings.add(cellText)
                        }
                    } else if (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml")) {
                        sheetXmls.add(zip.readBytes().toString(StandardCharsets.UTF_8))
                    }
                    entry = zip.nextEntry
                }
            }
        }

        val out = StringBuilder()
        sheetXmls.forEach { xml ->
            Regex("<row[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL).findAll(xml).forEach { rowMatch ->
                val cells = mutableListOf<String>()
                Regex("<c([^>]*)>(.*?)</c>", RegexOption.DOT_MATCHES_ALL).findAll(rowMatch.groupValues[1]).forEach { cellMatch ->
                    val attrs = cellMatch.groupValues[1]
                    val body = cellMatch.groupValues[2]
                    val valueMatch = Regex("<v>(.*?)</v>").find(body)
                    val inlineMatch = Regex("<is>.*?<t[^>]*>(.*?)</t>.*?</is>", RegexOption.DOT_MATCHES_ALL).find(body)
                    val textVal = when {
                        inlineMatch != null -> inlineMatch.groupValues[1]
                        attrs.contains("t=\"s\"") && valueMatch != null -> {
                            val idx = valueMatch.groupValues[1].toIntOrNull()
                            if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                        }
                        valueMatch != null -> valueMatch.groupValues[1]
                        else -> body.replace(Regex("<[^>]+>"), " ").trim()
                    }
                    if (textVal.isNotBlank()) cells.add(textVal.trim())
                }
                if (cells.isNotEmpty()) {
                    out.appendLine(cells.joinToString(" | "))
                }
            }
        }
        return out.toString().trim()
    }
}
