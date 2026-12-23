package ru.mikkikss.myschool.data

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.nio.FloatBuffer
import java.time.LocalDate
import java.util.Collections
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class LocalOcrProgress(
    val stage: String,
    val fraction: Float, // 0f..1f, negative = indeterminate
)

enum class LocalOcrProfile(
    val id: String,
    val title: String,
    val badge: String,
    val description: String,
    val approxSizeLabel: String,
    val detFileName: String,
    val detSubPath: String,
    val detMinBytes: Long,
    val recFileName: String,
    val recSubPath: String,
    val recMinBytes: Long,
    val detMaxSide: Int,
    val maxThreads: Int,
) {
    LITE(
        id = "lite",
        title = "Лёгкая (v3 + v5)",
        badge = "Слабые устройства",
        description = "Минимум ОЗУ и быстрая работа на бюджетных/старых телефонах (960px)",
        approxSizeLabel = "~9.9 МБ",
        detFileName = "en_PP-OCRv3_det_mobile.onnx",
        detSubPath = "PP-OCRv4/det/en_PP-OCRv3_det_mobile.onnx",
        detMinBytes = 1_500_000L,
        recFileName = "eslav_PP-OCRv5_rec_mobile.onnx",
        recSubPath = "PP-OCRv5/rec/eslav_PP-OCRv5_rec_mobile.onnx",
        recMinBytes = 4_000_000L,
        detMaxSide = 960,
        maxThreads = 2,
    ),
    BALANCED(
        id = "balanced",
        title = "Сбалансированная (v5)",
        badge = "Рекомендуется",
        description = "Оптимальная скорость и точность для большинства телефонов (1280px)",
        approxSizeLabel = "~12.2 МБ",
        detFileName = "ch_PP-OCRv5_det_mobile.onnx",
        detSubPath = "PP-OCRv5/det/ch_PP-OCRv5_det_mobile.onnx",
        detMinBytes = 2_000_000L,
        recFileName = "eslav_PP-OCRv5_rec_mobile.onnx",
        recSubPath = "PP-OCRv5/rec/eslav_PP-OCRv5_rec_mobile.onnx",
        recMinBytes = 4_000_000L,
        detMaxSide = 1280,
        maxThreads = 4,
    ),
    CYRILLIC_HD(
        id = "cyrillic_hd",
        title = "Точная HD (Кириллица+)",
        badge = "Мелкий текст",
        description = "Высокое разрешение (1600px) и расширенная кириллица для плотных таблиц Excel",
        approxSizeLabel = "~12.3 МБ",
        detFileName = "ch_PP-OCRv5_det_mobile.onnx",
        detSubPath = "PP-OCRv5/det/ch_PP-OCRv5_det_mobile.onnx",
        detMinBytes = 2_000_000L,
        recFileName = "cyrillic_PP-OCRv5_rec_mobile.onnx",
        recSubPath = "PP-OCRv5/rec/cyrillic_PP-OCRv5_rec_mobile.onnx",
        recMinBytes = 4_000_000L,
        detMaxSide = 1600,
        maxThreads = 4,
    ),
    ULTRA(
        id = "ultra",
        title = "Максимальная (Server)",
        badge = "Мощные устройства",
        description = "Серверный детектор PP-OCRv5 (1920px) для сложных/тёмных фото, нужно ≥6 ГБ ОЗУ",
        approxSizeLabel = "~88 МБ",
        detFileName = "ch_PP-OCRv5_det_server.onnx",
        detSubPath = "PP-OCRv5/det/ch_PP-OCRv5_det_server.onnx",
        detMinBytes = 30_000_000L,
        recFileName = "cyrillic_PP-OCRv5_rec_mobile.onnx",
        recSubPath = "PP-OCRv5/rec/cyrillic_PP-OCRv5_rec_mobile.onnx",
        recMinBytes = 4_000_000L,
        detMaxSide = 1920,
        maxThreads = 4,
    );

    val detUrls: List<String>
        get() = listOf(
            "https://www.modelscope.cn/models/RapidAI/RapidOCR/resolve/v3.10.0/onnx/$detSubPath",
            "https://huggingface.co/RapidAI/RapidOCR/resolve/main/onnx/$detSubPath",
        )

    val recUrls: List<String>
        get() = listOf(
            "https://www.modelscope.cn/models/RapidAI/RapidOCR/resolve/v3.10.0/onnx/$recSubPath",
            "https://huggingface.co/RapidAI/RapidOCR/resolve/main/onnx/$recSubPath",
        )

    companion object {
        fun fromId(id: String?): LocalOcrProfile =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: BALANCED
    }
}

data class OcrBox(
    val x1: Int,
    val y1: Int,
    val x2: Int,
    val y2: Int,
    val score: Float,
) {
    val width: Int get() = (x2 - x1).coerceAtLeast(1)
    val height: Int get() = (y2 - y1).coerceAtLeast(1)
    val cx: Float get() = (x1 + x2) / 2f
    val cy: Float get() = (y1 + y2) / 2f
}

data class OcrTextBox(
    val x1: Int,
    val y1: Int,
    val x2: Int,
    val y2: Int,
    val text: String,
    val conf: Float,
) {
    val width: Int get() = (x2 - x1).coerceAtLeast(1)
    val height: Int get() = (y2 - y1).coerceAtLeast(1)
    val cx: Float get() = (x1 + x2) / 2f
    val cy: Float get() = (y1 + y2) / 2f
}

/**
 * 100% offline on-device schedule photo recognizer powered by PP-OCRv5 (ONNX Runtime).
 * Zero API keys, zero rate limits, zero VPN needed after one-time ~12 MB model download.
 */
object LocalScheduleOcrEngine {

    private val downloadClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val engineMutex = Mutex()
    private var ortEnv: OrtEnvironment? = null
    private var loadedProfileId: String? = null
    private var detSession: OrtSession? = null
    private var recSession: OrtSession? = null
    private var recChars: List<String> = emptyList()

    private fun modelsDir(context: Context): File =
        File(context.applicationContext.filesDir, "local_ocr").apply { mkdirs() }

    private fun detFile(context: Context, profile: LocalOcrProfile): File =
        File(modelsDir(context), profile.detFileName)

