package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BookEntity
import com.example.data.local.ReadingGoalAndAlarmSettings
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.TimeFormatters
import java.util.Locale
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GoalAndAlarmDialog(
    initialSettings: ReadingGoalAndAlarmSettings,
    todayPagesRead: Int,
    onDismiss: () -> Unit,
    onTestNotification: () -> Unit,
    onSave: (dailyPages: Int, alarmEnabled: Boolean, hour: Int, minute: Int) -> Unit
) {
    var dailyGoalText by remember(initialSettings) {
        mutableStateOf(if (initialSettings.dailyPagesGoal > 0) initialSettings.dailyPagesGoal.toString() else "20")
    }
    var alarmEnabled by remember(initialSettings) { mutableStateOf(initialSettings.alarmEnabled) }
    var alarmHour by remember(initialSettings) { mutableIntStateOf(initialSettings.alarmHour) }
    var alarmMinute by remember(initialSettings) { mutableIntStateOf(initialSettings.alarmMinute) }
    var showTimePickerDialog by remember { mutableStateOf(false) }

    val parsedPages = dailyGoalText.toIntOrNull()?.coerceIn(0, 2000) ?: 0
    val formattedTime = String.format(Locale.getDefault(), "%02d:%02d", alarmHour, alarmMinute)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Alarm,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("Meta diária e Alarme")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Daily Pages Goal
                Text(
                    text = "Meta diária de leitura",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Hoje já leu $todayPagesRead página(s). Defina quantas páginas quer ler por dia:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = dailyGoalText,
                    onValueChange = { value ->
                        if (value.all { it.isDigit() } && value.length <= 4) {
                            dailyGoalText = value
                        }
                    },
                    label = { Text("Páginas por dia") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_goal_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(10, 20, 30, 50).forEach { preset ->
                        FilterChip(
                            selected = parsedPages == preset,
                            onClick = { dailyGoalText = preset.toString() },
                            label = { Text("$preset págs.") }
                        )
                    }
                }

                // Alarm Section
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Alarme para ler",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Avisa mesmo com a aplicação fechada",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = alarmEnabled,
                                onCheckedChange = { alarmEnabled = it },
                                modifier = Modifier.testTag("alarm_enabled_switch")
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    alarmEnabled = true
                                    showTimePickerDialog = true
                                }
                                .testTag("alarm_time_picker_trigger")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Hora definida",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = formattedTime,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                8 to 0,
                                12 to 30,
                                20 to 0,
                                22 to 0
                            ).forEach { (h, m) ->
                                val label = String.format(Locale.getDefault(), "%02d:%02d", h, m)
                                FilterChip(
                                    selected = alarmHour == h && alarmMinute == m,
                                    onClick = {
                                        alarmHour = h
                                        alarmMinute = m
                                        alarmEnabled = true
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onTestNotification,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_alarm_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Testar aviso agora")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(parsedPages, alarmEnabled, alarmHour, alarmMinute) },
                modifier = Modifier.testTag("save_goal_alarm_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )

    if (showTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = alarmHour,
            initialMinute = alarmMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            title = { Text("Escolher hora do alarme") },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                Button(
                    onClick = {
                        alarmHour = timePickerState.hour
                        alarmMinute = timePickerState.minute
                        alarmEnabled = true
                        showTimePickerDialog = false
                    }
                ) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookGoalDialog(
    book: BookEntity,
    onDismiss: () -> Unit,
    onSave: (dailyPages: Int, targetFinishDateMillis: Long?) -> Unit
) {
    val now = remember { System.currentTimeMillis() }
    var dailyPagesText by remember(book.id) {
        val initial = if (book.dailyPageGoal > 0) book.dailyPageGoal else book.effectiveDailyPagesGoal(now)
        mutableStateOf(if (initial > 0) initial.toString() else "15")
    }
    var targetDateMillis by remember(book.id) { mutableStateOf(book.targetFinishDateMillis) }
    var showDatePicker by remember { mutableStateOf(false) }

    val remaining = book.pagesRemainingCount.coerceAtLeast(1)
    val parsedDaily = dailyPagesText.toIntOrNull()?.coerceIn(0, 2000) ?: 0

    val previewDays = when {
        targetDateMillis != null -> TimeFormatters.daysUntil(targetDateMillis!!, now)
        parsedDaily > 0 -> ceil(remaining.toDouble() / parsedDaily.toDouble()).toInt().coerceAtLeast(1)
        else -> null
    }
    val previewDailyPages = when {
        targetDateMillis != null -> {
            val days = TimeFormatters.daysUntil(targetDateMillis!!, now)
            ceil(remaining.toDouble() / days.toDouble()).toInt().coerceAtLeast(1)
        }
        else -> parsedDaily
    }
    val previewFinishDateMillis = when {
        targetDateMillis != null -> targetDateMillis
        previewDays != null -> now + (previewDays - 1).coerceAtLeast(0) * 86_400_000L
        else -> null
    }
    val estimatedMinutesPerDay = if (previewDailyPages > 0) {
        TimeFormatters.formatHumanDuration(previewDailyPages * book.averageSecondsPerPage)
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Meta de leitura do livro") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "${book.title} • Faltam ${book.pagesRemainingCount} de ${book.safeTotalPages} págs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = dailyPagesText,
                    onValueChange = { value ->
                        if (value.all { it.isDigit() } && value.length <= 4) {
                            dailyPagesText = value
                            targetDateMillis = null
                        }
                    },
                    label = { Text("Quantas páginas ler por dia") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("book_goal_pages_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(10, 20, 30, 50).forEach { preset ->
                        FilterChip(
                            selected = targetDateMillis == null && parsedDaily == preset,
                            onClick = {
                                dailyPagesText = preset.toString()
                                targetDateMillis = null
                            },
                            label = { Text("$preset págs./dia") }
                        )
                    }
                }

                Text(
                    text = "Ou escolha quando quer terminar:",
                    style = MaterialTheme.typography.labelLarge
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(7, 14, 30).forEach { days ->
                        val candidateMillis = now + (days - 1) * 86_400_000L
                        FilterChip(
                            selected = targetDateMillis != null && TimeFormatters.daysUntil(targetDateMillis!!, now) == days,
                            onClick = {
                                targetDateMillis = candidateMillis
                                val needed = ceil(remaining.toDouble() / days.toDouble()).toInt().coerceAtLeast(1)
                                dailyPagesText = needed.toString()
                            },
                            label = { Text("Em $days dias") }
                        )
                    }
                    FilterChip(
                        selected = targetDateMillis != null,
                        onClick = { showDatePicker = true },
                        leadingIcon = {
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = {
                            Text(
                                if (targetDateMillis != null) {
                                    TimeFormatters.formatDate(targetDateMillis!!)
                                } else {
                                    "Escolher data"
                                }
                            )
                        }
                    )
                }

                // Articulated live forecast box
                if (previewFinishDateMillis != null && previewDailyPages > 0) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Ritmo previsto: $previewDailyPages págs./dia (~$estimatedMinutesPerDay/dia)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Conclusão prevista: ${TimeFormatters.formatDate(previewFinishDateMillis)} ($previewDays dias)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                if (book.dailyPageGoal > 0 || book.targetFinishDateMillis != null) {
                    TextButton(
                        onClick = { onSave(0, null) },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Remover meta deste livro")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(previewDailyPages, targetDateMillis) },
                enabled = previewDailyPages > 0 || targetDateMillis != null,
                modifier = Modifier.testTag("save_book_goal_button")
            ) {
                Text("Guardar meta")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )

    if (showDatePicker) {
        val todayUtcMidnight = remember {
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
            cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
            cal.set(java.util.Calendar.MINUTE, 0)
            cal.set(java.util.Calendar.SECOND, 0)
            cal.set(java.util.Calendar.MILLISECOND, 0)
            cal.timeInMillis
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = targetDateMillis ?: (todayUtcMidnight + 7 * 86_400_000L),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis >= todayUtcMidnight
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        val selected = datePickerState.selectedDateMillis
                        if (selected != null) {
                            targetDateMillis = selected
                            val days = TimeFormatters.daysUntil(selected, now)
                            val needed = ceil(remaining.toDouble() / days.toDouble()).toInt().coerceAtLeast(1)
                            dailyPagesText = needed.toString()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
