package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CalendarDayItem
import com.example.data.DailyTask
import com.example.data.DateKeyUtils
import com.example.data.TaskCategory
import com.example.data.TimeBlock

@Composable
fun TodayScreen(
    state: TaskDashboardState,
    userFirstName: String,
    onSelectDate: (String) -> Unit,
    onJumpToToday: () -> Unit,
    onSelectCategory: (TaskCategory?) -> Unit,
    onToggleShowCompleted: () -> Unit,
    onClearCompletedForDay: () -> Unit,
    onToggleTask: (DailyTask) -> Unit,
    onEditTask: (DailyTask) -> Unit,
    onMoveToTomorrow: (DailyTask) -> Unit,
    onDeleteTask: (DailyTask) -> Unit,
    modifier: Modifier = Modifier
) {
    val collapsedBlocks = remember { mutableStateMapOf<TimeBlock, Boolean>() }
    val dayStrip = remember(state.selectedDateKey) {
        DateKeyUtils.buildSevenDayStrip(state.selectedDateKey)
    }

    val greetingRes = remember {
        when (DateKeyUtils.currentHourOfDay()) {
            in 5..11 -> R.string.greeting_morning
            in 12..17 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("today_task_list"),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Editorial Greeting & Date Header
            item(key = "header") {
                TodayEditorialHeader(
                    greeting = stringResource(greetingRes),
                    firstName = userFirstName,
                    selectedDateKey = state.selectedDateKey,
                    todayDateKey = state.todayDateKey,
                    intention = state.profile?.dailyIntention.orEmpty(),
                    onJumpToToday = onJumpToToday
                )
            }

            // 2. Interactive 7-Day Date Strip
            item(key = "date_strip") {
                SevenDayStrip(
                    days = dayStrip,
                    selectedDateKey = state.selectedDateKey,
                    taskCountByDate = state.taskCountByDate,
                    completedCountByDate = state.completedCountByDate,
                    onSelectDate = onSelectDate
                )
            }

            // 3. Daily Momentum Ring Card
            item(key = "momentum") {
                DailyMomentumCard(
                    metrics = state.dailyMetrics,
                    showCompleted = state.showCompleted,
                    onToggleShowCompleted = onToggleShowCompleted,
                    onClearCompleted = onClearCompletedForDay
                )
            }

            // 4. Category Filter Chips
            item(key = "filters") {
                CategoryFilterRow(
                    selectedCategory = state.selectedCategory,
                    onSelectCategory = onSelectCategory
                )
            }

            // 5. Empty State or Grouped Time-Block Tasks
            if (state.groupedDayTasks.isEmpty()) {
                item(key = "empty_state") {
                    val hasAnyTasksForDay = state.dailyMetrics.totalForDay > 0
                    EmptyDayCard(isFilteredOut = hasAnyTasksForDay)
                }
            } else {
                TimeBlock.entries.forEach { block ->
                    val blockTasks = state.groupedDayTasks[block].orEmpty()
                    if (blockTasks.isNotEmpty()) {
                        val isCollapsed = collapsedBlocks[block] == true
                        item(key = "section_${block.name}") {
                            TimeBlockSectionHeader(
                                block = block,
                                totalCount = blockTasks.size,
                                doneCount = blockTasks.count { it.completed },
                                isCollapsed = isCollapsed,
                                onToggleCollapse = {
                                    collapsedBlocks[block] = !isCollapsed
                                }
                            )
                        }
                        if (!isCollapsed) {
                            items(
                                items = blockTasks,
                                key = { task -> "task_${task.id.ifBlank { task.hashCode() }}" }
                            ) { task ->
                                DailyTaskCard(
                                    task = task,
                                    isTodayOrPast = task.dateKey <= state.todayDateKey,
                                    onToggle = { onToggleTask(task) },
                                    onClick = { onEditTask(task) },
                                    onMoveToTomorrow = { onMoveToTomorrow(task) },
                                    onDelete = { onDeleteTask(task) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayEditorialHeader(
    greeting: String,
    firstName: String,
    selectedDateKey: String,
    todayDateKey: String,
    intention: String,
    onJumpToToday: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (firstName.isNotBlank()) "$greeting, $firstName" else greeting,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            if (selectedDateKey != todayDateKey) {
                AssistChip(
                    onClick = onJumpToToday,
                    label = {
                        Text(
                            text = stringResource(R.string.jump_to_today),
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Today,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        leadingIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    border = null,
                    modifier = Modifier.testTag("jump_to_today_chip")
                )
            }
        }
        Text(
            text = DateKeyUtils.formatFullDateHeader(selectedDateKey),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (intention.isNotBlank()) {
            Text(
                text = "“$intention”",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SevenDayStrip(
    days: List<CalendarDayItem>,
    selectedDateKey: String,
    taskCountByDate: Map<String, Int>,
    completedCountByDate: Map<String, Int>,
    onSelectDate: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("seven_day_strip"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        days.forEach { day ->
            val selected = day.dateKey == selectedDateKey
            val count = taskCountByDate[day.dateKey] ?: 0
            val doneCount = completedCountByDate[day.dateKey] ?: 0
            val containerColor by animateColorAsState(
                targetValue = when {
                    selected -> MaterialTheme.colorScheme.primary
                    day.isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    else -> MaterialTheme.colorScheme.surface
                },
                label = "day_pill_bg"
            )
            val textColor by animateColorAsState(
                targetValue = when {
                    selected -> MaterialTheme.colorScheme.onPrimary
                    day.isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurface
                },
                label = "day_pill_fg"
            )

            Surface(
                onClick = { onSelectDate(day.dateKey) },
                shape = RoundedCornerShape(16.dp),
                color = containerColor,
                border = if (!selected) {
                    BorderStroke(
                        1.dp,
                        if (day.isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                } else null,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("day_chip_${day.dateKey}")
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = day.dayOfWeekShort.take(3),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = if (selected) 0.9f else 0.72f),
                        maxLines = 1
                    )
                    Text(
                        text = day.dayOfMonth,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    count == 0 -> Color.Transparent
                                    selected -> MaterialTheme.colorScheme.onPrimary
                                    doneCount == count -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyMomentumCard(
    metrics: DailyOverviewMetrics,
    showCompleted: Boolean,
    onToggleShowCompleted: () -> Unit,
    onClearCompleted: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = metrics.progressFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "momentum_progress"
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val arcColor = if (metrics.totalForDay > 0 && metrics.completedForDay == metrics.totalForDay) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_momentum_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Animated Progress Ring
                    Box(
                        modifier = Modifier.size(76.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 8.dp.toPx()
                            val inset = strokeWidth / 2f
                            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = arcColor,
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = "${(animatedProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.daily_progress_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(
                                R.string.tasks_completed_format,
                                metrics.completedForDay,
                                metrics.totalForDay
                            ),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AccessTime,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (metrics.remainingMinutes > 0) {
                                        stringResource(
                                            R.string.focus_left_format,
                                            DateKeyUtils.formatDuration(metrics.remainingMinutes)
                                        )
                                    } else {
                                        stringResource(R.string.all_caught_up)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (metrics.highPriorityPending > 0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.high_priority_count_format,
                                            metrics.highPriorityPending
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Utility Action Row
                if (metrics.completedForDay > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onToggleShowCompleted,
                            modifier = Modifier.testTag("toggle_show_completed_button")
                        ) {
                            Icon(
                                imageVector = if (showCompleted) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (showCompleted) R.string.toggle_completed_hide
                                    else R.string.toggle_completed_show
                                ),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        TextButton(
                            onClick = onClearCompleted,
                            modifier = Modifier.testTag("clear_completed_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.clear_done_action),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    selectedCategory: TaskCategory?,
    onSelectCategory: (TaskCategory?) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_filter_row")
    ) {
        item(key = "cat_all") {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text(stringResource(R.string.filter_all)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.onBackground,
                    selectedLabelColor = MaterialTheme.colorScheme.background
                ),
                modifier = Modifier.testTag("filter_chip_all")
            )
        }
        items(TaskCategory.entries, key = { it.name }) { category ->
            val isSelected = selectedCategory == category
            FilterChip(
                selected = isSelected,
                onClick = {
                    onSelectCategory(if (isSelected) null else category)
                },
                leadingIcon = {
                    Icon(
                        imageVector = category.icon(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(stringResource(category.labelRes())) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = category.accentColor().copy(alpha = 0.16f),
                    selectedLabelColor = category.accentColor(),
                    selectedLeadingIconColor = category.accentColor()
                ),
                modifier = Modifier.testTag("filter_chip_${category.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun TimeBlockSectionHeader(
    block: TimeBlock,
    totalCount: Int,
    doneCount: Int,
    isCollapsed: Boolean,
    onToggleCollapse: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggleCollapse)
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag("section_header_${block.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = block.icon(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(block.labelRes()),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "$doneCount/$totalCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Icon(
            imageVector = if (isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DailyTaskCard(
    task: DailyTask,
    isTodayOrPast: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onMoveToTomorrow: () -> Unit,
    onDelete: () -> Unit
) {
    val priorityColor = task.priorityEnum.accentColor()
    val categoryColor = task.categoryEnum.accentColor()
    val checkBg by animateColorAsState(
        targetValue = if (task.completed) MaterialTheme.colorScheme.secondary else Color.Transparent,
        label = "check_bg"
    )
    val checkBorder by animateColorAsState(
        targetValue = if (task.completed) MaterialTheme.colorScheme.secondary else priorityColor,
        label = "check_border"
    )

    val toggleCd = stringResource(
        if (task.completed) R.string.uncomplete_task_cd else R.string.complete_task_cd
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (task.completed) {
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            1.dp,
            if (task.completed) MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Priority accent bar
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, start = 4.dp)
                    .width(3.5.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (task.completed) MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                        else priorityColor
                    )
            )

            // Accessible 48dp custom checkbox target
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onToggle)
                    .semantics { contentDescription = toggleCd }
                    .testTag("task_checkbox_${task.id}"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = checkBg,
                    border = BorderStroke(2.dp, checkBorder),
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = task.completed,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            // Task Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 6.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.completed) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (!task.notes.isNullOrBlank()) {
                    Text(
                        text = task.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Metadata Pill Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Category badge
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = categoryColor.copy(alpha = 0.13f)
                    ) {
                        Text(
                            text = stringResource(task.categoryEnum.labelRes()),
                            style = MaterialTheme.typography.labelSmall,
                            color = categoryColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }

                    // Due time if set
                    if (!task.dueTime.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = DateKeyUtils.formatTimeDisplay(task.dueTime),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Duration
                    Text(
                        text = "· ${DateKeyUtils.formatDuration(task.durationMinutes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // High priority flag
                    if (task.priorityEnum.name == "HIGH" && !task.completed) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = stringResource(R.string.priority_high),
                            tint = priorityColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Quick Actions (Move to tomorrow / Delete)
            Column(horizontalAlignment = Alignment.End) {
                if (!task.completed && isTodayOrPast) {
                    IconButton(
                        onClick = onMoveToTomorrow,
                        modifier = Modifier.testTag("move_tomorrow_${task.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.move_to_tomorrow_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_task_${task.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.delete_task_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyDayCard(isFilteredOut: Boolean) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("empty_day_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_tasks_1796486977845),
                contentDescription = stringResource(R.string.empty_day_art_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(18.dp))
            )
            Text(
                text = stringResource(
                    if (isFilteredOut) R.string.empty_filter_title else R.string.empty_day_title
                ),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(
                    if (isFilteredOut) R.string.empty_filter_subtitle else R.string.empty_day_subtitle
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
