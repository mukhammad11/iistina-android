package com.example.aimposter.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "training_items")
data class TrainingItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val type: String,
    val content: String,
    val isAi: Boolean,
    val explanation: String,
    val dominantFeature: String,
    val sourceUrl: String = "",
    val author: String // "ИИ" или "Солтукиев"
)