package com.example.planer

enum class RepeatMode { ONCE, DAILY, WEEKDAYS, WEEKENDS }

data class Task(
    val id: Int,
    val title: String,
    val dateTime: Long,
    val repeatMode: RepeatMode = RepeatMode.ONCE,
    val done: Boolean = false
)
