package ru.mikkikss.myschool.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ParsedScheduleResult(
    val dateIso: String,
    val lessons: List<CustomLesson>,
)

object PhotoScheduleParser {
    private val gson = Gson()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val aiClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    val DEFAULT_BELL_SLOTS: Map<Int, Pair<String, String>> = mapOf(
        0 to ("07:55" to "08:10"),
        1 to ("08:15" to "08:55"),
        2 to ("09:05" to "09:45"),
        3 to ("10:00" to "10:40"),
        4 to ("10:55" to "11:35"),
        5 to ("11:45" to "12:25"),
        6 to ("12:35" to "13:15"),
        7 to ("13:40" to "14:20"),
        8 to ("14:35" to "15:15"),
        9 to ("15:20" to "16:00"),
        10 to ("16:05" to "16:45"),
        11 to ("16:50" to "17:30"),
    )

    private val ABBREVIATIONS: List<Pair<String, String>> = listOf(
        "рус.яз" to "Русский язык",
        "рус яз" to "Русский язык",
        "род.яз" to "Родной язык",
        "род яз" to "Родной язык",
        "ин.яз" to "Иностранный язык",
        "ин яз" to "Иностранный язык",
        "англ.яз" to "Английский язык",
        "англ" to "Английский язык",
        "физ-ра" to "Физкультура",
        "физра" to "Физкультура",
        "литер" to "Литература",
        "матем" to "Математика",
        "обществ" to "Обществознание",
        "истор" to "История",
        "географ" to "География",
        "биолог" to "Биология",
        "инфор" to "Информатика",
        "ин./инф" to "Ин.яз / Информатика",
        "вист" to "Вероятность и статистика",
        "разговоры о важном" to "Разговоры о важном",
    )

    fun expandAbbreviation(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val lower = trimmed.lowercase(Locale.ROOT)
        for ((shortKey, full) in ABBREVIATIONS) {
            if (lower == shortKey || lower == "$shortKey.") return full
        }
        return trimmed
    }

    suspend fun saveCompressedPhoto(context: Context, uri: Uri, destFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val inputBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Не удалось прочитать изображение")
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size, bounds)
                val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sample = 1
                while (maxSide / sample > 2000) sample *= 2

                val decoded = BitmapFactory.decodeByteArray(
                    inputBytes,
                    0,
                    inputBytes.size,
                    BitmapFactory.Options().apply { inSampleSize = sample }
                ) ?: error("Неподдерживаемый формат фото")

                val scaled = if (maxOf(decoded.width, decoded.height) > 1600) {
                    val ratio = 1600f / maxOf(decoded.width, decoded.height)
                    val w = (decoded.width * ratio).toInt().coerceAtLeast(1)
                    val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(decoded, w, h, true).also {
                        if (it != decoded) decoded.recycle()
                    }
                } else decoded

