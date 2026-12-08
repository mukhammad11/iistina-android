package com.example.aimposter.logic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

object UrlFetcher {
    suspend fun fetchTextFromUrl(urlString: String): String? = withContext(Dispatchers.IO) {
        try {
            val url = URL(urlString)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 5000
            connection.readTimeout = 5000

            val html = connection.inputStream.bufferedReader().use { it.readText() }

            // Простейший парсинг: удаляем скрипты, стили и все теги
            var text = html.replace(Regex("<script.*?</script>", RegexOption.DOT_MATCHES_ALL), "")
                .replace(Regex("<style.*?</style>", RegexOption.DOT_MATCHES_ALL), "")
                .replace(Regex("<[^>]*>"), " ") // Заменяем теги на пробелы
                .replace(Regex("\\s+"), " ")    // Убираем лишние пробелы
                .replace("&nbsp;", " ")
                .replace("&laquo;", "«")
                .replace("&raquo;", "»")
                .replace("&mdash;", "—")
                .replace("&quot;", "\"")
                .trim()

            // Берем только кусок текста (например, первые 2000 символов), чтобы не перегружать
            if (text.length > 2000) text = text.substring(0, 2000) + "..."
            text
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}