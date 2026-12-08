package com.example.aimposter.logic

import android.content.Context
import kotlin.math.sqrt

/**
 * Explainable Russian-text feature extractor and conservative baseline scorer.
 *
 * This version does not claim calibrated AI detection.
 * The feature vector can later be used to train a classical ML classifier.
 */
object TextAnalyzer {

    /**
     * Совместимый вход для существующего DetectorScreen.
     * Контекст больше не нужен: анализ полностью математический и работает офлайн.
     */
    @Suppress("UNUSED_PARAMETER")
    fun analyze(context: Context, text: String): AnalysisResult = analyze(text)

    private val tokenRegex =
        Regex("[\\p{L}\\p{N}]+(?:[-’'][\\p{L}\\p{N}]+)*")

    private val sentenceRegex =
        Regex("(?<=[.!?…])\\s+")

    private val functionWords = listOf(
        "и", "а", "но", "или", "что", "это", "как", "так", "если", "то", "же", "ли",
        "бы", "для", "при", "по", "из", "на", "в", "с", "к", "от", "до", "над",
        "под", "о", "об", "не", "ни", "у", "за", "без", "между", "когда", "где"
    )

    private val templatePhrases = listOf(
        "в современном мире",
        "играет важную роль",
        "играет ключевую роль",
        "представляет собой",
        "следует отметить",
        "важно подчеркнуть",
        "широкий спектр",
        "открывает новые возможности",
        "неотъемлемой частью",
        "таким образом",
        "подводя итог",
        "в заключение",
        "стоит отметить",
        "данный подход",
        "на сегодняшний день",
        "является важным фактором"
    )

    private val genericIntensifiers = listOf(
        "уникальный", "важнейший", "фундаментальный", "потрясающий",
        "удивительный", "безграничный", "инновационный", "динамичный",
        "невероятный", "значительный"
    )

    private data class Feature(
        val id: String,
        val label: String,
        val value: Float,
        val detail: String
    )