    private fun recFile(context: Context, profile: LocalOcrProfile): File =
        File(modelsDir(context), profile.recFileName)

    fun deviceRamGb(context: Context): Double = runCatching {
        val am = context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        mi.totalMem / (1024.0 * 1024.0 * 1024.0)
    }.getOrDefault(4.0)

    fun recommendedProfileForDevice(context: Context): LocalOcrProfile {
        val ram = deviceRamGb(context)
        val cores = Runtime.getRuntime().availableProcessors()
        return when {
            ram in 0.5..3.6 || cores <= 4 -> LocalOcrProfile.LITE
            ram >= 7.5 -> LocalOcrProfile.CYRILLIC_HD
            else -> LocalOcrProfile.BALANCED
        }
    }

    fun isProfileReady(context: Context, profile: LocalOcrProfile = LocalOcrProfile.BALANCED): Boolean {
        val d = detFile(context, profile)
        val r = recFile(context, profile)
        return d.exists() && d.length() >= profile.detMinBytes && r.exists() && r.length() >= profile.recMinBytes
    }

    fun installedTotalSizeMb(context: Context): Double {
        val files = modelsDir(context).listFiles().orEmpty()
        val bytes = files.filter { it.isFile && it.name.endsWith(".onnx") }.sumOf { it.length() }
        return bytes / (1024.0 * 1024.0)
    }

    suspend fun deleteAllModels(context: Context) = withContext(Dispatchers.IO) {
        engineMutex.withLock {
            runCatching { detSession?.close() }
            runCatching { recSession?.close() }
            detSession = null
            recSession = null
            loadedProfileId = null
            recChars = emptyList()
            modelsDir(context).listFiles().orEmpty().forEach { runCatching { it.delete() } }
        }
    }

