package ru.mikkikss.myschool.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ParsedScheduleResult(
    val dateIso: String,
    val lessons: List<CustomLesson>,
)

data class AiModelInfo(
    val id: String,
    val displayName: String,
    val supportsVision: Boolean,
    val isFree: Boolean = false,
)

data class AiResolvedEndpoint(
    val providerName: String,
    val isGeminiNative: Boolean,
    val baseUrl: String,
    val defaultModel: String,
)

data class AiModelsDiscoveryResult(
    val endpoint: AiResolvedEndpoint,
    val models: List<AiModelInfo>,
    val latencyMs: Long,
)

data class AiModelTestResult(
    val modelId: String,
    val ok: Boolean,
    val supportsVision: Boolean,
    val latencyMs: Long,
    val message: String,
)

object PhotoScheduleParser {
    private val gson = Gson()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val fastClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val visionClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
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
        "род.лит" to "Родная литература",
        "род лит" to "Родная литература",
        "ин.яз" to "Английский язык",
        "ин яз" to "Английский язык",
        "англ.яз" to "Английский язык",
        "англ" to "Английский язык",
        "физ-ра" to "Физкультура",
        "физра" to "Физкультура",
        "литер" to "Литература",
        "матем" to "Математика",
        "геометр" to "Геометрия",
        "гемотер" to "Геометрия",
        "обществ" to "Обществознание",
        "истор" to "История",
        "географ" to "География",
        "биолог" to "Биология",
        "инфор" to "Информатика",
        "информ" to "Информатика",
        "ин./инф" to "Ин.яз / Информатика",
        "ин/инф" to "Ин.яз / Информатика",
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
        return trimmed.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.forLanguageTag("ru")) else ch.toString()
        }
    }

    fun normalizeRoom(raw: String?): String {
        val t = raw?.trim().orEmpty()
        if (t.isBlank() || t == "-" || t == "—" || t.equals("x", true) || t.equals("х", true)) return ""
        val clean = t.removePrefix("каб.").removePrefix("каб").trim()
        return when (clean.lowercase(Locale.ROOT)) {
            "с", "c", "с/з", "сз", "c/з", "спорт", "зал", "спортзал", "спорт.зал" -> "Спортзал"
            "биб", "библ", "библиотека" -> "Библиотека"
            else -> clean
        }
    }

    fun formatRoomLabel(room: String): String {
        val r = room.trim()
        if (r.isBlank()) return ""
        return if (r.any { it.isDigit() }) "каб. $r" else r
    }

    /**
     * Auto-detects provider, normalized base URL, protocol (Gemini native vs OpenAI-compatible),
     * and recommended default vision model from the user's API key and optional custom base URL.
     */
    fun resolveEndpoint(apiKey: String, customBaseUrl: String = ""): AiResolvedEndpoint {
        val key = apiKey.trim()
        var url = customBaseUrl.trim()

        if (url.isNotBlank()) {
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                url = "https://$url"
            }
            url = url
                .trimEnd('/')
                .removeSuffix("/chat/completions")
                .removeSuffix("/models")
                .trimEnd('/')

            val lower = url.lowercase(Locale.ROOT)
            val isGeminiNative = lower.contains("generativelanguage.googleapis.com") && !lower.contains("/openai")
            val finalBase = if (isGeminiNative) {
                if (lower.endsWith("/v1beta") || lower.endsWith("/v1")) url else "$url/v1beta"
            } else {
                url
            }
            val provider = when {
                lower.contains("openrouter.ai") -> "OpenRouter"
                lower.contains("generativelanguage.googleapis.com") -> "Google Gemini"
                lower.contains("api.groq.com") -> "Groq"
                lower.contains("api.openai.com") -> "OpenAI"
                lower.contains("proxyapi.ru") -> "ProxyAPI"
                lower.contains("vsegpt.ru") -> "VseGPT"
                lower.contains("mistral.ai") -> "Mistral"
                lower.contains("deepseek.com") -> "DeepSeek"
                else -> runCatching { java.net.URI(finalBase).host ?: "Свой сервер" }.getOrDefault("Свой сервер")
            }
            val defaultModel = when (provider) {
                "Google Gemini" -> "gemini-2.5-flash"
                "OpenRouter" -> "google/gemini-2.5-flash"
                "Groq" -> "meta-llama/llama-4-scout-17b-16e-instruct"
                "Mistral" -> "pixtral-12b-2409"
                else -> "gpt-4o-mini"
            }
            return AiResolvedEndpoint(provider, isGeminiNative, finalBase, defaultModel)
        }

        return when {
            key.startsWith("AIza") -> AiResolvedEndpoint(
                providerName = "Google Gemini",
                isGeminiNative = true,
                baseUrl = "https://generativelanguage.googleapis.com/v1beta",
                defaultModel = "gemini-2.5-flash",
            )
            key.startsWith("sk-or-") -> AiResolvedEndpoint(
                providerName = "OpenRouter",
                isGeminiNative = false,
                baseUrl = "https://openrouter.ai/api/v1",
                defaultModel = "google/gemini-2.5-flash",
            )
            key.startsWith("gsk_") -> AiResolvedEndpoint(
                providerName = "Groq",
                isGeminiNative = false,
                baseUrl = "https://api.groq.com/openai/v1",
                defaultModel = "meta-llama/llama-4-scout-17b-16e-instruct",
            )
            else -> AiResolvedEndpoint(
                providerName = "OpenAI",
                isGeminiNative = false,
                baseUrl = "https://api.openai.com/v1",
                defaultModel = "gpt-4o-mini",
            )
        }
    }

    /**
     * Queries the provider's `/models` endpoint to discover every model available to this token/URL,
     * tagging vision-capable and free models automatically.
     */
    suspend fun fetchAvailableModels(
        apiKey: String,
        customBaseUrl: String = "",
    ): Result<AiModelsDiscoveryResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank() && customBaseUrl.isBlank()) {
                error("Введи API-ключ или ссылку на сервер")
            }
            val ep = resolveEndpoint(cleanKey, customBaseUrl)
            val t0 = System.currentTimeMillis()

            val models = if (ep.isGeminiNative) {
                fetchGeminiModels(ep.baseUrl, cleanKey)
            } else {
                fetchOpenAiModels(ep.baseUrl, cleanKey)
            }

            val elapsed = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
            val sorted = models
                .distinctBy { it.id }
                .sortedWith(
                    compareByDescending<AiModelInfo> { it.supportsVision }
                        .thenByDescending { it.isFree }
                        .thenBy { it.id.contains("lite", ignoreCase = true) }
                        .thenBy { it.id }
                )
            if (sorted.isEmpty()) error("Сервер ответил, но список моделей пуст")
            AiModelsDiscoveryResult(endpoint = ep, models = sorted, latencyMs = elapsed)
        }.recoverCatching { e ->
            throw Exception(friendlyNetworkError(e))
        }
    }

    private fun fetchGeminiModels(baseUrl: String, apiKey: String): List<AiModelInfo> {
        val url = "${baseUrl.trimEnd('/')}/models?key=$apiKey&pageSize=100"
        val req = Request.Builder().url(url).get().build()
        fastClient.newCall(req).execute().use { resp ->
            val str = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw Exception(extractHttpError(resp.code, str))
            val obj = gson.fromJson(str, JsonObject::class.java)
            val arr = obj?.getAsJsonArray("models") ?: JsonArray()
            return arr.mapNotNull { el ->
                if (!el.isJsonObject) return@mapNotNull null
                val m = el.asJsonObject
                val methods = m.getAsJsonArray("supportedGenerationMethods")
                    ?.mapNotNull { it.takeIf { p -> p.isJsonPrimitive }?.asString }
                    .orEmpty()
                if (methods.isNotEmpty() && "generateContent" !in methods) return@mapNotNull null
                val id = m.get("name")?.asString?.removePrefix("models/")?.trim().orEmpty()
                if (id.isBlank() || id.contains("embedding", true) || id.contains("aqa", true)) return@mapNotNull null
                val display = m.get("displayName")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty().ifBlank { id }
                AiModelInfo(
                    id = id,
                    displayName = display,
                    supportsVision = isLikelyVisionModel(id),
                    isFree = id.contains("flash", true),
                )
            }
        }
    }

    private fun fetchOpenAiModels(baseUrl: String, apiKey: String): List<AiModelInfo> {
        val url = "${baseUrl.trimEnd('/')}/models"
        val rb = Request.Builder().url(url).get()
            .header("HTTP-Referer", "https://github.com/mikkikss/MySchool")
            .header("X-Title", "MySchool M3")
        if (apiKey.isNotBlank()) rb.header("Authorization", "Bearer $apiKey")

        fastClient.newCall(rb.build()).execute().use { resp ->
            val str = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw Exception(extractHttpError(resp.code, str))
            val root = gson.fromJson(str, com.google.gson.JsonElement::class.java)
            val arr = when {
                root == null || root.isJsonNull -> JsonArray()
                root.isJsonArray -> root.asJsonArray
                root.isJsonObject -> root.asJsonObject.getAsJsonArray("data")
                    ?: root.asJsonObject.getAsJsonArray("models")
                    ?: JsonArray()
                else -> JsonArray()
            }
            return arr.mapNotNull { el ->
                if (!el.isJsonObject) return@mapNotNull null
                val m = el.asJsonObject
                val id = m.get("id")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
                if (id.isBlank()) return@mapNotNull null
                val name = m.get("name")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty().ifBlank { id }

                // OpenRouter explicitly provides architecture.input_modalities
                val modalities = m.getAsJsonObject("architecture")
                    ?.getAsJsonArray("input_modalities")
                    ?.mapNotNull { it.takeIf { p -> p.isJsonPrimitive }?.asString?.lowercase(Locale.ROOT) }
                val vision = if (modalities != null && modalities.isNotEmpty()) {
                    "image" in modalities
                } else {
                    isLikelyVisionModel(id)
                }

                val promptPrice = m.getAsJsonObject("pricing")?.get("prompt")?.takeIf { it.isJsonPrimitive }?.asString
                val isFree = id.endsWith(":free", true) || promptPrice == "0" || promptPrice == "0.0"

                AiModelInfo(
                    id = id,
                    displayName = name,
                    supportsVision = vision,
                    isFree = isFree,
                )
            }
        }
    }

    /**
     * Live-tests a specific model with a tiny synthetic 16x16 JPEG image to prove
     * BOTH connectivity AND vision/photo recognition support right now.
     */
    suspend fun testModel(
        apiKey: String,
        customBaseUrl: String,
        modelId: String,
    ): AiModelTestResult = withContext(Dispatchers.IO) {
        val ep = resolveEndpoint(apiKey, customBaseUrl)
        val model = modelId.trim().ifBlank { ep.defaultModel }
        val t0 = System.currentTimeMillis()
        try {
            val tinyJpeg = buildTinyTestJpegBase64()
            val prompt = "Ответь ровно одним словом: OK"
            val answer = if (ep.isGeminiNative) {
                callGeminiVision(ep.baseUrl, apiKey.trim(), model, prompt, tinyJpeg, client = fastClient, jsonMode = false)
            } else {
                callOpenAiCompatibleVision("${ep.baseUrl}/chat/completions", apiKey.trim(), model, prompt, tinyJpeg, client = fastClient)
            }
            val ms = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
            AiModelTestResult(
                modelId = model,
                ok = answer.isNotBlank(),
                supportsVision = true,
                latencyMs = ms,
                message = "Работает с фото • ${ms} мс",
            )
        } catch (e: Exception) {
            val ms = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
            val msg = friendlyNetworkError(e)
            AiModelTestResult(
                modelId = model,
                ok = false,
                supportsVision = false,
                latencyMs = ms,
                message = msg,
            )
        }
    }

    private fun buildTinyTestJpegBase64(): String {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
        bmp.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    internal fun isLikelyVisionModel(id: String): Boolean {
        val l = id.lowercase(Locale.ROOT)
        if (l.contains("embed") || l.contains("whisper") || l.contains("tts") || l.contains("audio") || l.contains("moderation") || l.contains("imagen")) {
            return false
        }
        return listOf(
            "gemini", "gpt-4o", "gpt-4.1", "gpt-5", "o3", "o4",
            "claude-3", "claude-4", "claude-sonnet", "claude-opus", "claude-haiku",
            "llama-4", "vision", "-vl", "pixtral", "gemma-3", "grok-2-vision", "grok-4",
            "mistral-small-3", "nova-lite", "nova-pro", "internvl", "minicpm-v",
        ).any { l.contains(it) }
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
                while (maxSide / sample > 2600) sample *= 2

                val decodedRaw = BitmapFactory.decodeByteArray(
                    inputBytes,
                    0,
                    inputBytes.size,
                    BitmapFactory.Options().apply { inSampleSize = sample }
                ) ?: error("Неподдерживаемый формат фото")

                // Apply EXIF rotation so photos taken with a phone camera are never saved sideways
                val exifDeg = runCatching {
                    when (ExifInterface(ByteArrayInputStream(inputBytes)).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                }.getOrDefault(0f)

                val decoded = if (exifDeg != 0f) {
                    val m = Matrix().apply { postRotate(exifDeg) }
                    Bitmap.createBitmap(decodedRaw, 0, 0, decodedRaw.width, decodedRaw.height, m, true).also {
                        if (it !== decodedRaw && !decodedRaw.isRecycled) decodedRaw.recycle()
                    }
                } else decodedRaw

                val scaled = try {
                    if (maxOf(decoded.width, decoded.height) > 2200) {
                        val ratio = 2200f / maxOf(decoded.width, decoded.height)
                        val w = (decoded.width * ratio).toInt().coerceAtLeast(1)
                        val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
                        Bitmap.createScaledBitmap(decoded, w, h, true).also {
                            if (it !== decoded && !decoded.isRecycled) decoded.recycle()
                        }
                    } else decoded
                } catch (t: Throwable) {
                    if (!decoded.isRecycled) decoded.recycle()
                    throw t
                }

                try {
                    destFile.parentFile?.mkdirs()
                    FileOutputStream(destFile).use { out ->
                        scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    }
                } finally {
                    if (!scaled.isRecycled) scaled.recycle()
                }
                destFile
            }
        }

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
            if (cleanKey.isBlank() && customBaseUrl.isBlank()) {
                error("Настрой API-ключ и модель в Настройки → ИИ")
            }
            if (!photoFile.exists()) error("Файл фото не найден")

            val ep = resolveEndpoint(cleanKey, customBaseUrl)
            val model = customModel.trim().ifBlank { ep.defaultModel }
            val b64 = Base64.encodeToString(photoFile.readBytes(), Base64.NO_WRAP)
            val targetClass = className.trim().ifBlank { "9А" }

            val prompt = """
                На фото — таблица Excel или список школьного расписания уроков. Читай ячейки МАКСИМАЛЬНО ВНИМАТЕЛЬНО: не пропускай длинные объединённые полосы на всю параллель, не путай соседние столбцы и не сдвигай строки!

                Пошаговый алгоритм:
                1. Найди дату расписания (например "Расписание на 16.12.2026" -> "2026-12-16"; если даты нет, верни "$fallbackDateIso").
                2. В таблице несколько блоков по параллелям (5-6, 7-8, 9-11 классы). Найди блок и заголовок столбца ИМЕННО для класса "$targetClass" (9а = 9А, кириллица и латиница А/A, Б/B, В/V эквивалентны).
                3. КРИТИЧЕСКИ ВАЖНО — сначала найди ВСЕ ОБЪЕДИНЁННЫЕ ЯЧЕЙКИ (merged cells) в этом блоке параллели и запиши их в "merged_spans":
                   - Часто в расписании одна широкая залитая цветом полоса (обычно голубая, серая или розовая БЕЗ вертикальных границ между классами!) объединяет сразу несколько классов (например 9А–9И, 10А–10Б, 11А–11Б, 7А–7В) и/или несколько уроков подряд по вертикали (например строки 1 и 2).
                   - Текст такой объединённой ячейки ВЫРОВНЕН ПО ЦЕНТРУ полосы (например, текст "Род.яз 247,248,103,315,218,биб,331" или "Пробный ОГЭ математика 316, 318, 340, 315, 1к" визуально стоит под столбцом 9В, а прямо под 9А просто сплошная голубая заливка БЕЗ вертикальной разделительной линии!).
                   - Если цветная полоса БЕЗ вертикальной границы проходит через столбец "$targetClass", она ОБЯЗАТЕЛЬНО относится к классу "$targetClass"! Укажи "covers_target": true и перечисли ВСЕ номера уроков в "rows" (например [5] для Род.яз или [1, 2] для Пробного ОГЭ на 2 урока).
                   - В объединённых ячейках кабинеты обычно написаны сразу после названия предмета — отдели название в "subject" (например "Родной язык", "Пробный ОГЭ математика"), а кабинеты в "room" (например "247,248,103,315,218,биб,331").
                4. Для обычных (не объединённых) строк: у каждого класса ровно ДВЕ подколонки: левая — предмет, правая — кабинет. НЕ бери обычные отдельные уроки из соседнего столбца другого класса (если между классами есть вертикальная граница — это другой класс!).
                5. Теперь пройди СТРОГО ПО НОМЕРАМ СТРОК (0, 1, 2, 3, 4, 5, 6, 7...) слева из столбца "Время", сверяя номер урока слева и справа:
                   - Если строка покрыта объединённой ячейкой из "merged_spans" с "covers_target": true — ОБЯЗАТЕЛЬНО вставь этот урок в КАЖДУЮ покрытую строку (например, если Пробный ОГЭ занимает строки 1 и 2, вставь его и в number=1, и в number=2 со временем каждой строки!).
                   - Если в строке для класса "$targetClass" ячейка действительно ПУСТАЯ (белая, с обычной сеткой, без текста и не входит в объединённую полосу) — запиши её с пустым "subject": "" и НЕ сдвигай следующие уроки вверх!
                   - Остановись после последнего заполненного урока этого класса.
                6. Расшифровка предметов:
                   - Рус.яз -> Русский язык, Род.яз -> Родной язык, Род.лит -> Родная литература, Физ-ра -> Физкультура, Литер -> Литература, Ин.яз -> Английский язык, Ин./Инф -> Ин.яз / Информатика, Обществ -> Обществознание, ВиСТ -> Вероятность и статистика, Истор -> История, Географ -> География, Биолог -> Биология, Инфор -> Информатика, Матем -> Математика, Геометр -> Геометрия.
                   - Спецкурсы, экзамены и аббревиатуры ("Пробный ОГЭ математика", "Пробный ЕГЭ русский язык", "УК ИГ", "УК ОШ", "УК ЗОЖ", "ОБЗР") оставляй точно как на фото.
                7. Расшифровка кабинета:
                   - Буква "С" (русская С или латинская C) = "Спортзал"!
                   - "биб" (как единственный кабинет) = "Библиотека".
                   - "X" / "Х" / "-" / пусто = "" (пустая строка).
                   - Числа и списки кабинетов ("174", "327,331", "247,248,103,315,218,биб,331") оставляй без слова "каб.".
                8. Время бери из столбца "Время" этой же строки в формате "HH:MM" (заменяй точки на двоеточие: "08.00-08.40" -> "08:00", "08:40").

                Верни СТРОГО валидный JSON без пояснений и без markdown:
                {"date":"YYYY-MM-DD","class_found":"$targetClass","merged_spans":[{"rows":[1,2],"classes":"9А-9И","covers_target":true,"subject":"Пробный ОГЭ математика","room":"316, 318, 340, 315, 1к"}],"lessons":[{"number":1,"start":"08:00","end":"08:40","subject":"Пробный ОГЭ математика","room":"316, 318, 340, 315, 1к"},{"number":2,"start":"08:50","end":"09:30","subject":"Пробный ОГЭ математика","room":"316, 318, 340, 315, 1к"},{"number":3,"start":"09:45","end":"10:25","subject":"Русский язык","room":"326"}]}
            """.trimIndent()

            val rawJson = if (ep.isGeminiNative) {
                callGeminiVision(ep.baseUrl, cleanKey, model, prompt, b64, client = visionClient, jsonMode = true)
            } else {
                callOpenAiCompatibleVision("${ep.baseUrl}/chat/completions", cleanKey, model, prompt, b64, client = visionClient)
            }

            parseAiJsonPayload(rawJson, fallbackDateIso)
        }.recoverCatching { e ->
            throw Exception(friendlyNetworkError(e))
        }
    }

    private fun callGeminiVision(
        baseUrl: String,
        apiKey: String,
        model: String,
        prompt: String,
        base64Jpeg: String,
        client: OkHttpClient,
        jsonMode: Boolean,
    ): String {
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
                addProperty("temperature", 0.0)
                if (jsonMode) addProperty("responseMimeType", "application/json")
            })
        }

        val cleanModel = model.removePrefix("models/")
        val url = "${baseUrl.trimEnd('/')}/models/$cleanModel:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .post(gson.toJson(bodyObj).toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { resp ->
            val str = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw Exception(extractHttpError(resp.code, str))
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
        client: OkHttpClient,
    ): String {
        val bodyObj = JsonObject().apply {
            addProperty("model", model)
            addProperty("temperature", 0.0)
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

        val rb = Request.Builder()
            .url(url)
            .header("HTTP-Referer", "https://github.com/mikkikss/MySchool")
            .header("X-Title", "MySchool M3")
            .post(gson.toJson(bodyObj).toRequestBody(jsonMediaType))
        if (apiKey.isNotBlank()) rb.header("Authorization", "Bearer $apiKey")

        client.newCall(rb.build()).execute().use { resp ->
            val str = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw Exception(extractHttpError(resp.code, str))
            val root = gson.fromJson(str, JsonObject::class.java)
            val contentEl = root
                ?.getAsJsonArray("choices")?.firstOrNull()?.asJsonObject
                ?.getAsJsonObject("message")
                ?.get("content")
            return when {
                contentEl == null || contentEl.isJsonNull -> error("Пустой ответ от ИИ")
                contentEl.isJsonPrimitive -> contentEl.asString
                contentEl.isJsonArray -> contentEl.asJsonArray.mapNotNull {
                    it.takeIf { p -> p.isJsonObject }?.asJsonObject?.get("text")?.asString
                }.joinToString("\n")
                else -> error("Неподдерживаемый формат ответа ИИ")
            }
        }
    }

    private fun extractHttpError(code: Int, body: String): String {
        val serverMsg = runCatching {
            val o = gson.fromJson(body, JsonObject::class.java)
            val err = o?.get("error")
            when {
                err != null && err.isJsonObject -> err.asJsonObject.get("message")?.asString
                err != null && err.isJsonPrimitive -> err.asString
                else -> o?.get("message")?.asString
            }
        }.getOrNull()?.take(140)

        return when (code) {
            401, 403 -> "Неверный ключ или нет доступа (HTTP $code)" + if (!serverMsg.isNullOrBlank()) ": $serverMsg" else ""
            404 -> "Модель или ссылка не найдены (HTTP 404)" + if (!serverMsg.isNullOrBlank()) ": $serverMsg" else ""
            429 -> "Лимит запросов исчерпан (HTTP 429)" + if (!serverMsg.isNullOrBlank()) ": $serverMsg" else ""
            else -> "Ошибка сервера HTTP $code" + if (!serverMsg.isNullOrBlank()) ": $serverMsg" else ""
        }
    }

    private fun friendlyNetworkError(e: Throwable): String = when (e) {
        is SocketTimeoutException -> "Сервер не отвечает (таймаут). Если это Google Gemini в РФ — нужен VPN, OpenRouter или прокси-ссылка."
        is ConnectException -> "Не удалось подключиться к серверу. Проверь ссылку API или VPN."
        is UnknownHostException -> "Сервер не найден. Проверь интернет или правильность ссылки."
        else -> e.localizedMessage ?: "Неизвестная ошибка сети"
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
        val rowTimes = mutableMapOf<Int, Pair<String, String>>()
        val lessonsByNumber = linkedMapOf<Int, CustomLesson>()

        arr.forEachIndexed { idx, el ->
            if (!el.isJsonObject) return@forEachIndexed
            val o = el.asJsonObject
            val number = o.get("number")?.takeIf { it.isJsonPrimitive }?.asInt ?: (idx + 1)
            val slot = DEFAULT_BELL_SLOTS[number]
            val start = normalizeTime(o.get("start")?.takeIf { it.isJsonPrimitive }?.asString) ?: slot?.first.orEmpty()
            val end = normalizeTime(o.get("end")?.takeIf { it.isJsonPrimitive }?.asString) ?: slot?.second.orEmpty()
            if (start.isNotBlank() || end.isNotBlank()) {
                rowTimes[number] = start to end
            }

            val subjectRaw = o.get("subject")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
            if (subjectRaw.isBlank() || subjectRaw == "-" || subjectRaw == "—" || subjectRaw.equals("пусто", true) || subjectRaw.equals("нет", true)) {
                return@forEachIndexed
            }
            val roomRaw = o.get("room")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
            val (subject, room) = splitMergedSubjectAndRoom(subjectRaw, roomRaw)
            if (subject.isBlank()) return@forEachIndexed

            lessonsByNumber[number] = CustomLesson(
                number = number,
                startTime = start,
                endTime = end,
                subject = subject,
                room = room,
            )
        }

        // Backfill any covered merged_spans rows that the AI listed in merged_spans but accidentally left blank in lessons
        val spansArr = obj.getAsJsonArray("merged_spans")
        if (spansArr != null) {
            for (spanEl in spansArr) {
                if (!spanEl.isJsonObject) continue
                val so = spanEl.asJsonObject
                val covers = so.get("covers_target")?.takeIf { it.isJsonPrimitive }?.asBoolean == true
                if (!covers) continue
                val subjRaw = so.get("subject")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
                    .ifBlank { so.get("text")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty() }
                if (subjRaw.isBlank()) continue
                val rmRaw = so.get("room")?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()
                val (subject, room) = splitMergedSubjectAndRoom(subjRaw, rmRaw)
                if (subject.isBlank()) continue

                val rowsEl = so.getAsJsonArray("rows") ?: continue
                for (rEl in rowsEl) {
                    val rowNum = rEl.takeIf { it.isJsonPrimitive }?.asInt ?: continue
                    if (!lessonsByNumber.containsKey(rowNum)) {
                        val t = rowTimes[rowNum] ?: DEFAULT_BELL_SLOTS[rowNum]
                        lessonsByNumber[rowNum] = CustomLesson(
                            number = rowNum,
                            startTime = t?.first.orEmpty(),
                            endTime = t?.second.orEmpty(),
                            subject = subject,
                            room = room,
                        )
                    }
                }
            }
        }

        val lessons = lessonsByNumber.values.sortedBy { it.number }
        if (lessons.isEmpty()) error("Не удалось найти уроки для этого класса на фото")
        return ParsedScheduleResult(dateIso = dateIso, lessons = lessons)
    }

    internal fun splitMergedSubjectAndRoom(rawSubject: String, rawRoom: String): Pair<String, String> {
        val cleanSubj = rawSubject.trim()
        val cleanRoom = normalizeRoom(rawRoom)
        if (cleanRoom.isNotBlank()) {
            return expandAbbreviation(cleanSubj) to cleanRoom
        }
        // Detect trailing room list embedded inside merged Excel cells, e.g.
        // "Род.яз 247,248,103,315,218,биб,331", "Род.лит247,248,103", "Пробный ОГЭ математика 316, 318, 340, 315, 1к"
        val embeddedListRegex = Regex(
            """^(.*?\p{L}\.?)\s*(\d{2,3}[а-яА-Яa-zA-Z]?(?:\s*[,;/]\s*(?:\d{1,3}[а-яА-Яa-zA-Z]?|биб|библ|спортзал|с|c|1к|2к))+)\s*$""",
            RegexOption.IGNORE_CASE,
        )
        val listMatch = embeddedListRegex.find(cleanSubj)
        if (listMatch != null) {
            val s = expandAbbreviation(listMatch.groupValues[1].trim())
            val r = normalizeRoom(listMatch.groupValues[2].trim())
            if (s.isNotBlank()) return s to r
        }
        return expandAbbreviation(cleanSubj) to ""
    }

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
                room = normalizeRoom(room),
            )
        }

        return ParsedScheduleResult(dateIso = detectedDate, lessons = lessons.sortedBy { it.number })
    }

    private fun normalizeTime(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val m = Regex("""(\d{1,2})[:.](\d{2})""").find(raw) ?: return null
        return "${m.groupValues[1].padStart(2, '0')}:${m.groupValues[2]}"
    }

    fun subjectsMatch(nameA: String, nameB: String): Boolean {
        val keysA = normalizeSubjectKeys(nameA)
        val keysB = normalizeSubjectKeys(nameB)
        if (keysA.isEmpty() || keysB.isEmpty()) return false
        return keysA.any { a ->
            keysB.any { b -> a == b || (a.length >= 4 && b.length >= 4 && (a.contains(b) || b.contains(a))) }
        }
    }

    fun matchDiaryEvent(lesson: CustomLesson, dayEvents: List<ScheduleEvent>): ScheduleEvent? {
        val candidates = dayEvents.filter { ev ->
            subjectsMatch(lesson.subject, ev.subjectName ?: ev.title ?: "")
        }
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates.first()
        val lessonMin = timeToMinutes(lesson.startTime)
        return candidates.minByOrNull { ev ->
            val evMin = timeToMinutes(DateUtils.timeFromIso(ev.startAt))
            val timePenalty = if (lessonMin != null && evMin != null) kotlin.math.abs(lessonMin - evMin) else 999
            val markBonus = if (!ev.marks.isNullOrEmpty()) -15 else 0
            timePenalty + markBonus
        }
    }

    /**
     * Matches every photo-schedule lesson to its corresponding diary event (preferring unused events
     * closest in time, and merging marks if a single photo lesson corresponds to multiple same-subject
     * diary events on that day).
     */
    fun matchDayLessons(
        lessons: List<CustomLesson>,
        dayEvents: List<ScheduleEvent>,
    ): List<ScheduleEvent?> {
        val usedIndices = mutableSetOf<Int>()
        val matchedPerLesson = lessons.map { lesson ->
            val candidates = dayEvents.withIndex().filter { (_, ev) ->
                subjectsMatch(lesson.subject, ev.subjectName ?: ev.title ?: "")
            }
            if (candidates.isEmpty()) return@map null
            val pool = candidates.filter { it.index !in usedIndices }.ifEmpty { candidates }
            val lessonMin = timeToMinutes(lesson.startTime)
            val chosen = pool.minByOrNull { (_, ev) ->
                val evMin = timeToMinutes(DateUtils.timeFromIso(ev.startAt))
                if (lessonMin != null && evMin != null) kotlin.math.abs(lessonMin - evMin) else 999
            } ?: pool.first()
            usedIndices += chosen.index
            chosen.value
        }

        // If any leftover diary event has marks for a subject that appears once on the photo schedule,
        // fold those marks onto the matched event so no mark is hidden in photo mode.
        val unmatchedWithMarks = dayEvents.withIndex().filter { (idx, ev) ->
            idx !in usedIndices && !ev.marks.isNullOrEmpty()
        }
        if (unmatchedWithMarks.isEmpty()) return matchedPerLesson

        return matchedPerLesson.mapIndexed { idx, baseEv ->
            if (baseEv == null) return@mapIndexed null
            val lesson = lessons[idx]
            val extraMarks = unmatchedWithMarks
                .filter { (_, ev) -> subjectsMatch(lesson.subject, ev.subjectName ?: ev.title ?: "") }
                .flatMap { it.value.marks.orEmpty() }
            if (extraMarks.isEmpty()) baseEv
            else {
                val combined = (baseEv.marks.orEmpty() + extraMarks)
                    .distinctBy { "${it.id}_${it.value}_${it.weight}_${it.controlFormName}" }
                baseEv.copy(marks = combined)
            }
        }
    }

    private fun timeToMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    internal fun normalizeSubjectKeys(name: String): Set<String> {
        val raw = name.trim()
        if (raw.isBlank()) return emptySet()
        val parts = raw.split('/', '|', '+').map { it.trim() }.filter { it.isNotBlank() }
        val out = linkedSetOf<String>()
        for (part in parts) {
            val k = singleSubjectKey(part)
            if (k.length >= 2) out += k
        }
        return out
    }

    private fun singleSubjectKey(name: String): String {
        val l = name.lowercase(Locale.ROOT).trim()
        return when {
            l.contains("англ") || l.contains("иностр") || l.contains("ин.яз") || l.contains("ин яз") || l == "ин." || l == "ин" ||
                l.contains("немец") || l.contains("франц") -> "иностранный"
            l.contains("рус") -> "русский"
            (l.contains("родн") || l.contains("род.")) && l.contains("лит") -> "родная_литература"
            l.contains("родн") || l.contains("род.") || l.contains("татар") || l.contains("государств") -> "родной"
            l.contains("литер") -> "литература"
            l.contains("физ-р") || l.contains("физр") || l.contains("физк") || l.contains("физическ") || l == "фк" -> "физкультура"
            l.contains("физик") -> "физика"
            l.contains("алгеб") -> "алгебра"
            l.contains("геомет") || l.contains("гемот") -> "геометрия"
            l.contains("матем") -> "математика"
            l.contains("вероят") || l.contains("вист") || l.contains("статист") -> "вероятность"
            l.contains("информ") || l.contains("инфор") || l == "инф" || l == "инф." || l.contains("икт") -> "информатика"
            l.contains("хим") -> "химия"
            l.contains("биолог") -> "биология"
            l.contains("истор") -> "история"
            l.contains("обществ") -> "обществознание"
            l.contains("географ") -> "география"
            l.contains("обзр") || l.contains("обж") || l.contains("безопасн") -> "обзр"
            l.contains("труд") || l.contains("технолог") -> "труд"
            l.contains("изо") -> "изо"
            l.contains("музык") -> "музыка"
            l.contains("разговор") -> "разговоры"
            l.contains("финанс") -> "финансовая"
            else -> l.replace(Regex("[^а-яa-z0-9]"), "").take(8)
        }
    }
}
