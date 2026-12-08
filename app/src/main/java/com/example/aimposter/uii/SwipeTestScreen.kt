package com.example.aimposter.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aimposter.data.AppDatabase
import com.example.aimposter.data.SampleData
import com.example.aimposter.data.TrainingItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

// Карточка теста использует тот же набор, что и обычный тренажёр.
data class TestItem(
    val id: Int,
    val content: String,
    val isAi: Boolean,
    val explanation: String,
    val dominantFeature: String
)

@Composable
fun SwipeTestScreen(onFinish: () -> Unit) {
    val context = LocalContext.current
    val dao = remember { AppDatabase.get(context).trainingDao() }
    val scope = rememberCoroutineScope()

    var allItems by remember { mutableStateOf<List<TestItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    val mistakes = remember { mutableStateListOf<TestItem>() }
    var isProcessing by remember { mutableStateOf(false) }

    val flashAlpha = remember { Animatable(0f) }
    var flashColor by remember { mutableStateOf(Color.Transparent) }
    var flashText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val selected = withContext(Dispatchers.IO) {
            if (dao.count() < SampleData.initial.size) {
                dao.clearAll()
                dao.insertAll(SampleData.initial)
            }
            dao.getAll().shuffled().take(20)
        }
        allItems = selected.map { it.toTestItem() }
        loading = false
    }

    fun handleSwipe(isSwipeRight: Boolean) {
        if (isProcessing || currentIndex >= allItems.size) return
        isProcessing = true
        val item = allItems[currentIndex]
        // Вправо — человеко-подобный стиль, влево — ИИ-подобный.
        val isCorrect = if (isSwipeRight) !item.isAi else item.isAi
        if (isCorrect) {
            correctCount++
            flashColor = Color(0xFF2E7D32)
            flashText = "ВЕРНО!"
        } else {
            mistakes.add(item)
            flashColor = Color(0xFFC62828)
            flashText = "ОШИБКА\nЭто ${if (item.isAi) "ИИ-подобный стиль" else "человеко-подобный стиль"}"
        }
        scope.launch {
            flashAlpha.snapTo(0f)
            flashAlpha.animateTo(1f, animationSpec = tween(150))
            delay(850.milliseconds)
            flashAlpha.animateTo(0f, animationSpec = tween(350))
            currentIndex++
            isProcessing = false
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (loading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        } else if (allItems.isEmpty()) {
            Text("Не удалось загрузить учебные примеры.", Modifier.align(Alignment.Center))
        } else if (currentIndex >= allItems.size) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Тест завершён", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text("Ваш результат: $correctCount из ${allItems.size}", style = MaterialTheme.typography.headlineSmall)
                LinearProgressIndicator(
                    progress = { correctCount.toFloat() / allItems.size },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Правильных ответов: $correctCount", color = Color(0xFF2E7D32))
                Text("Ошибок: ${mistakes.size}", color = MaterialTheme.colorScheme.error)
                if (mistakes.isNotEmpty()) {
                    Text("Разбор ошибок", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    mistakes.forEachIndexed { index, item ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("Ошибка ${index + 1}", style = MaterialTheme.typography.labelLarge)
                                Text(item.content, style = MaterialTheme.typography.bodyMedium)
                                Text("Правильный учебный вариант: ${if (item.isAi) "ИИ-подобный стиль" else "человеко-подобный стиль"}", fontWeight = FontWeight.SemiBold)
                                Text("Признак: ${item.dominantFeature}", color = MaterialTheme.colorScheme.primary)
                                Text(item.explanation, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                } else {
                    Text("Отлично! В этом тесте нет ошибок.")
                }
                Text("Это учебные стилевые примеры, а не доказательство реального авторства текста.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onFinish, modifier = Modifier.fillMaxWidth()) { Text("Вернуться в тренажёр") }
            }
        } else {
            if (flashAlpha.value > 0f) {
                Box(Modifier.fillMaxSize().alpha(flashAlpha.value)) {
                    Box(Modifier.fillMaxWidth().height(80.dp).align(Alignment.TopCenter).background(Brush.verticalGradient(listOf(flashColor, Color.Transparent))))
                    Box(Modifier.fillMaxWidth().height(80.dp).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent, flashColor))))
                    Box(Modifier.fillMaxHeight().width(60.dp).align(Alignment.CenterStart).background(Brush.horizontalGradient(listOf(flashColor, Color.Transparent))))
                    Box(Modifier.fillMaxHeight().width(60.dp).align(Alignment.CenterEnd).background(Brush.horizontalGradient(listOf(Color.Transparent, flashColor))))
                }
                Text(
                    flashText, color = flashColor, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).alpha(flashAlpha.value)
                )
            }

            IconButton(onClick = onFinish, modifier = Modifier.padding(12.dp).align(Alignment.TopStart)) {
                Icon(Icons.Default.Close, contentDescription = "Выйти", tint = MaterialTheme.colorScheme.onBackground)
            }
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${currentIndex + 1} из ${allItems.size}", Modifier.padding(top = 24.dp, bottom = 10.dp), style = MaterialTheme.typography.titleLarge)
                LinearProgressIndicator(
                    progress = { currentIndex.toFloat() / allItems.size },
                    modifier = Modifier.fillMaxWidth(0.82f)
                )
                Text("Вправо — человек · Влево — ИИ", Modifier.padding(top = 8.dp, bottom = 12.dp), style = MaterialTheme.typography.bodySmall)
                Box(Modifier.fillMaxWidth().weight(1f).padding(bottom = 20.dp), contentAlignment = Alignment.Center) {
                    if (currentIndex + 1 < allItems.size) StaticCard(item = allItems[currentIndex + 1])
                    SwipeableCard(
                        key = allItems[currentIndex].id,
                        item = allItems[currentIndex],
                        onSwipe = { isRight -> handleSwipe(isRight) },
                        enabled = !isProcessing
                    )
                }
            }
        }
    }
}

