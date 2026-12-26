package com.example.planer

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
                .launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val am = getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= 31 && am != null && !am.canScheduleExactAlarms()) {
            startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))
            )
        }
        setContent { PlanerApp() }
    }
}

private fun modeLabel(mode: RepeatMode): String = when (mode) {
    RepeatMode.ONCE -> "Один раз"
    RepeatMode.DAILY -> "Каждый день"
    RepeatMode.WEEKDAYS -> "По будням (пн-пт)"
    RepeatMode.WEEKENDS -> "По выходным (сб-вс)"
}

private fun subtitle(task: Task): String {
    val fmt = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale("ru"))
    val when_ = Instant.ofEpochMilli(task.dateTime)
        .atZone(ZoneId.systemDefault()).format(fmt)
    return when (task.repeatMode) {
        RepeatMode.ONCE -> when_
        RepeatMode.DAILY -> when_ + " - каждый день"
        RepeatMode.WEEKDAYS -> when_ + " - по будням"
        RepeatMode.WEEKENDS -> when_ + " - по выходным"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanerApp() {
    val context = LocalContext.current
    var tasks by remember { mutableStateOf(TaskStore.load(context)) }
    var showAdd by remember { mutableStateOf(false) }

    fun saveTasks(list: List<Task>) {
        tasks = list
        TaskStore.save(context, list)
    }

    MaterialTheme {
        Scaffold(
            topBar = { TopAppBar(title = { Text("Планер") }) },
            floatingActionButton = {
                FloatingActionButton(onClick = { showAdd = true }) {
                    Text("+", style = MaterialTheme.typography.titleLarge)
                }
            }
        ) { padding ->
            if (tasks.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Задач пока нет.\nНажмите «+», чтобы добавить первую.")
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                    items(
                        tasks.sortedWith(compareBy({ it.done }, { it.dateTime })),
                        key = { it.id }
                    ) { task ->
                        TaskRow(
                            task = task,
                            onToggle = { checked ->
                                saveTasks(tasks.map {
                                    if (it.id == task.id) it.copy(done = checked) else it
                                })
                                if (checked && task.repeatMode == RepeatMode.ONCE) {
                                    AlarmScheduler.cancel(context, task.id)
                                }
                                if (!checked) {
                                    AlarmScheduler.scheduleNext(context, task)
                                }
                            },
                            onDelete = {
                                saveTasks(tasks.filterNot { it.id == task.id })
                                AlarmScheduler.cancel(context, task.id)
                            }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
        if (showAdd) {
            AddTaskDialog(
                onDismiss = { showAdd = false },
                onSave = { title, millis, mode ->
                    val nextId = (tasks.maxOfOrNull { it.id } ?: 0) + 1
                    val task = Task(nextId, title, millis, mode)
                    saveTasks(tasks + task)
                    AlarmScheduler.scheduleNext(context, task)
                    showAdd = false
                }
            )
        }
    }
}

@Composable
fun TaskRow(task: Task, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = task.done, onCheckedChange = onToggle)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                task.title,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (task.done) TextDecoration.LineThrough else null
            )
            Text(
                subtitle(task),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Удалить")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTaskDialog(onDismiss: () -> Unit, onSave: (String, Long, RepeatMode) -> Unit) {
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var time by remember { mutableStateOf(LocalTime.of(9, 0)) }
    var mode by remember { mutableStateOf(RepeatMode.ONCE) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новая задача") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showDate = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(date.format(DateTimeFormatter.ofPattern("d.MM.yyyy")))
                    }
                    OutlinedButton(
                        onClick = { showTime = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(time.format(DateTimeFormatter.ofPattern("HH:mm")))
                    }
                }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = modeLabel(mode),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Повтор") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        RepeatMode.entries.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(modeLabel(m)) },
                                onClick = { mode = m; expanded = false }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    val millis = LocalDateTime.of(date, time)
                        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    onSave(title.trim(), millis, mode)
                }
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )

    if (showDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.toEpochDay() * 86_400_000L
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneId.of("UTC")).toLocalDate()
                    }
                    showDate = false
                }) { Text("ОК") }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text("Отмена") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showTime) {
        val tp = rememberTimePickerState(
            initialHour = time.hour,
            initialMinute = time.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTime = false },
            title = { Text("Выберите время") },
            text = { TimePicker(state = tp) },
            confirmButton = {
                TextButton(onClick = {
                    time = LocalTime.of(tp.hour, tp.minute)
                    showTime = false
                }) { Text("ОК") }
            },
            dismissButton = {
                TextButton(onClick = { showTime = false }) { Text("Отмена") }
            }
        )
    }
}
