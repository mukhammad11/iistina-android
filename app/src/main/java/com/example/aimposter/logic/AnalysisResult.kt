package com.example.aimposter.logic

/** A human-readable observation produced by one analysis feature. */
data class Signal(
    val name: String,
    /** 0..1 strength of the AI-like pattern (not a probability). */
    val score: Float,
    val description: String
)

data class AnalysisResult(
    /** 0..1 provisional AI-like evidence index; never interpret as authorship probability. */
    val totalScore: Float,
    val verdict: String,
    val signals: List<Signal>,
    /** Whether there is enough text to make even a cautious stylistic assessment. */
    val enoughText: Boolean = true,
    /** Reliability label based on observable text volume, not model confidence. */
    val reliability: String = "Ограниченная",
    /** Human-readable caveat for the UI. */
    val explanation: String = "Оценка отражает только языковые признаки и не устанавливает авторство."
)