private fun TrainingItem.toTestItem() = TestItem(id, content, isAi, explanation, dominantFeature)

@Composable
fun StaticCard(item: TestItem) {
    Card(
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = 0.95f
                scaleY = 0.95f
            },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F1FA)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, Color(0xFFBBDEFB))
    ) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                text = item.content,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                lineHeight = 28.sp,
                color = Color(0xFF2C3E50)
            )
        }
    }
}

@Composable
fun SwipeableCard(
    key: Int,
    item: TestItem,
    onSwipe: (isRight: Boolean) -> Unit,
    enabled: Boolean = true
) {
    // key гарантирует, что Animatable сбросится при смене карточки
    val offsetX = remember(key) { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val screenWidth = with(density) { windowInfo.containerSize.width.toDp() }
    val threshold = screenWidth.value * 0.3f

    val swipeProgress = (abs(offsetX.value) / threshold).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .fillMaxHeight()
            .graphicsLayer {
                translationX = offsetX.value
            }
            .pointerInput(key, enabled) { // Пересоздаём обработчик при смене карточки или блокировке
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragEnd = {
                        if (abs(offsetX.value) > threshold) {
                            val isRight = offsetX.value > 0

                            // Отправляем направление наверх
                            onSwipe(isRight)

                            // Анимация улетания
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = if (isRight) screenWidth.value * 1.5f else -screenWidth.value * 1.5f,
                                    animationSpec = tween(300)
                                )
                            }
                        } else {
                            // Возврат на место
                            scope.launch { offsetX.animateTo(0f, tween(300)) }
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        scope.launch { offsetX.snapTo(offsetX.value + dragAmount.x) }
                    }
                )
            }
    ) {
        // Робот (Красный, справа)
        if (offsetX.value < 0) {
            Icon(
                imageVector = Icons.Default.SmartToy,
                contentDescription = "ИИ",
                tint = Color(0xFFFF5252),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = (-40).dp + 80.dp * swipeProgress)
                    .size(80.dp)
                    .alpha(swipeProgress)
            )
        }

        // Человек (Зеленый, слева)
        if (offsetX.value > 0) {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = "Человек",
                tint = Color(0xFF66BB6A),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = 40.dp - 80.dp * swipeProgress)
                    .size(80.dp)
                    .alpha(swipeProgress)
            )
        }

        Card(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = (offsetX.value / 60f).coerceIn(-15f, 15f)
                },
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F1FA)),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            border = BorderStroke(1.dp, Color(0xFFBBDEFB))
        ) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = item.content,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    lineHeight = 28.sp,
                    color = Color(0xFF2C3E50)
                )
            }
        }
    }
}