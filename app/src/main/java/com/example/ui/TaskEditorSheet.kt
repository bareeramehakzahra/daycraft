package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyTask
import com.example.data.DateKeyUtils
import com.example.data.TaskCategory
import com.example.data.TaskDraft
import com.example.data.TaskPriority
import com.example.data.TimeBlock
import java.util.Locale

private val DurationOptions = listOf(15L, 30L, 45L, 60L, 90L)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    editingTask: DailyTask?,
    defaultDateKey: String,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (TaskDraft) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val todayKey = remember { DateKeyUtils.todayKey() }
    val tomorrowKey = remember(todayKey) { DateKeyUtils.addDays(todayKey, 1) }

    var title by remember(editingTask) { mutableStateOf(editingTask?.title.orEmpty()) }
    var notes by remember(editingTask) { mutableStateOf(editingTask?.notes.orEmpty()) }
    var dateKey by remember(editingTask, defaultDateKey) {
        mutableStateOf(editingTask?.dateKey?.takeIf { DateKeyUtils.isValidDateKey(it) } ?: defaultDateKey)
    }
    var timeBlock by remember(editingTask) {
        mutableStateOf(editingTask?.timeBlockEnum ?: TimeBlock.MORNING)
    }
    var dueTime by remember(editingTask) { mutableStateOf(editingTask?.dueTime) }
    var durationMinutes by remember(editingTask) {
        mutableLongStateOf(editingTask?.durationMinutes ?: 30L)
    }
    var priority by remember(editingTask) {
        mutableStateOf(editingTask?.priorityEnum ?: TaskPriority.MEDIUM)
    }
    var category by remember(editingTask) {
        mutableStateOf(editingTask?.categoryEnum ?: TaskCategory.WORK)
    }
    var showTitleError by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    if (showTimePicker) {
        val initialHour = dueTime?.split(":")?.getOrNull(0)?.toIntOrNull() ?: when (timeBlock) {
            TimeBlock.MORNING -> 9
            TimeBlock.AFTERNOON -> 14
            TimeBlock.EVENING -> 19
            TimeBlock.ANYTIME -> 10
        }
        val initialMinute = dueTime?.split(":")?.getOrNull(1)?.toIntOrNull() ?: 0
        val pickerState = rememberTimePickerState(
            initialHour = initialHour,
            initialMinute = initialMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dueTime = String.format(
                            Locale.US,
                            "%02d:%02d",
                            pickerState.hour,
                            pickerState.minute
                        )
                        timeBlock = when (pickerState.hour) {
                            in 5..11 -> TimeBlock.MORNING
                            in 12..17 -> TimeBlock.AFTERNOON
                            else -> TimeBlock.EVENING
                        }
                        showTimePicker = false
                    },
                    modifier = Modifier.testTag("time_picker_confirm_button")
                ) {
                    Text(stringResource(R.string.time_picker_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.time_picker_cancel))
                }
            },
            text = { TimePicker(state = pickerState) }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Sheet Title + optional Delete icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(
                        if (editingTask == null) R.string.editor_new_task else R.string.editor_edit_task
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (editingTask != null && onDelete != null) {
                    IconButton(
                        onClick = { onDelete(editingTask.id) },
                        enabled = !isSaving,
                        modifier = Modifier.testTag("editor_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.editor_delete_task),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Title input
            OutlinedTextField(
                value = title,
                onValueChange = {
                    if (it.length <= 140) {
                        title = it
                        showTitleError = false
                    }
                },
                label = { Text(stringResource(R.string.editor_title_label)) },
                placeholder = { Text(stringResource(R.string.editor_title_placeholder)) },
                singleLine = true,
                isError = showTitleError,
                supportingText = if (showTitleError) {
                    { Text(stringResource(R.string.editor_title_error)) }
                } else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_title_input")
            )

            // Notes input
            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 500) notes = it },
                label = { Text(stringResource(R.string.editor_notes_label)) },
                placeholder = { Text(stringResource(R.string.editor_notes_placeholder)) },
                minLines = 2,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("task_notes_input")
            )

            // Date Picker Row (Quick Today/Tomorrow + Stepper)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.editor_date_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { dateKey = DateKeyUtils.addDays(dateKey, -1) },
                            modifier = Modifier.testTag("editor_prev_day_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.editor_prev_day_cd)
                            )
                        }
                        Text(
                            text = when (dateKey) {
                                todayKey -> "${stringResource(R.string.today_label)} · ${DateKeyUtils.formatShortMonthDay(dateKey)}"
                                tomorrowKey -> "${stringResource(R.string.tomorrow_label)} · ${DateKeyUtils.formatShortMonthDay(dateKey)}"
                                else -> DateKeyUtils.formatFullDateHeader(dateKey)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = { dateKey = DateKeyUtils.addDays(dateKey, 1) },
                            modifier = Modifier.testTag("editor_next_day_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.editor_next_day_cd)
                            )
                        }
                    }
                }
            }

            // Time Block Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.editor_time_block_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TimeBlock.entries.forEach { block ->
                        FilterChip(
                            selected = timeBlock == block,
                            onClick = { timeBlock = block },
                            leadingIcon = {
                                Icon(
                                    imageVector = block.icon(),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(stringResource(block.labelRes())) },
                            modifier = Modifier.testTag("editor_block_${block.name.lowercase()}")
                        )
                    }
                }
            }

            // Specific Time + Duration Row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.editor_due_time_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (dueTime != null) {
                            TextButton(
                                onClick = { dueTime = null },
                                modifier = Modifier.testTag("editor_clear_time_button")
                            ) {
                                Text(stringResource(R.string.editor_due_time_clear))
                            }
                        }
                        OutlinedButton(
                            onClick = { showTimePicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("editor_pick_time_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = dueTime?.let { DateKeyUtils.formatTimeDisplay(it) }
                                    ?: stringResource(R.string.editor_due_time_pick)
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.editor_duration_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DurationOptions.forEach { mins ->
                        FilterChip(
                            selected = durationMinutes == mins,
                            onClick = { durationMinutes = mins },
                            label = { Text(DateKeyUtils.formatDuration(mins)) },
                            modifier = Modifier.testTag("editor_duration_$mins")
                        )
                    }
                }
            }

            // Priority Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.editor_priority_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaskPriority.entries.forEach { prio ->
                        val accent = prio.accentColor()
                        FilterChip(
                            selected = priority == prio,
                            onClick = { priority = prio },
                            label = { Text(stringResource(prio.labelRes())) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.16f),
                                selectedLabelColor = accent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_priority_${prio.name.lowercase()}")
                        )
                    }
                }
            }

            // Category Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.editor_category_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TaskCategory.entries.forEach { cat ->
                        val accent = cat.accentColor()
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            leadingIcon = {
                                Icon(
                                    imageVector = cat.icon(),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(stringResource(cat.labelRes())) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.16f),
                                selectedLabelColor = accent,
                                selectedLeadingIconColor = accent
                            ),
                            modifier = Modifier.testTag("editor_category_${cat.name.lowercase()}")
                        )
                    }
                }
            }

            // Primary Submit Button
            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty() || trimmed.length > 140) {
                        showTitleError = true
                    } else {
                        onSave(
                            TaskDraft(
                                id = editingTask?.id,
                                title = trimmed,
                                notes = notes.trim().takeIf { it.isNotEmpty() },
                                dateKey = dateKey,
                                timeBlock = timeBlock,
                                dueTime = dueTime,
                                durationMinutes = durationMinutes,
                                priority = priority,
                                category = category
                            )
                        )
                    }
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("editor_submit_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = stringResource(
                            if (editingTask == null) R.string.editor_create_task
                            else R.string.editor_save_task
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
