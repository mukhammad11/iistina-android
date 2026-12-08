package com.example.aimposter.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.aimposter.data.AppDatabase
import com.example.aimposter.data.SampleData
import com.example.aimposter.data.TrainingItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TrainerScreen(onStartSwipeTest: () -> Unit) {
    val context = LocalContext.current
    val dao = remember { AppDatabase.get(context).trainingDao() }
    val scope = rememberCoroutineScope()

    var deck by remember { mutableStateOf<List<TrainingItem>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var userGuessIsHuman by remember { mutableStateOf<Boolean?>(null) }
    var correctCount by remember { mutableIntStateOf(0) }
    var answeredCount by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }

    fun loadDeck() {
        scope.launch {
            loading = true
            val all = withContext(Dispatchers.IO) {
                // Обновляем встроенный учебный набор, если в старой базе меньше 50 примеров.
                if (dao.count() < SampleData.initial.size) {
                    dao.clearAll()
                    dao.insertAll(SampleData.initial)
                }
                dao.getAll()
            }
            deck = all.shuffled()
            index = 0
            userGuessIsHuman = null
            correctCount = 0
            answeredCount = 0
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadDeck() }

    Column(
        Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Тренажёр", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Верно: $correctCount / $answeredCount", style = MaterialTheme.typography.titleSmall)
        }

        Text(
            "Учитесь замечать особенности текста. После каждого ответа вы увидите объяснение. Примеры учебные: они показывают стили, а не доказывают реальное авторство.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
            onClick = onStartSwipeTest,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Swipe, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Пройти тест из 20 вопросов")
        }

        when {
            loading -> Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            deck.isEmpty() -> Text("Пока нет учебных примеров.")
            index >= deck.size -> {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Вы просмотрели все ${deck.size} примеров", style = MaterialTheme.typography.titleLarge)
                        Text("Ваш результат: $correctCount из $answeredCount")
                        Button(onClick = { loadDeck() }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Начать заново в случайном порядке")
                        }
                    }
                }
            }
            else -> {
                val item = deck[index]
                Text("Пример ${index + 1} из ${deck.size}", style = MaterialTheme.typography.labelLarge)
                LinearProgressIndicator(
                    progress = { (index.toFloat() / deck.size).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(item.content, style = MaterialTheme.typography.bodyLarge)
                        if (item.sourceUrl.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Источник", color = MaterialTheme.colorScheme.primary,
                                    textDecoration = TextDecoration.Underline,
                                    modifier = Modifier.clickable {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.sourceUrl)))
                                    }
                                )
                            }
                        }
                    }
                }

                if (userGuessIsHuman == null) {
                    Text("Какой стиль больше напоминает этот текст?", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val correct = !item.isAi
                                if (correct) correctCount++
                                answeredCount++
                                userGuessIsHuman = true
                            }, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(12.dp)
                        ) { Text("Человеко-подобный") }
                        Button(
                            onClick = {
                                val correct = item.isAi
                                if (correct) correctCount++
                                answeredCount++
                                userGuessIsHuman = false
                            }, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(12.dp)
                        ) { Text("ИИ-подобный") }
                    }
                } else {
                    val isCorrect = (userGuessIsHuman == true && !item.isAi) || (userGuessIsHuman == false && item.isAi)
                    Text(
                        if (isCorrect) "Верно!" else "Не совсем. Правильный учебный вариант: ${if (item.isAi) "ИИ-подобный стиль" else "человеко-подобный стиль"}.",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isCorrect) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error
                    )
                    Text("На что обратить внимание: ${item.dominantFeature}", fontWeight = FontWeight.SemiBold)
                    Text(item.explanation, style = MaterialTheme.typography.bodyMedium)
                    Text("Помните: отдельные признаки не доказывают, кто написал текст.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = { index++; userGuessIsHuman = null },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (index + 1 == deck.size) "Завершить тренажёр" else "Следующий пример")
                    }
                }
            }
        }
    }
}