    fun analyze(text: String): AnalysisResult {
        val normalized = text.trim()

        if (normalized.isEmpty()) {
            return AnalysisResult(
                totalScore = 0f,
                verdict = "Недостаточно данных",
                signals = emptyList(),
                enoughText = false,
                reliability = "Нет оценки",
                explanation = "Введите текст, чтобы проверить его языковые особенности."
            )
        }

        val words = tokenRegex.findAll(normalized.lowercase())
            .map { it.value }
            .toList()

        val sentences = sentenceRegex.split(normalized)
            .map { it.trim() }
            .filter { tokenRegex.findAll(it).count() >= 2 }

        val paragraphs = normalized
            .split(Regex("\\n\\s*\\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val enough = words.size >= 80 && sentences.size >= 4

        val reliability = when {
            words.size >= 250 && sentences.size >= 8 ->
                "Относительно высокая информативность"

            words.size >= 80 && sentences.size >= 4 ->
                "Ограниченная информативность"

            else ->
                "Низкая информативность"
        }

        val features = extractFeatures(
            normalized,
            words,
            sentences,
            paragraphs
        )

        val signals = features.map {
            Signal(
                it.label,
                it.value.coerceIn(0f, 1f),
                it.detail
            )
        }

        // Provisional weights. They require calibration on a real dataset.
        val weights = mapOf(
            "template_density" to 1.4f,
            "repetition" to 1.2f,
            "sentence_uniformity" to 0.9f,
            "lexical_diversity" to 0.8f,
            "function_word_profile" to 0.5f,
            "punctuation_profile" to 0.4f,
            "concrete_detail" to 0.6f,
            "intensifier_density" to 0.5f,
            "paragraph_variation" to 0.4f
        )

        val usable = features.filter { it.value.isFinite() }

        val totalWeight = usable.fold(0f) { acc, feature ->
            acc + (weights[feature.id] ?: 0f)
        }

        val score = if (totalWeight > 0f) {
            usable.fold(0f) { acc, feature ->
                acc + feature.value * (weights[feature.id] ?: 0f)
            } / totalWeight
        } else {
            0.5f
        }

        val verdict = when {
            !enough ->
                "Недостаточно данных"

            score >= 0.62f ->
                "Обнаружено больше ИИ-подобных признаков"

            score <= 0.38f ->
                "Обнаружено больше признаков естественного письма"

            else ->
                "Смешанная картина"
        }

        val caveat = when {
            !enough ->
                "Текст короткий: устойчивых стилистических признаков недостаточно. Добавьте больше текста."

            else ->
                "Это индекс выраженности выбранных языковых признаков, а не вероятность авторства. Человек может писать шаблонно, а ИИ — естественно."
        }

        return AnalysisResult(
            totalScore = score.coerceIn(0f, 1f),
            verdict = verdict,
            signals = signals,
            enoughText = enough,
            reliability = reliability,
            explanation = caveat
        )
    }

    /**
     * Feature extraction for deterministic tests and future ML training.
     */
    internal fun extractFeatureVector(text: String): Map<String, Float> {
        val words = tokenRegex.findAll(text.lowercase())
            .map { it.value }
            .toList()

        val sentences = sentenceRegex.split(text)
            .map { it.trim() }
            .filter { tokenRegex.findAll(it).count() >= 2 }

        val paragraphs = text
            .split(Regex("\\n\\s*\\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        return extractFeatures(
            text,
            words,
            sentences,
            paragraphs
        ).associate { it.id to it.value }
    }

    private fun extractFeatures(
        text: String,
        words: List<String>,
        sentences: List<String>,
        paragraphs: List<String>
    ): List<Feature> {

        if (words.isEmpty()) return emptyList()

        val lower = text.lowercase()
        val wordCount = words.size.toFloat()

        val uniqueRatio =
            words.toSet().size.toFloat() / wordCount

        // Sentence length statistics
        val sentenceLengths: List<Float> = sentences.map { sentence ->
            tokenRegex.findAll(sentence).count().toFloat()
        }

        val meanLength = if (sentenceLengths.isNotEmpty()) {
            sentenceLengths.average().toFloat()
        } else {
            0f
        }

        val cv = if (sentenceLengths.size >= 2 && meanLength > 0f) {
            val variance = sentenceLengths.map { length ->
                (length - meanLength) * (length - meanLength)
            }.average().toFloat()

            sqrt(variance) / meanLength
        } else {
            0f
        }

        val uniformity = if (sentenceLengths.size >= 4) {
            (1f - cv / 0.75f).coerceIn(0f, 1f)
        } else {
            0.5f
        }

        // Template phrase density
        val phraseHits = templatePhrases.sumOf { phrase ->
            Regex(Regex.escape(phrase)).findAll(lower).count()
        }

        val templateDensity =
            (phraseHits * 100f / wordCount / 1.8f).coerceIn(0f, 1f)

        // Repetition
        val repeatedWords = words
            .groupingBy { it }
            .eachCount()
            .values
            .sumOf { (it - 2).coerceAtLeast(0) }

        val bigrams = words.zipWithNext().map {
            "${it.first} ${it.second}"
        }

        val repeatedBigrams =
            bigrams.size - bigrams.toSet().size

        val repetition = (
                (repeatedWords + repeatedBigrams * 1.5f) /
                        (wordCount * 0.12f)
                ).coerceIn(0f, 1f)

        // Generic intensifiers
        val intensifierCount = genericIntensifiers.sumOf { phrase ->
            Regex(
                "(?<![\\p{L}])${Regex.escape(phrase)}[\\p{L}]*",
                RegexOption.IGNORE_CASE
            ).findAll(lower).count()
        }

        val intensifierDensity =
            (intensifierCount * 100f / wordCount / 2.5f)
                .coerceIn(0f, 1f)

        // Function words
        val functionCount = words.count {
            it in functionWords
        }

        val functionRate = functionCount / wordCount

        val functionProfile = when {
            functionRate < 0.12f || functionRate > 0.42f -> 0.65f
            else -> 0.35f
        }

        // Punctuation
        val punctuationCount = Regex("[,;:!?—–…]")
            .findAll(text)
            .count()
            .toFloat()

        val punctuationPerSentence =
            punctuationCount / sentences.size.coerceAtLeast(1)

        val punctuationProfile = when {
            sentences.size < 4 -> 0.5f
            punctuationPerSentence < 0.15f -> 0.55f
            punctuationPerSentence > 2.5f -> 0.45f
            else -> 0.3f
        }

        // Concrete details
        val numericDetails = Regex("\\b\\d+(?:[.,:/-]\\d+)*\\b")
            .findAll(text)
            .count()

        val quotedDetails = Regex("[«\"“][^»\"”]{3,}[»\"”]")
            .findAll(text)
            .count()

        val namedEntitiesHint = Regex("\\b[А-ЯЁ][а-яё]{2,}\\b")
            .findAll(text)
            .count()

        val detailRate = (
                numericDetails +
                        quotedDetails +
                        namedEntitiesHint * 0.25f
                ) * 100f / wordCount

        val concreteDetail =
            (1f - detailRate / 5f).coerceIn(0f, 1f)

        // Paragraph variation
        val paragraphLengths = paragraphs.map {
            tokenRegex.findAll(it).count().toFloat()
        }

        val paragraphVariation = if (paragraphLengths.size >= 2) {
            val pMean = paragraphLengths.average().toFloat()

            if (pMean > 0f) {
                val variance = paragraphLengths.map { length ->
                    (length - pMean) * (length - pMean)
                }.average().toFloat()

                sqrt(variance) / pMean
            } else {
                0f
            }
        } else {
            0f
        }

        return listOf(
            Feature(
                "template_density",
                "Шаблонные обороты",
                templateDensity,
                "Найдено $phraseHits знакомых вводных оборотов. Например, фразы вроде «следует отметить» часто встречаются в шаблонных текстах. Но люди тоже так пишут."
            ),

            Feature(
                "repetition",
                "Повторяемость слов и сочетаний",
                repetition,
                "Повторно использовано слов сверх обычного первого и второго упоминания: $repeatedWords; повторов соседних сочетаний: $repeatedBigrams. Частые повторы могут делать текст однообразным."
            ),

            Feature(
                "sentence_uniformity",
                "Однообразие длины предложений",
                uniformity,
                if (sentenceLengths.size >= 2) {
                    "Предложений: ${sentenceLengths.size}; в среднем ${"%.1f".format(meanLength)} слов. ${if (uniformity >= 0.6f) "Предложения похожи по длине." else "Длина предложений заметно меняется."} Это наблюдение о стиле, а не доказательство авторства."
                } else {
                    "Недостаточно предложений для сравнения."
                }
            ),

            Feature(
                "lexical_diversity",
                "Разнообразие словаря",
                (1f - uniqueRatio).coerceIn(0f, 1f),
                "Уникальных слов: ${words.toSet().size} из ${words.size}. ${if (uniqueRatio < 0.45f) "Слова часто повторяются, словарь выглядит менее разнообразным." else "В тексте достаточно разных слов."} На результат влияет тема и длина текста."
            ),

            Feature(
                "function_word_profile",
                "Распределение служебных слов",
                functionProfile,
                "Слова-связки и предлоги составляют ${"%.1f".format(functionRate * 100f)}% текста. Их необычно малая или большая доля может влиять на оценку, но этот признак слабый и зависит от жанра."
            ),

            Feature(
                "punctuation_profile",
                "Использование пунктуации",
                punctuationProfile,
                "В среднем ${"%.2f".format(punctuationPerSentence)} заметных знаков препинания на предложение. Это помогает описать манеру письма, но само по себе ничего не говорит об авторе."
            ),

            Feature(
                "concrete_detail",
                "Конкретные детали",
                concreteDetail,
                "Чисел: $numericDetails, фрагментов в кавычках: $quotedDetails. Конкретные примеры и детали делают текст предметнее; имена с заглавной буквы учитываются приблизительно."
            ),

            Feature(
                "intensifier_density",
                "Обобщённые усилители",
                intensifierDensity,
                "Найдено $intensifierCount слов из списка оценочных усилителей (например, «уникальный» или «невероятный»). Их избыток может создавать обобщённый, рекламный тон."
            ),

            Feature(
                "paragraph_variation",
                "Различия между абзацами",
                (1f - paragraphVariation / 1.5f).coerceIn(0f, 1f),
                "Абзацев: ${paragraphs.size}; различие их длины: ${"%.2f".format(paragraphVariation)}. ${if (paragraphs.size < 2) "Для сравнения нужно хотя бы два абзаца." else if (paragraphVariation < 0.35f) "Абзацы примерно одинаковы по объёму." else "Абзацы заметно отличаются по объёму."}"
            )
        )
    }
}