    suspend fun ensureProfileDownloaded(
        context: Context,
        profile: LocalOcrProfile = LocalOcrProfile.BALANCED,
        onProgress: (LocalOcrProgress) -> Unit = {},
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dFile = detFile(context, profile)
            val rFile = recFile(context, profile)
            val needDet = !dFile.exists() || dFile.length() < profile.detMinBytes
            val needRec = !rFile.exists() || rFile.length() < profile.recMinBytes
            if (needDet) {
                downloadWithFallback(profile.detUrls, dFile, profile.detMinBytes) { frac, mb ->
                    val scaled = if (needRec) frac * 0.5f else frac
                    onProgress(
                        LocalOcrProgress(
                            stage = "Скачиваем детектор (${profile.title}) • $mb",
                            fraction = scaled,
                        )
                    )
                }
            }
            if (needRec) {
                downloadWithFallback(profile.recUrls, rFile, profile.recMinBytes) { frac, mb ->
                    val scaled = if (needDet) 0.5f + frac * 0.5f else frac
                    onProgress(
                        LocalOcrProgress(
                            stage = "Скачиваем русскую модель (${profile.title}) • $mb",
                            fraction = scaled,
                        )
                    )
                }
            }
            onProgress(LocalOcrProgress("Модели «${profile.title}» готовы", 1f))
        }
    }

    private fun downloadWithFallback(
        urls: List<String>,
        dest: File,
        minBytes: Long,
        onChunk: (fraction: Float, mbLabel: String) -> Unit,
    ) {
        var lastErr: Exception? = null
        for (url in urls) {
            val tmp = File(dest.parentFile, "${dest.name}.tmp")
            try {
                val req = Request.Builder().url(url).get().build()
                downloadClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("Пустой ответ сервера")
                    val total = body.contentLength().coerceAtLeast(minBytes)
                    dest.parentFile?.mkdirs()
                    body.byteStream().use { input ->
                        FileOutputStream(tmp).use { output ->
                            val buf = ByteArray(32 * 1024)
                            var copied = 0L
                            var lastReport = 0L
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                copied += read
                                val now = System.currentTimeMillis()
                                if (now - lastReport >= 120L) {
                                    lastReport = now
                                    val frac = (copied.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                    val mb = String.format(Locale.US, "%.1f МБ", copied / (1024.0 * 1024.0))
                                    onChunk(frac, mb)
                                }
                            }
                        }
                    }
                    if (tmp.length() < minBytes) error("Неполный файл модели (${tmp.length()} Б)")
                    if (dest.exists()) dest.delete()
                    if (!tmp.renameTo(dest)) {
                        tmp.copyTo(dest, overwrite = true)
                        tmp.delete()
                    }
                    onChunk(1f, String.format(Locale.US, "%.1f МБ", dest.length() / (1024.0 * 1024.0)))
                    return
                }
            } catch (e: Exception) {
                lastErr = e
                runCatching { tmp.delete() }
            }
        }
        throw Exception("Не удалось скачать локальную модель OCR: ${lastErr?.localizedMessage ?: "нет сети"}")
    }

    private suspend fun ensureSessionsLoaded(context: Context, profile: LocalOcrProfile) {
        engineMutex.withLock {
            if (loadedProfileId == profile.id && detSession != null && recSession != null && recChars.isNotEmpty()) return
            runCatching { detSession?.close() }
            runCatching { recSession?.close() }
            detSession = null
            recSession = null
            loadedProfileId = null

            val env = ortEnv ?: OrtEnvironment.getEnvironment().also { ortEnv = it }
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, profile.maxThreads)
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(threads)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val dSess = env.createSession(detFile(context, profile).absolutePath, opts)
            val rSess = env.createSession(recFile(context, profile).absolutePath, opts)
            val charBlob = rSess.metadata.customMetadata["character"].orEmpty()
            val list = buildList {
                add("blank")
                charBlob.lines().forEach { line ->
                    if (line.isNotEmpty()) add(line)
                }
                add(" ")
            }
            if (list.size < 40) {
                dSess.close()
                rSess.close()
                error("Словарь OCR-модели повреждён")
            }
            detSession = dSess
            recSession = rSess
            recChars = list
            loadedProfileId = profile.id
        }
    }

    suspend fun parseFromPhoto(
        context: Context,
        photoFile: File,
        className: String,
        fallbackDateIso: String,
        profile: LocalOcrProfile = LocalOcrProfile.BALANCED,
        extraDiarySubjects: List<String> = emptyList(),
        onProgress: (LocalOcrProgress) -> Unit = {},
    ): Result<ParsedScheduleResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (!photoFile.exists()) error("Файл фото не найден")
            if (!isProfileReady(context, profile)) {
                ensureProfileDownloaded(context, profile, onProgress).getOrThrow()
            }
            onProgress(LocalOcrProgress("Загружаем модель «${profile.title}»…", -1f))
            ensureSessionsLoaded(context, profile)

            onProgress(LocalOcrProgress("Ищем таблицу и ячейки на фото…", 0.2f))
            val bitmap = decodeWorkingBitmap(photoFile)
                ?: error("Не удалось открыть изображение")

            try {
                val boxes = runDet(bitmap, maxSide = profile.detMaxSide)
                if (boxes.isEmpty()) error("На фото не найден текст расписания")

                onProgress(LocalOcrProgress("Читаем заголовки классов и дату…", 0.45f))
                val targetClass = className.trim().ifBlank { "9А" }
                val excelResult = tryParseExcelGrid(
                    bitmap = bitmap,
                    boxes = boxes,
                    targetClass = targetClass,
                    fallbackDateIso = fallbackDateIso,
                    extraDiarySubjects = extraDiarySubjects,
                    onProgress = onProgress,
                )
                if (excelResult != null && excelResult.lessons.isNotEmpty()) {
                    onProgress(LocalOcrProgress("Готово!", 1f))
                    return@runCatching excelResult
                }

                // Fallback: non-Excel photo (class-chat screenshot or simple single-class timetable)
                onProgress(LocalOcrProgress("Читаем список уроков построчно…", 0.7f))
                val textResult = parseGenericTextPhoto(bitmap, boxes, fallbackDateIso)
                if (textResult.lessons.isEmpty()) {
                    error("Не удалось найти уроки для класса $targetClass. Попробуй более чёткое фото или проверь номер класса.")
                }
                onProgress(LocalOcrProgress("Готово!", 1f))
                textResult
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        }
    }

    private fun decodeWorkingBitmap(file: File): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, opts)
        val maxSide = max(opts.outWidth, opts.outHeight)
        var sample = 1
        while (maxSide / (sample * 2) >= 2200) sample *= 2
        val decOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, decOpts)
    }

    private fun runDet(bitmap: Bitmap, maxSide: Int): List<OcrBox> {
        val env = ortEnv ?: error("ONNX Runtime не инициализирован")
        val sess = detSession ?: error("Модель детекции не загружена")
        val origW = bitmap.width
        val origH = bitmap.height
        val ratio = min(1f, maxSide.toFloat() / max(origW, origH).toFloat())
        val rw = ((origW * ratio / 32f).roundToInt() * 32).coerceAtLeast(32)
        val rh = ((origH * ratio / 32f).roundToInt() * 32).coerceAtLeast(32)

        val scaled = if (rw == origW && rh == origH) bitmap else Bitmap.createScaledBitmap(bitmap, rw, rh, true)
        val pixels = IntArray(rw * rh)
        scaled.getPixels(pixels, 0, rw, 0, 0, rw, rh)
        if (scaled !== bitmap) scaled.recycle()

        val plane = rw * rh
        val floatData = FloatArray(3 * plane)
        // BGR normalization for PaddleOCR DBNet
        val inv255 = 1f / 255f
        val meanB = 0.485f
        val meanG = 0.456f
        val meanR = 0.406f
        val invStdB = 1f / 0.229f
        val invStdG = 1f / 0.224f
        val invStdR = 1f / 0.225f

        for (i in 0 until plane) {
            val px = pixels[i]
            val r = ((px ushr 16) and 0xFF) * inv255
            val g = ((px ushr 8) and 0xFF) * inv255
            val b = (px and 0xFF) * inv255
            floatData[i] = (b - meanB) * invStdB
            floatData[plane + i] = (g - meanG) * invStdG
            floatData[2 * plane + i] = (r - meanR) * invStdR
        }

        val inputName = sess.inputNames.first()
        val probMap: Array<FloatArray> = OnnxTensor.createTensor(
            env,
            FloatBuffer.wrap(floatData),
            longArrayOf(1L, 3L, rh.toLong(), rw.toLong()),
        ).use { tensor ->
            sess.run(Collections.singletonMap(inputName, tensor)).use { out ->
                @Suppress("UNCHECKED_CAST")
                (out[0].value as Array<Array<Array<FloatArray>>>)[0][0]
            }
        }

        val rawBoxes = findBoxesDbNet(probMap, rh, rw)
        val sx = origW.toFloat() / rw.toFloat()
        val sy = origH.toFloat() / rh.toFloat()
        return rawBoxes.map { b ->
            OcrBox(
                x1 = (b.x1 * sx).toInt().coerceIn(0, origW - 1),
                y1 = (b.y1 * sy).toInt().coerceIn(0, origH - 1),
                x2 = (b.x2 * sx).toInt().coerceIn(1, origW),
                y2 = (b.y2 * sy).toInt().coerceIn(1, origH),
                score = b.score,
            )
        }
    }

    private fun findBoxesDbNet(
        prob: Array<FloatArray>,
        h: Int,
        w: Int,
        thresh: Float = 0.30f,
        boxThresh: Float = 0.45f,
        minArea: Int = 10,
        unclipH: Float = 0.32f,
        unclipW: Float = 0.22f,
    ): List<OcrBox> {
        val visited = BooleanArray(h * w)
        val queue = IntArray(h * w)
        val boxes = mutableListOf<OcrBox>()

        for (y0 in 0 until h) {
            val row = prob[y0]
            val rowOff = y0 * w
            for (x0 in 0 until w) {
                if (row[x0] <= thresh) continue
                val startIdx = rowOff + x0
                if (visited[startIdx]) continue

                visited[startIdx] = true
                var head = 0
                var tail = 0
                queue[tail++] = startIdx

                var minX = x0
                var maxX = x0
                var minY = y0
                var maxY = y0
                var count = 0
                var sumScore = 0f

                while (head < tail) {
                    val idx = queue[head++]
                    val cy = idx / w
                    val cx = idx - cy * w
                    count++
                    sumScore += prob[cy][cx]
                    if (cx < minX) minX = cx
                    if (cx > maxX) maxX = cx
                    if (cy < minY) minY = cy
                    if (cy > maxY) maxY = cy

                    // 4-connected neighbors
                    if (cy > 0) {
                        val ni = idx - w
                        if (!visited[ni] && prob[cy - 1][cx] > thresh) {
                            visited[ni] = true
                            queue[tail++] = ni
                        }
                    }
                    if (cy + 1 < h) {
                        val ni = idx + w
                        if (!visited[ni] && prob[cy + 1][cx] > thresh) {
                            visited[ni] = true
                            queue[tail++] = ni
                        }
                    }
                    if (cx > 0) {
                        val ni = idx - 1
                        if (!visited[ni] && prob[cy][cx - 1] > thresh) {
                            visited[ni] = true
                            queue[tail++] = ni
                        }
                    }
                    if (cx + 1 < w) {
                        val ni = idx + 1
                        if (!visited[ni] && prob[cy][cx + 1] > thresh) {
                            visited[ni] = true
                            queue[tail++] = ni
                        }
                    }
                }

                if (count < minArea) continue
                val avgScore = sumScore / count
                if (avgScore < boxThresh) continue
                val bw = maxX - minX + 1
                val bh = maxY - minY + 1
                if (bw < 3 || bh < 3) continue

                val padY = max(2, (bh * unclipH).roundToInt())
                val padX = max(2, (bh * unclipW).roundToInt())
                boxes += OcrBox(
                    x1 = (minX - padX).coerceAtLeast(0),
                    y1 = (minY - padY).coerceAtLeast(0),
                    x2 = (maxX + 1 + padX).coerceAtMost(w),
                    y2 = (maxY + 1 + padY).coerceAtMost(h),
                    score = avgScore,
                )
            }
        }
        return boxes
    }

    private fun recCrop(bitmap: Bitmap, x1: Int, y1: Int, x2: Int, y2: Int): Pair<String, Float> {
        val env = ortEnv ?: return "" to 0f
        val sess = recSession ?: return "" to 0f
        val bw = bitmap.width
        val bh = bitmap.height
        val cx1 = x1.coerceIn(0, bw - 1)
        val cy1 = y1.coerceIn(0, bh - 1)
        val cx2 = x2.coerceIn(cx1 + 1, bw)
        val cy2 = y2.coerceIn(cy1 + 1, bh)
        val cw = cx2 - cx1
        val ch = cy2 - cy1
        if (cw < 2 || ch < 2) return "" to 0f

        val targetH = 48
        val targetW = ((cw * (targetH.toFloat() / ch.toFloat())).roundToInt()).coerceIn(12, 640)
        val crop = Bitmap.createBitmap(bitmap, cx1, cy1, cw, ch)
        val resized = Bitmap.createScaledBitmap(crop, targetW, targetH, true)
        if (crop !== bitmap) crop.recycle()

        val pixels = IntArray(targetW * targetH)
        resized.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
        resized.recycle()

        val plane = targetW * targetH
        val floatData = FloatArray(3 * plane)
        val scale = 1f / 127.5f
        for (i in 0 until plane) {
            val px = pixels[i]
            val r = ((px ushr 16) and 0xFF) * scale - 1f
            val g = ((px ushr 8) and 0xFF) * scale - 1f
            val b = (px and 0xFF) * scale - 1f
            // BGR order for PaddleOCR rec
            floatData[i] = b
            floatData[plane + i] = g
            floatData[2 * plane + i] = r
        }

        val inputName = sess.inputNames.first()
        val logits: Array<FloatArray> = OnnxTensor.createTensor(
            env,
            FloatBuffer.wrap(floatData),
            longArrayOf(1L, 3L, targetH.toLong(), targetW.toLong()),
        ).use { tensor ->
            sess.run(Collections.singletonMap(inputName, tensor)).use { out ->
                @Suppress("UNCHECKED_CAST")
                (out[0].value as Array<Array<FloatArray>>)[0]
            }
        }

        val sb = StringBuilder()
        var confSum = 0f
        var confCount = 0
        var prevIdx = -1
        val dictSize = recChars.size
        for (step in logits) {
            var bestIdx = 0
            var bestVal = step[0]
            for (c in 1 until step.size) {
                if (step[c] > bestVal) {
                    bestVal = step[c]
                    bestIdx = c
                }
            }
            if (bestIdx != 0 && bestIdx != prevIdx && bestIdx < dictSize) {
                sb.append(recChars[bestIdx])
                confSum += bestVal
                confCount++
            }
            prevIdx = bestIdx
        }
        val text = sb.toString().trim()
        val conf = if (confCount > 0) confSum / confCount else 0f
        return text to conf
    }

    private fun tryParseExcelGrid(
        bitmap: Bitmap,
        boxes: List<OcrBox>,
        targetClass: String,
        fallbackDateIso: String,
        extraDiarySubjects: List<String>,
        onProgress: (LocalOcrProgress) -> Unit,
    ): ParsedScheduleResult? {
        val imgW = bitmap.width
        val imgH = bitmap.height

        // 1. Fast date search: wide boxes in top/right region
        var detectedDate = fallbackDateIso
        val dateRegex = Regex("""(\d{1,2})\.(\d{1,2})\.(\d{4})""")
        val dateCandidates = boxes.filter { b ->
            b.width > imgW * 0.08f && b.y1 < imgH * 0.72f && b.width > b.height * 2.5f
        }.sortedByDescending { it.x1 }
        for (dc in dateCandidates.take(25)) {
            val (txt, conf) = recCrop(bitmap, dc.x1, dc.y1, dc.x2, dc.y2)
            if (conf < 0.45f) continue
            val m = dateRegex.find(txt)
            if (m != null && (txt.lowercase(Locale.ROOT).contains("расп") || dc.x1 > imgW * 0.55f)) {
                val d = m.groupValues[1].toIntOrNull()
                val mo = m.groupValues[2].toIntOrNull()
                val y = m.groupValues[3].toIntOrNull()
                if (d != null && mo != null && y != null && d in 1..31 && mo in 1..12 && y in 2020..2035) {
                    runCatching { LocalDate.of(y, mo, d) }.getOrNull()?.let {
                        detectedDate = DateUtils.formatIso(it)
                    }
                    break
                }
            }
        }

        // 2. Selective recognition of compact candidate class-header boxes (e.g. 5А..11Б)
        val headerRegex = Regex("""^(5|6|7|8|9|10|11)[А-ЯA-Z0-9]{1,2}$""")
        val headerShapedBoxes = boxes.filter { b ->
            val aspect = b.width.toFloat() / b.height.toFloat()
            aspect in 0.7f..3.6f && b.height < imgH * 0.045f && b.x1 > imgW * 0.05f && b.y1 < imgH * 0.85f
        }
        // Group horizontally aligned short boxes into rows first, then only OCR rows that have >= 4 evenly-spaced short boxes!
        val yTolerance = (imgH * 0.018f).roundToInt().coerceIn(8, 28)
        val alignedBands = mutableListOf<MutableList<OcrBox>>()
        for (b in headerShapedBoxes.sortedBy { it.cy }) {
            val band = alignedBands.firstOrNull { abs(it.first().cy - b.cy) <= yTolerance }
            if (band != null) band += b else alignedBands += mutableListOf(b)
        }

        val headerRows = mutableListOf<List<OcrTextBox>>()
        for (band in alignedBands) {
            if (band.size < 4) continue
            val recognized = mutableListOf<OcrTextBox>()
            for (b in band.sortedBy { it.x1 }) {
                val (txt, conf) = recCrop(bitmap, b.x1, b.y1, b.x2, b.y2)
                if (conf < 0.35f || txt.isBlank()) continue
                val norm = cyrNormalize(txt.trim().uppercase(Locale.ROOT)).replace(" ", "")
                if (norm.length <= 4 && headerRegex.matches(norm)) {
                    recognized += OcrTextBox(b.x1, b.y1, b.x2, b.y2, txt.trim(), conf)
                }
            }
            if (recognized.size >= 4) {
                headerRows += recognized.sortedBy { it.x1 }
            }
        }
        if (headerRows.isEmpty()) return null

        val gradeDigits = Regex("""^(\d+)""").find(targetClass.trim())?.groupValues?.get(1) ?: return null
        val targetLetter = cyrNormalize(targetClass.trim().removePrefix(gradeDigits).trim().uppercase(Locale.ROOT))

        // Pick the header row containing the target grade parallel
        val targetRow = headerRows.firstOrNull { hr ->
            val count = hr.count { it.text.trim().startsWith(gradeDigits) }
            count >= 2
        } ?: headerRows.firstOrNull { hr ->
            hr.any { cyrNormalize(it.text.trim().uppercase(Locale.ROOT)).replace(" ", "") == "$gradeDigits$targetLetter" }
        } ?: return null

        val colDiffs = (0 until targetRow.size - 1)
            .map { targetRow[it + 1].cx - targetRow[it].cx }
            .filter { it > imgW * 0.03f && it < imgW * 0.25f }
            .sorted()
        val colW = if (colDiffs.isNotEmpty()) colDiffs[colDiffs.size / 2] else imgW * 0.068f

        val gradeCols = targetRow.filter { it.text.trim().startsWith(gradeDigits) }
        val exactMatch = gradeCols.firstOrNull {
            cyrNormalize(it.text.trim().uppercase(Locale.ROOT)).replace(" ", "") == "$gradeDigits$targetLetter"
        }
        val targetCol = exactMatch ?: run {
            val letterOrder = mapOf("А" to 0, "Б" to 1, "В" to 2, "Г" to 3, "Д" to 4, "Е" to 5, "И" to 4)
            val idxGuess = letterOrder[targetLetter] ?: 0
            gradeCols.getOrNull(idxGuess.coerceIn(0, (gradeCols.size - 1).coerceAtLeast(0))) ?: targetRow.first()
        }

        // Next parallel header row below (if any) bounds the bottom of this block
        val nextHeaderY = headerRows
            .filter { it.first().y1 > targetCol.y2 + yTolerance * 2 }
            .minOfOrNull { it.first().y1 }
            ?: (imgH * 0.94f).toInt()

        onProgress(LocalOcrProgress("Читаем уроки класса $targetClass…", 0.65f))

        // 3. Recognize time boxes strictly to the left of the first class column in this block
        val firstColX = targetRow.first().x1
        val rawTimeBoxes = mutableListOf<QuadTimeRow>()
        val timeCandBoxes = boxes.filter { b ->
            b.y1 > targetCol.y1 + 2 && b.y2 < nextHeaderY && b.x1 < firstColX && b.width > b.height * 1.4f
        }.sortedBy { it.y1 }

        for (tb in timeCandBoxes) {
            val (txt, conf) = recCrop(bitmap, tb.x1, tb.y1, tb.x2, tb.y2)
            if (conf < 0.35f) continue
            val parsed = parseOcrTimeRange(txt)
            if (parsed != null) {
                rawTimeBoxes += QuadTimeRow(tb.y1, tb.y2, parsed.first, parsed.second, tb.x2)
            }
        }
        if (rawTimeBoxes.isEmpty()) return null

        // Deduplicate overlapping y rows
        val cleanTimeRows = mutableListOf<QuadTimeRow>()
        for (tb in rawTimeBoxes.sortedBy { it.y1 }) {
            if (cleanTimeRows.isEmpty() || abs(tb.y1 - cleanTimeRows.last().y1) > max(5, (tb.y2 - tb.y1) / 2)) {
                cleanTimeRows += tb
            }
        }

        val pitches = (0 until cleanTimeRows.size - 1)
            .map { (cleanTimeRows[it + 1].y1 - cleanTimeRows[it].y1).toFloat() }
            .filter { it >= 6f && it <= imgH * 0.06f }
            .sorted()
        val rowPitch = if (pitches.isNotEmpty()) pitches[pitches.size / 2] else (cleanTimeRows.first().y2 - cleanTimeRows.first().y1).toFloat().coerceAtLeast(10f)
        val heights = cleanTimeRows.map { it.y2 - it.y1 }.sorted()
        val rowH = if (heights.isNotEmpty()) heights[heights.size / 2] else rowPitch.roundToInt()
        val timeRights = cleanTimeRows.map { it.x2 }.sorted()
        val timeColRight = if (timeRights.isNotEmpty()) timeRights[timeRights.size / 2] else (targetCol.cx - 0.30f * colW).roundToInt()

        // Interpolate any single missing time row inside the table (gap ~ 2 * rowPitch)
        val filledRows = mutableListOf<QuadTimeRow>()
        for (i in cleanTimeRows.indices) {
            val cur = cleanTimeRows[i]
            filledRows += cur
            if (i + 1 < cleanTimeRows.size) {
                val nxt = cleanTimeRows[i + 1]
                val gap = (nxt.y1 - cur.y1).toFloat()
                if (gap in (rowPitch * 1.65f)..(rowPitch * 2.45f)) {
                    val midY1 = ((cur.y1 + nxt.y1) / 2f).roundToInt()
                    val (infSt, infEn) = inferNextBellSlot(cur.end)
                    filledRows += QuadTimeRow(midY1, midY1 + rowH, infSt, infEn, cur.x2)
                }
            }
        }

        // Check if there's an unrecognized first row right between the header bottom and filledRows[0]
        if (filledRows.isNotEmpty()) {
            val topGap = (filledRows.first().y1 - targetCol.y2).toFloat()
            if (topGap >= rowPitch * 0.85f) {
                val r0Y1 = (filledRows.first().y1 - rowPitch).roundToInt().coerceAtLeast(targetCol.y2)
                val firstSt = filledRows.first().start
                val (r0St, r0En) = if (firstSt >= "08:40") {
                    "08:00" to "08:40"
                } else {
                    "07:55" to "08:10"
                }
                filledRows.add(0, QuadTimeRow(r0Y1, r0Y1 + rowH, r0St, r0En, timeColRight))
            }
        }

        // Exact column bounds for targetCol (strictly right of timeColRight so no trailing digits bleed in!)
        val isFirstCol = targetCol === targetRow.first()
        val colLeft = if (isFirstCol) {
            max(timeColRight + 2, (targetCol.cx - 0.28f * colW).roundToInt())
        } else {
            (targetCol.cx - 0.28f * colW).roundToInt()
        }
        val subjRight = (targetCol.cx + 0.30f * colW).roundToInt()
        val colRight = (targetCol.cx + 0.78f * colW).roundToInt()

        // 4. Recognize wide merged bands inside this parallel block (e.g. Род.яз, Пробный ОГЭ, Разговоры о важном)
        val tableBottom = (filledRows.lastOrNull()?.y2 ?: nextHeaderY) + 4
        val mergedBands = mutableListOf<OcrTextBox>()
        val mergedCandBoxes = boxes.filter { b ->
            b.width > colW * 1.15f &&
                b.y1 >= targetCol.y2 - 3 &&
                b.y2 <= tableBottom &&
                b.x1 >= (targetRow.first().x1 - colW * 0.4f) &&
                b.x1 <= (targetCol.cx + colW * 3.5f)
        }
        for (mb in mergedCandBoxes) {
            val (txt, conf) = recCrop(bitmap, mb.x1, mb.y1, mb.x2, mb.y2)
            if (txt.isNotBlank() && conf > 0.38f) {
                mergedBands += OcrTextBox(mb.x1, mb.y1, mb.x2, mb.y2, txt, conf)
            }
        }

        onProgress(LocalOcrProgress("Расшифровываем предметы и кабинеты…", 0.85f))

        // 5. Read each lesson row for targetClass
        val extraDict = extraDiarySubjects.mapNotNull { full ->
            val t = full.trim()
            if (t.length >= 3) t.lowercase(Locale.ROOT) to t else null
        }

        val lessons = mutableListOf<CustomLesson>()
        val firstRowLooksZero = filledRows.firstOrNull()?.let { r0 ->
            r0.start < "08:00" || mergedBands.any { mb ->
                abs(mb.cy - (r0.y1 + r0.y2) / 2f) <= rowPitch * 0.8f &&
                    (mb.text.lowercase(Locale.ROOT).contains("разгов") || mb.text.lowercase(Locale.ROOT).contains("важн"))
            }
        } == true
        val startNum = if (firstRowLooksZero) 0 else 1

        filledRows.forEachIndexed { idx, row ->
            val lessonNum = startNum + idx
            val (sRaw, sConf) = recCrop(bitmap, colLeft, row.y1 - 1, subjRight, row.y2 + 1)
            val (rRaw, rConf) = recCrop(bitmap, subjRight, row.y1 - 1, colRight, row.y2 + 1)
            val isMaroonCell = isReddishCell(bitmap, colLeft, row.y1, subjRight, row.y2)

            var room = if (rConf > 0.35f) cleanOcrRoom(rRaw) else ""
            val subjMinConf = if (room.isNotBlank()) 0.25f else 0.34f
            var subj = if (sConf > subjMinConf) cleanOcrSubject(sRaw, isMaroonCell, extraDict) else ""

            val ryMid = (row.y1 + row.y2) / 2f
            // If cell is part of a wide merged band (e.g. Разговоры о важном, Род.яз, Пробный ОГЭ),
            // either target cell is empty OR text is a clipped piece of "РАЗГОВОРЫ О ВАЖНОМ"
            val overlappingBand = mergedBands.firstOrNull { mb ->
                abs(mb.cy - ryMid) <= rowPitch * 0.95f &&
                    (mb.x1 <= colRight + colW * 2.5f)
            }
            val isBannerOverlap = overlappingBand != null && (
                (subj.isBlank() && room.isBlank()) ||
                    overlappingBand.text.lowercase(Locale.ROOT).contains("разгов") ||
                    overlappingBand.text.lowercase(Locale.ROOT).contains("важн")
                )

            if (isBannerOverlap && overlappingBand != null) {
                val (mSubj, mRoom) = parseMergedBandText(overlappingBand.text, extraDict)
                if (mSubj.isNotBlank()) {
                    subj = mSubj
                    room = mRoom
                }
            }

            if (subj.isNotBlank()) {
                val (st, en) = if (subj == "Разговоры о важном" && lessonNum == 0) {
                    "07:55" to "08:10"
                } else {
                    row.start to row.end
                }
                lessons += CustomLesson(
                    number = lessonNum,
                    startTime = st,
                    endTime = en,
                    subject = subj,
                    room = room,
                )
            }
        }

        return ParsedScheduleResult(dateIso = detectedDate, lessons = lessons.sortedBy { it.number })
    }

    private fun parseGenericTextPhoto(
        bitmap: Bitmap,
        boxes: List<OcrBox>,
        fallbackDateIso: String,
    ): ParsedScheduleResult {
        val limited = boxes.sortedWith(compareBy<OcrBox> { it.y1 }.thenBy { it.x1 }).take(160)
        val recBoxes = mutableListOf<OcrTextBox>()
        for (b in limited) {
            val (txt, conf) = recCrop(bitmap, b.x1, b.y1, b.x2, b.y2)
            if (txt.isNotBlank() && conf > 0.40f) {
                recBoxes += OcrTextBox(b.x1, b.y1, b.x2, b.y2, txt, conf)
            }
        }
        val lines = mutableListOf<MutableList<OcrTextBox>>()
        for (tb in recBoxes.sortedBy { it.cy }) {
            val line = lines.firstOrNull { abs(it.first().cy - tb.cy) <= max(10f, it.first().height * 0.65f) }
            if (line != null) line += tb else lines += mutableListOf(tb)
        }
        val reconstructed = lines.joinToString("\n") { line ->
            line.sortedBy { it.x1 }.joinToString(" ") { it.text }
        }
        return PhotoScheduleParser.parseFromText(reconstructed, fallbackDateIso)
    }

    private data class QuadTimeRow(
        val y1: Int,
        val y2: Int,
        val start: String,
        val end: String,
        val x2: Int,
    )

    private fun inferNextBellSlot(prevEnd: String): Pair<String, String> {
        val parts = prevEnd.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 40
        val startMin = h * 60 + m + 10
        val endMin = startMin + 40
        return String.format(Locale.US, "%02d:%02d", startMin / 60, startMin % 60) to
            String.format(Locale.US, "%02d:%02d", endMin / 60, endMin % 60)
    }

    private fun isReddishCell(bitmap: Bitmap, x1: Int, y1: Int, x2: Int, y2: Int): Boolean {
        val cx1 = (x1 + 2).coerceIn(0, bitmap.width - 1)
        val cy1 = (y1 + 2).coerceIn(0, bitmap.height - 1)
        val cx2 = (x2 - 2).coerceIn(cx1 + 1, bitmap.width)
        val cy2 = (y2 - 2).coerceIn(cy1 + 1, bitmap.height)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var n = 0
        val stepX = max(1, (cx2 - cx1) / 6)
        val stepY = max(1, (cy2 - cy1) / 4)
        var y = cy1
        while (y < cy2) {
            var x = cx1
            while (x < cx2) {
                val p = bitmap.getPixel(x, y)
                rSum += Color.red(p)
                gSum += Color.green(p)
                bSum += Color.blue(p)
                n++
                x += stepX
            }
            y += stepY
        }
        if (n == 0) return false
        val r = rSum / n
        val g = gSum / n
        val b = bSum / n
        return r > 110 && g < 75 && b < 80
    }

    private fun parseMergedBandText(
        raw: String,
        extraDict: List<Pair<String, String>>,
    ): Pair<String, String> {
        val roomListRegex = Regex(
            """(\d{2,3}[а-яА-Яa-zA-Z]?(?:\s*[,;._/]\s*(?:\d{1,3}[а-яА-Яa-zA-Z]?|6[мmиu][6б]|биб|библ|1к|2к))+)\s*$""",
            RegexOption.IGNORE_CASE,
        )
        val m = roomListRegex.find(raw)
        return if (m != null) {
            val subj = cleanOcrSubject(raw.substring(0, m.range.first).trim(), false, extraDict)
            val room = cleanOcrRoom(m.groupValues[1])
            subj to room
        } else {
            cleanOcrSubject(raw, false, extraDict) to ""
        }
    }

    // --- Pure testable OCR text cleanup helpers ---

    internal fun cyrNormalize(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            sb.append(
                when (ch) {
                    'A' -> 'А'
                    'B' -> 'В'
                    'C' -> 'С'
                    'E' -> 'Е'
                    'H' -> 'Н'
                    'K' -> 'К'
                    'L' -> 'Л'
                    'M' -> 'М'
                    'O' -> 'О'
                    'P' -> 'Р'
                    'T' -> 'Т'
                    'X' -> 'Х'
                    'Y' -> 'У'
                    'a' -> 'а'
                    'b' -> 'в'
                    'c' -> 'с'
                    'e' -> 'е'
                    'h' -> 'н'
                    'k' -> 'к'
                    'l' -> 'л'
                    'm' -> 'м'
                    'n' -> 'п'
                    'o' -> 'о'
                    'p' -> 'р'
                    'r' -> 'г'
                    't' -> 'т'
                    'u' -> 'и'
                    'x' -> 'х'
                    'y' -> 'у'
                    'I' -> 'И'
                    'd' -> 'д'
                    '\u03A6', '\u03C6' -> 'Ф' // Greek Phi
                    '\u03A0' -> 'П' // Greek Pi
                    '\u0393' -> 'Г' // Greek Gamma
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    internal fun parseOcrTimeRange(raw: String): Pair<String, String>? {
        val cleaned = raw
            .replace('O', '0').replace('o', '0').replace('О', '0').replace('о', '0')
            .replace('S', '8').replace('B', '8').replace('В', '8')
            .replace('l', '1').replace('I', '1')
        val r1 = Regex("""(\d{1,2})[.: ](\d{2})\s*[-–—]?\s*(\d{1,2})[.: ]?(\d{2})""")
        val r2 = Regex("""(\d{2})(\d{2})\s*[-–—]?\s*(\d{2})(\d{2})""")
        val m = r1.find(cleaned) ?: r2.find(cleaned) ?: return null
        val h1 = m.groupValues[1].toIntOrNull() ?: return null
        val m1 = m.groupValues[2].toIntOrNull() ?: return null
        val h2 = m.groupValues[3].toIntOrNull() ?: return null
        val m2 = m.groupValues[4].toIntOrNull() ?: return null
        if (m1 !in 0..59 || m2 !in 0..59) return null
        val t1 = h1 * 60 + m1
        val t2 = h2 * 60 + m2
        if (t1 in (7 * 60 + 30)..(18 * 60 + 30) && (t2 - t1) in 10..75) {
            return String.format(Locale.US, "%02d:%02d", h1, m1) to String.format(Locale.US, "%02d:%02d", h2, m2)
        }
        return null
    }

    internal fun cleanOcrRoom(raw: String): String {
        var t = raw.trim()
            .replace('_', ',')
            .replace('.', ',')
            .trim { !it.isLetterOrDigit() }
        if (t.isBlank()) return ""
        val lower = t.lowercase(Locale.ROOT)
        if (lower in setOf("x", "х", "xx", "хх", "-", "—")) return ""
        if (lower in setOf("c", "с")) return "Спортзал"
        t = t.replace(Regex("""6[мmиu][6б]""", RegexOption.IGNORE_CASE), "биб")
        if (Regex("""^\d{6}$""").matches(t)) {
            t = "${t.substring(0, 3)},${t.substring(3)}"
        }
        if (t.lowercase(Locale.ROOT) in setOf("биб", "библ", "библиотека")) return "Библиотека"
        // Reject stray non-room words (e.g. clipped Cyrillic from "РАЗГОВОРЫ О ВАЖНОМ")
        val hasDigits = t.any { it.isDigit() }
        val knownLocation = t.lowercase(Locale.ROOT) in setOf("спортзал", "библиотека", "аз", "1к", "2к")
        if (!hasDigits && !knownLocation) return ""
        return t
    }

    private val KNOWN_SUBJECT_PATTERNS: List<Pair<String, String>> = listOf(
        "разговоры о важном" to "Разговоры о важном",
        "пробный огэ математика" to "Пробный ОГЭ математика",
        "пробный егэ русский язык" to "Пробный ЕГЭ русский язык",
        "пробный огэ" to "Пробный ОГЭ",
        "пробный егэ" to "Пробный ЕГЭ",
        "ин./инф" to "Ин.яз / Информатика",
        "ин/инф" to "Ин.яз / Информатика",
        "ин.яз" to "Английский язык",
        "иняз" to "Английский язык",
        "англ" to "Английский язык",
        "рус.яз" to "Русский язык",
        "русяз" to "Русский язык",
        "руся" to "Русский язык",
        "род.яз" to "Родной язык",
        "родяз" to "Родной язык",
        "род.лит" to "Родная литература",
        "родлит" to "Родная литература",
        "физ-ра" to "Физкультура",
        "физра" to "Физкультура",
        "физика" to "Физика",
        "физк" to "Физкультура",
        "литер" to "Литература",
        "литера" to "Литература",
        "алгебра" to "Алгебра",
        "геометр" to "Геометрия",
        "матем" to "Математика",
        "вист" to "Вероятность и статистика",
        "информ" to "Информатика",
        "инфор" to "Информатика",
        "химия" to "Химия",
        "биолог" to "Биология",
        "истор" to "История",
        "обществ" to "Обществознание",
        "географ" to "География",
        "обзр" to "ОБЗР",
        "труд" to "Труд",
        "изо" to "ИЗО",
        "музыка" to "Музыка",
        "проект" to "Проект",
        "ук иг" to "УК ИГ",
        "укиг" to "УК ИГ",
        "ук ош" to "УК ОШ",
        "ук зож" to "УК ЗОЖ",
        "ук оф" to "УК ОФ",
        "ук пп" to "УК ПП",
        "ук физ" to "УК физ",
    )

    internal fun cleanOcrSubject(
        raw: String,
        isMaroonCell: Boolean = false,
        extraDict: List<Pair<String, String>> = emptyList(),
    ): String {
        val stripped = raw.trim().replace(Regex("""^[0-9\s.,:;_\-]+"""), "").trim()
        if (stripped.length < 2) return ""
        val low = cyrNormalize(stripped).lowercase(Locale.ROOT)
        val lowClean = low.replace(Regex("""[^а-яa-z0-9.\-/ ]"""), "").trim()
        val lowNoDots = lowClean.trimEnd('.', ',', '-', ' ')

        if ("огэ" in lowClean || "огз" in lowClean) {
            return if ("мат" in lowClean || "мит" in lowClean) "Пробный ОГЭ математика" else "Пробный ОГЭ"
        }
        if ("егэ" in lowClean || "егз" in lowClean) {
            return if ("рус" in lowClean) "Пробный ЕГЭ русский язык" else "Пробный ЕГЭ"
        }
        if ("разгов" in lowClean || "важн" in lowClean) return "Разговоры о важном"
        if (("род" in lowClean || "poд" in low) && ("лит" in lowClean || "мт" in lowClean)) return "Родная литература"
        if (Regex("""род[.\-\s]?[яам]""").containsMatchIn(lowClean) || lowClean.startsWith("род")) return "Родной язык"
        if (("/" in raw || "инф" in lowClean || "иф" in lowClean || lowClean.endsWith("ф")) &&
            ("ин" in lowClean || "нп" in lowClean || "мм" in lowClean || "/" in raw)
        ) {
            return "Ин.яз / Информатика"
        }
        if (lowClean.endsWith("-ра") ||
            (lowClean.endsWith("ра") && (lowClean.startsWith("ф") || "-" in raw || isMaroonCell))
        ) {
            return "Физкультура"
        }
        if (lowNoDots in setOf("ин", "ип", "нп", "ин.я", "иня", "ня", "нп.я")) return "Английский язык"
        if (lowClean.startsWith("х") && ("м" in lowClean || "и" in lowClean) && lowClean.length <= 6) return "Химия"

        val compact = lowClean.replace(Regex("""[^а-я0-9]"""), "")
        if (compact.length < 2) return ""

        var bestName: String? = null
        var bestScore = 0f
        for ((pat, full) in KNOWN_SUBJECT_PATTERNS + extraDict) {
            val pComp = pat.replace(Regex("""[^а-я0-9]"""), "")
            if (pComp.isEmpty()) continue
            val dist = levenshtein(compact, pComp)
            val sim = 1f - dist.toFloat() / max(compact.length, pComp.length).toFloat()
            if (sim > bestScore) {
                bestScore = sim
                bestName = full
            }
        }
        return if (bestScore >= 0.48f && bestName != null) bestName else PhotoScheduleParser.expandAbbreviation(stripped)
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                cur[j] = min(min(prev[j] + 1, cur[j - 1] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = cur
            cur = tmp
        }
        return prev[b.length]
    }
}
