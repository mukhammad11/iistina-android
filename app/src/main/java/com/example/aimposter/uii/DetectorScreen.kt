package com.example.aimposter.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.aimposter.logic.AnalysisResult
import com.example.aimposter.logic.ImageAnalyzer
import com.example.aimposter.logic.TextAnalyzer
import com.example.aimposter.logic.UrlFetcher
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetectorScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isTextMode by remember { mutableStateOf(true) }
    var text by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    var result by remember { mutableStateOf<AnalysisResult?>(null) }
    var imageResult by remember { mutableStateOf<AnalysisResult?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) imageResult = ImageAnalyzer.analyze(context, uri)
    }

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {

        // Верхняя панель с переключателем
        Row(
            Modifier.fillMaxWidth().padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isTextMode) "Детектор текста" else "Детектор картинок",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold

            )
            IconButton(onClick = {
                isTextMode = !isTextMode
                result = null
                imageResult = null
            }) {
                Icon(
                    imageVector = if (isTextMode) Icons.Default.Image else Icons.Default.TextFields,
                    contentDescription = "Сменить режим",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (isTextMode) {
            // Поле для текста
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth().height(160.dp),
                label = { Text("Вставьте текст") },
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(8.dp))

            // Поле для ссылки
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Или вставьте ссылку на новость") },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Uri),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    if (urlInput.isNotBlank()) {
                        isLoading = true
                        scope.launch {
                            val fetched = UrlFetcher.fetchTextFromUrl(urlInput)
                            if (fetched != null) {
                                text = fetched
                                result = TextAnalyzer.analyze(context, fetched)
                                urlInput = ""
                            }
                            isLoading = false
                        }
                    } else if (text.isNotBlank()) {
                        result = TextAnalyzer.analyze(context, text)
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp),
                enabled = !isLoading
            ) {
                if (isLoading) CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                else Text("Проверить текст")
            }

            Spacer(Modifier.height(16.dp))
            result?.let { ResultCard(it) }

        } else {
            // Режим картинок
            Button(
                onClick = { picker.launch("image/*") },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Выбрать картинку")
            }
            Spacer(Modifier.height(16.dp))
            imageResult?.let { ResultCard(it) }
        }
    }
}

@Composable
fun ResultCard(result: AnalysisResult) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(result.verdict, style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(
                progress = { result.totalScore },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.background
            )
            Text("Индекс ИИ-подобных признаков: ${(result.totalScore * 100).toInt()}%")
            Text(
                "Важно: это не вероятность того, что текст написал ИИ. Приложение оценивает только заметные особенности стиля. По одному тексту нельзя достоверно установить автора.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("Что именно заметил анализатор:", style = MaterialTheme.typography.titleSmall)
            result.signals.forEach { s ->
                Text("• ${s.name} (${(s.score * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                Text("   ${s.description}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}