                destFile.parentFile?.mkdirs()
                FileOutputStream(destFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
                }
                scaled.recycle()
                destFile
            }
        }

    /**
     * AI vision recognition for Russian school schedule photos (Excel tables, boards, chats).
     * Automatically detects Gemini (`AIza...`), OpenRouter (`sk-or-...`), Groq (`gsk_...`), or custom OpenAI-compatible endpoints.
     */
    suspend fun parseFromPhotoWithAi(
        photoFile: File,
        className: String,
        fallbackDateIso: String,
        apiKey: String,
        customBaseUrl: String = "",
        customModel: String = "",
    ): Result<ParsedScheduleResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) error("Добавь API-ключ для распознавания по фото")
            if (!photoFile.exists()) error("Файл фото не найден")

            val b64 = Base64.encodeToString(photoFile.readBytes(), Base64.NO_WRAP)
            val targetClass = className.trim().ifBlank { "9А" }
            val prompt = """
                На фото — таблица или список школьного расписания уроков.
                1. Определи дату расписания (если указана на фото, например "14.12.2026" -> "2026-12-14"; иначе верни "$fallbackDateIso").
                2. Найди столбец с временем уроков и столбец именно для класса "$targetClass" (учитывай регистр букв: 9а = 9А, латинская A = кириллическая А).
                3. Выпиши ВСЕ непустые уроки этого класса по порядку (включая 0-й урок "Разговоры о важном", если он есть для этого класса). Пустые окна пропускай.
                4. Расшифровывай понятные сокращения (Рус.яз -> Русский язык, Физ-ра -> Физкультура, Литер -> Литература, Ин.яз -> Английский язык, Обществ -> Обществознание, ВиСТ -> Вероятность и статистика, Истор -> История, Географ -> География, Биолог -> Биология, Инфор -> Информатика, Матем -> Математика). Непонятные аббревиатуры (например УК ИГ) оставь как на фото.
                5. Если рядом с предметом указан кабинет — запиши его в поле "room" (без слова "каб."). Если там "X" или прочерк — оставь "".
                6. Время верни в формате "HH:MM" (например "09:05", "09:45").

                Верни СТРОГО валидный JSON без пояснений и без markdown:
                {"date":"YYYY-MM-DD","lessons":[{"number":0,"start":"07:55","end":"08:10","subject":"Разговоры о важном","room":""}]}
            """.trimIndent()

            val rawJson = if (cleanKey.startsWith("AIza") && customBaseUrl.isBlank()) {
                callGeminiVision(cleanKey, customModel.ifBlank { "gemini-2.5-flash" }, prompt, b64)
            } else {
                val (url, defaultModel) = when {
                    customBaseUrl.isNotBlank() -> {
                        val trimmed = customBaseUrl.trimEnd('/')
                        val full = if (trimmed.endsWith("/chat/completions")) trimmed else "$trimmed/chat/completions"
                        full to "gpt-4o-mini"
                    }
                    cleanKey.startsWith("sk-or-") -> "https://openrouter.ai/api/v1/chat/completions" to "google/gemini-2.5-flash"
                    cleanKey.startsWith("gsk_") -> "https://api.groq.com/openai/v1/chat/completions" to "meta-llama/llama-4-scout-17b-16e-instruct"
                    else -> "https://api.openai.com/v1/chat/completions" to "gpt-4o-mini"
                }
                callOpenAiCompatibleVision(url, cleanKey, customModel.ifBlank { defaultModel }, prompt, b64)
            }

            parseAiJsonPayload(rawJson, fallbackDateIso)
        }
    }

    private fun callGeminiVision(apiKey: String, model: String, prompt: String, base64Jpeg: String): String {
        val bodyObj = JsonObject().apply {
            add("contents", JsonArray().apply {
                add(JsonObject().apply {
                    add("parts", JsonArray().apply {
                        add(JsonObject().apply { addProperty("text", prompt) })
                        add(JsonObject().apply {
                            add("inlineData", JsonObject().apply {
                                addProperty("mimeType", "image/jpeg")
                                addProperty("data", base64Jpeg)
                            })
                        })
                    })
                })
            })
            add("generationConfig", JsonObject().apply {
                addProperty("temperature", 0.1)
                addProperty("responseMimeType", "application/json")
            })
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .post(gson.toJson(bodyObj).toRequestBody(jsonMediaType))
            .build()

        aiClient.newCall(req).execute().use { resp ->
            val str = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching {
                    gson.fromJson(str, JsonObject::class.java)?.getAsJsonObject("error")?.get("message")?.asString
                }.getOrNull() ?: "HTTP ${resp.code}"
                error("Ошибка Gemini API: $msg")
            }
            val root = gson.fromJson(str, JsonObject::class.java)
            return root
                ?.getAsJsonArray("candidates")?.firstOrNull()?.asJsonObject
                ?.getAsJsonObject("content")
                ?.getAsJsonArray("parts")?.firstOrNull()?.asJsonObject
                ?.get("text")?.asString
                ?: error("Пустой ответ от ИИ")
        }
    }

    private fun callOpenAiCompatibleVision(
        url: String,
        apiKey: String,
        model: String,
        prompt: String,
        base64Jpeg: String,
    ): String {
        val bodyObj = JsonObject().apply {
            addProperty("model", model)
            addProperty("temperature", 0.1)
            add("messages", JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("role", "user")
                    add("content", JsonArray().apply {
                        add(JsonObject().apply {
                            addProperty("type", "text")
                            addProperty("text", prompt)
                        })
                        add(JsonObject().apply {
                            addProperty("type", "image_url")
                            add("image_url", JsonObject().apply {
                                addProperty("url", "data:image/jpeg;base64,$base64Jpeg")
                            })
                        })
                    })
                })
            })
        }

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .header("HTTP-Referer", "https://github.com/mikkikss/MySchool")
            .header("X-Title", "MySchool M3")
            .post(gson.toJson(bodyObj).toRequestBody(jsonMediaType))
            .build()

        aiClient.newCall(req).execute().use { resp ->
            val str = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching {
                    gson.fromJson(str, JsonObject::class.java)?.getAsJsonObject("error")?.get("message")?.asString
                }.getOrNull() ?: "HTTP ${resp.code}"
                error("Ошибка ИИ API: $msg")
            }
            val root = gson.fromJson(str, JsonObject::class.java)
            return root
                ?.getAsJsonArray("choices")?.firstOrNull()?.asJsonObject
                ?.getAsJsonObject("message")
                ?.get("content")?.asString
                ?: error("Пустой ответ от ИИ")
        }
    }

    internal fun parseAiJsonPayload(rawText: String, fallbackDateIso: String): ParsedScheduleResult {
        val cleaned = rawText.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```").trim()
        val startIdx = cleaned.indexOf('{')
        val endIdx = cleaned.lastIndexOf('}')
        if (startIdx < 0 || endIdx <= startIdx) error("ИИ вернул неожиданный формат ответа")
        val jsonStr = cleaned.substring(startIdx, endIdx + 1)
        val obj = gson.fromJson(jsonStr, JsonObject::class.java)
            ?: error("Не удалось разобрать JSON ответа")

        val rawDate = obj.get("date")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
        val dateIso = if (DateUtils.parseIsoDate(rawDate) != null) rawDate else fallbackDateIso

        val arr = obj.getAsJsonArray("lessons") ?: JsonArray()
        val lessons = arr.mapIndexedNotNull { idx, el ->
            if (!el.isJsonObject) return@mapIndexedNotNull null
            val o = el.asJsonObject
            val subject = expandAbbreviation(o.get("subject")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty())
            if (subject.isBlank()) return@mapIndexedNotNull null
            val number = o.get("number")?.takeIf { it.isJsonPrimitive }?.asInt ?: (idx + 1)
            val slot = DEFAULT_BELL_SLOTS[number]
            val start = normalizeTime(o.get("start")?.takeIf { it.isJsonPrimitive }?.asString) ?: slot?.first.orEmpty()
            val end = normalizeTime(o.get("end")?.takeIf { it.isJsonPrimitive }?.asString) ?: slot?.second.orEmpty()
            val room = o.get("room")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
                .let { if (it.equals("x", true) || it.equals("х", true) || it == "-") "" else it }
            CustomLesson(number = number, startTime = start, endTime = end, subject = subject, room = room)
        }.sortedBy { it.number }

        if (lessons.isEmpty()) error("Не удалось найти уроки для этого класса на фото")
        return ParsedScheduleResult(dateIso = dateIso, lessons = lessons)
    }

    /**
     * Fast 100% offline parser for schedules pasted from class chats (Telegram/VK/WhatsApp).
     * Supports formats like:
     *   "14.12.2026"
     *   "2. УК ИГ 174"
     *   "3) Физика каб. 318"
     *   "10:55-11:35 Рус.яз (326)"
     */
    fun parseFromText(rawText: String, fallbackDateIso: String): ParsedScheduleResult {
        var detectedDate = fallbackDateIso
        val dateRegex = Regex("""(\d{1,2})\.(\d{1,2})(?:\.(\d{2,4}))?""")
        val timeRangeRegex = Regex("""(\d{1,2})[:.](\d{2})\s*[-–—]\s*(\d{1,2})[:.](\d{2})""")
        val numPrefixRegex = Regex("""^\s*(\d{1,2})\s*[.):\-–—]\s*(.+)$""")
        val roomSuffixRegex = Regex("""(?:каб\.?\s*|[\(\[]\s*)([0-9]{2,4}[а-яА-Яa-zA-Z]?(?:[,/][0-9а-яА-Я]+)*)(?:\s*[\)\]])?\s*$""", RegexOption.IGNORE_CASE)
        val trailingRoomRegex = Regex("""^(.*\D)\s+(\d{2,4}[а-яА-Я]?)\s*$""")

        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val lessons = mutableListOf<CustomLesson>()
        var autoNum = 1

        for (line in lines) {
            // Skip header lines containing date like "Расписание на 14.12.2026"
            val dm = dateRegex.find(line)
            if (dm != null && (line.lowercase(Locale.ROOT).contains("расписан") || line.length <= 22) && !timeRangeRegex.containsMatchIn(line)) {
                val day = dm.groupValues[1].toIntOrNull()
                val month = dm.groupValues[2].toIntOrNull()
                val yearRaw = dm.groupValues[3].toIntOrNull()
                val year = when {
                    yearRaw == null -> DateUtils.today().year
                    yearRaw < 100 -> 2000 + yearRaw
                    else -> yearRaw
                }
                if (day != null && month != null && day in 1..31 && month in 1..12) {
                    runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let {
                        detectedDate = DateUtils.formatIso(it)
                    }
                }
                continue
            }

            var work = line
            var num: Int? = null
            var startTime = ""
            var endTime = ""

            val tm = timeRangeRegex.find(work)
            if (tm != null) {
                startTime = "${tm.groupValues[1].padStart(2, '0')}:${tm.groupValues[2]}"
                endTime = "${tm.groupValues[3].padStart(2, '0')}:${tm.groupValues[4]}"
                work = work.removeRange(tm.range).trim()
            }

            val nm = numPrefixRegex.find(work)
            if (nm != null) {
                num = nm.groupValues[1].toIntOrNull()
                work = nm.groupValues[2].trim()
            }

            var room = ""
            val rm = roomSuffixRegex.find(work)
            if (rm != null) {
                room = rm.groupValues[1].trim()
                work = work.removeRange(rm.range).trim()
            } else {
                val tr = trailingRoomRegex.find(work)
                if (tr != null) {
                    work = tr.groupValues[1].trim()
                    room = tr.groupValues[2].trim()
                }
            }

            val cleanSubject = expandAbbreviation(work.trim('-', '–', '—', ',', ';', ' '))
            if (cleanSubject.isBlank() || cleanSubject.equals("нет", true) || cleanSubject == "-") {
                if (num != null) autoNum = num + 1
                continue
            }

            val finalNum = num ?: autoNum
            autoNum = finalNum + 1
            val slot = DEFAULT_BELL_SLOTS[finalNum]
            if (startTime.isBlank()) startTime = slot?.first.orEmpty()
            if (endTime.isBlank()) endTime = slot?.second.orEmpty()

            lessons += CustomLesson(
                number = finalNum,
                startTime = startTime,
                endTime = endTime,
                subject = cleanSubject,
                room = room,
            )
        }

        return ParsedScheduleResult(dateIso = detectedDate, lessons = lessons.sortedBy { it.number })
    }

    private fun normalizeTime(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val m = Regex("""(\d{1,2})[:.](\d{2})""").find(raw) ?: return null
        return "${m.groupValues[1].padStart(2, '0')}:${m.groupValues[2]}"
    }

    /**
     * Fuzzy-matches a custom photo-schedule lesson with the closest electronic diary event
     * so homework and marks from the diary automatically show up on the photo schedule!
     */
    fun matchDiaryEvent(lesson: CustomLesson, dayEvents: List<ScheduleEvent>): ScheduleEvent? {
        val target = normalizeSubjectKey(lesson.subject)
        if (target.length < 2) return null
        return dayEvents.firstOrNull { ev ->
            val evKey = normalizeSubjectKey(ev.subjectName ?: ev.title ?: "")
            evKey.isNotBlank() && (evKey == target || evKey.contains(target) || target.contains(evKey))
        }
    }

    private fun normalizeSubjectKey(name: String): String {
        val l = name.lowercase(Locale.ROOT).trim()
        return when {
            l.contains("англ") || l.contains("иностр") || l.contains("ин.яз") -> "иностранный"
            l.contains("рус") -> "русский"
            l.contains("родн") || l.contains("татар") || l.contains("государств") -> "родной"
            l.contains("литер") -> "литература"
            l.contains("физ-р") || l.contains("физк") -> "физкультура"
            l.contains("физик") -> "физика"
            l.contains("алгеб") -> "алгебра"
            l.contains("геомет") -> "геометрия"
            l.contains("вероят") || l.contains("вист") -> "вероятность"
            l.contains("информ") -> "информатика"
            l.contains("хим") -> "химия"
            l.contains("биолог") -> "биология"
            l.contains("истор") -> "история"
            l.contains("обществ") -> "обществознание"
            l.contains("географ") -> "география"
            l.contains("обзр") || l.contains("безопасн") -> "обзр"
            l.contains("труд") || l.contains("технолог") -> "труд"
            else -> l.replace(Regex("[^а-яa-z0-9]"), "").take(8)
        }
    }
}
