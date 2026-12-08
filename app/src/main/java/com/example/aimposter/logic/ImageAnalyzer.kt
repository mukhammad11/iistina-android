package com.example.aimposter.logic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Local image-forensics triage. It reports observable traces, not a definitive
 * real/AI verdict. No single pixel statistic is a reliable universal detector.
 */
object ImageAnalyzer {
    private val knownGeneratorNames = listOf(
        "midjourney", "stable diffusion", "dall-e", "dall·e", "comfyui",
        "automatic1111", "novelai", "firefly", "leonardo.ai"
    )

    private val cameraTags = listOf(
        ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_LENS_MODEL,
        ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_ISO_SPEED
    )

    fun analyze(context: Context, uri: Uri): AnalysisResult {
        val signals = mutableListOf<Signal>()
        var provenanceFound = false
        var metadataAvailable = false

        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                metadataAvailable = true
                val metadata = buildString {
                    listOf(
                        ExifInterface.TAG_SOFTWARE,
                        ExifInterface.TAG_MAKE,
                        ExifInterface.TAG_MODEL,
                        ExifInterface.TAG_IMAGE_DESCRIPTION
                    ).forEach { tag -> exif.getAttribute(tag)?.let { append(it.lowercase()).append(' ') } }
                }
                val generatorTags = knownGeneratorNames.filter { it in metadata }
                provenanceFound = generatorTags.isNotEmpty()
                signals += Signal(
                    "Указание на программу создания",
                    if (provenanceFound) 0.95f else 0.5f,
                    if (provenanceFound) "В метаданных обнаружены названия: ${generatorTags.joinToString()}. Метаданные можно изменить, поэтому это свидетельство требует проверки."
                    else "Явных названий известных генераторов в проверенных EXIF-полях не найдено. Это не исключает генерацию."
                )
                val cameraFields = cameraTags.count { exif.getAttribute(it) != null }
                signals += Signal(
                    "Сведения о камере",
                    if (cameraFields >= 2) 0.25f else 0.5f,
                    "Заполнено $cameraFields из ${cameraTags.size} полей камеры. Наличие камеры поддерживает версию о фотосъёмке, но метаданные могут быть удалены или подделаны."
                )
            }
        } catch (_: Exception) {
            signals += Signal("Метаданные EXIF", 0.5f, "Метаданные недоступны или не распознаны. Это нейтральный результат, а не доказательство ИИ.")
        }

        val bitmap = try {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) { null }

        if (bitmap == null) {
            return AnalysisResult(
                totalScore = if (provenanceFound) 0.95f else 0.5f,
                verdict = "Недостаточно данных",
                signals = signals,
                enoughText = false,
                reliability = "Низкая информативность",
                explanation = "Не удалось декодировать изображение. Проверьте формат и доступ к файлу."
            )
        }

        try {
            val metrics = analyzePixels(bitmap)
            signals += Signal(
                "Высокочастотный шумовой остаток",
                metrics.noiseAiLike,
                "Средняя энергия локального остатка: ${"%.2f".format(metrics.noiseEnergy)}. Показатель зависит от камеры, освещения, резкости, шумоподавления и сжатия."
            )
            signals += Signal(
                "Различия между областями",
                metrics.regionAiLike,
                "Разброс характеристик между областями: ${"%.2f".format(metrics.regionVariation)}. Различия могут возникать и при обычном редактировании или неоднородной сцене."
            )
            signals += Signal(
                "Плотность границ и деталей",
                metrics.edgeAiLike,
                "Относительная плотность локальных перепадов: ${"%.2f".format(metrics.edgeDensity)}. Это описательная характеристика, не самостоятельный признак генерации."
            )
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }

        // Metadata evidence is stronger only when an explicit generator tag exists.
        val weights = signals.map { signal ->
            when {
                signal.name == "Указание на программу создания" && provenanceFound -> 3f
                signal.name == "Сведения о камере" -> 0.5f
                signal.name == "Метаданные EXIF" -> 0.25f
                else -> 1f
            }
        }
        val totalWeight = weights.sum().coerceAtLeast(0.01f)
        val score = signals.mapIndexed { index, signal -> signal.score * weights[index] }.sum() / totalWeight
        val verdict = when {
            provenanceFound -> "Обнаружены метаданные известного генератора"
            score >= 0.65f -> "Обнаружены отдельные синтетические или обработочные признаки"
            score <= 0.35f -> "Обнаружены некоторые признаки фотосъёмки"
            else -> "Недостаточно однозначных признаков"
        }
        val reliability = if (metadataAvailable) "Ограниченная информативность" else "Низкая информативность"
        return AnalysisResult(
            totalScore = score.coerceIn(0f, 1f),
            verdict = verdict,
            signals = signals,
            enoughText = true,
            reliability = reliability,
            explanation = "Анализ описывает метаданные и статистические свойства пикселей. Пересохранение, фильтры, мессенджеры и редактирование меняют эти признаки. Отсутствие EXIF или необычный шум не доказывают генерацию ИИ."
        )
    }

    private data class PixelMetrics(
        val noiseEnergy: Float,
        val noiseAiLike: Float,
        val regionVariation: Float,
        val regionAiLike: Float,
        val edgeDensity: Float,
        val edgeAiLike: Float
    )

    /** Sample a bounded-size image, estimate a Laplacian residual and compare a 4x4 grid. */
    private fun analyzePixels(source: Bitmap): PixelMetrics {
        val scale = minOf(1f, 512f / maxOf(source.width, source.height))
        val width = (source.width * scale).toInt().coerceAtLeast(3)
        val height = (source.height * scale).toInt().coerceAtLeast(3)
        val image = Bitmap.createScaledBitmap(source, width, height, true)
        val residualByRegion = Array(16) { mutableListOf<Float>() }
        var residualSum = 0.0
        var residualCount = 0
        var edgeCount = 0
        var sampleCount = 0

        for (y in 1 until image.height - 1) {
            for (x in 1 until image.width - 1) {
                val center = luminance(image.getPixel(x, y))
                val left = luminance(image.getPixel(x - 1, y))
                val right = luminance(image.getPixel(x + 1, y))
                val up = luminance(image.getPixel(x, y - 1))
                val down = luminance(image.getPixel(x, y + 1))
                val residual = abs(4f * center - left - right - up - down)
                residualSum += residual
                residualCount++
                if (abs(right - left) + abs(down - up) > 42f) edgeCount++
                sampleCount++
                val gx = (x * 4 / image.width).coerceIn(0, 3)
                val gy = (y * 4 / image.height).coerceIn(0, 3)
                residualByRegion[gy * 4 + gx].add(residual)
            }
        }
        val regionMeans = residualByRegion.filter { it.isNotEmpty() }.map { it.average().toFloat() }
        val mean = if (residualCount > 0) (residualSum / residualCount).toFloat() else 0f
        val regionMean = regionMeans.average().takeIf { !it.isNaN() }?.toFloat() ?: 0f
        val regionStd = if (regionMeans.size > 1) sqrt(regionMeans.map { (it - regionMean) * (it - regionMean) }.average()).toFloat() else 0f
        val regionCv = if (regionMean > 0f) regionStd / regionMean else 0f
        val edgeDensity = if (sampleCount > 0) edgeCount.toFloat() / sampleCount else 0f
        if (image !== source && !image.isRecycled) image.recycle()

        // These are exploratory anomaly scores, intentionally not calibrated probabilities.
        val noiseScore = when {
            mean < 3f -> 0.65f
            mean > 28f -> 0.45f
            else -> (0.65f - (mean - 3f) / 25f * 0.2f).coerceIn(0.35f, 0.65f)
        }
        val regionScore = (0.5f + (0.25f - regionCv) * 0.35f).coerceIn(0.35f, 0.65f)
        val edgeScore = (0.5f + (0.12f - edgeDensity) * 0.8f).coerceIn(0.35f, 0.65f)
        return PixelMetrics(mean, noiseScore, regionCv, regionScore, edgeDensity, edgeScore)
    }

    private fun luminance(pixel: Int): Float {
        val r = (pixel shr 16 and 0xff).toFloat()
        val g = (pixel shr 8 and 0xff).toFloat()
        val b = (pixel and 0xff).toFloat()
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }
}
