package com.example.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TimeBlock
import com.example.ui.theme.CategoryErrandsColor
import com.example.ui.theme.CategoryFocusColor
import com.example.ui.theme.CategoryHealthColor
import com.example.ui.theme.CategoryPersonalColor
import com.example.ui.theme.CategoryWorkColor
import com.example.ui.theme.PriorityHighColor
import com.example.ui.theme.PriorityLowColor
import com.example.ui.theme.PriorityMediumColor

@StringRes
fun TimeBlock.labelRes(): Int = when (this) {
    TimeBlock.MORNING -> R.string.block_morning
    TimeBlock.AFTERNOON -> R.string.block_afternoon
    TimeBlock.EVENING -> R.string.block_evening
    TimeBlock.ANYTIME -> R.string.block_anytime
}

fun TimeBlock.icon(): ImageVector = when (this) {
    TimeBlock.MORNING -> Icons.Outlined.WbSunny
    TimeBlock.AFTERNOON -> Icons.Outlined.LightMode
    TimeBlock.EVENING -> Icons.Outlined.Bedtime
    TimeBlock.ANYTIME -> Icons.Outlined.AutoAwesome
}

@StringRes
fun TaskPriority.labelRes(): Int = when (this) {
    TaskPriority.HIGH -> R.string.priority_high
    TaskPriority.MEDIUM -> R.string.priority_medium
    TaskPriority.LOW -> R.string.priority_low
}

fun TaskPriority.accentColor(): Color = when (this) {
    TaskPriority.HIGH -> PriorityHighColor
    TaskPriority.MEDIUM -> PriorityMediumColor
    TaskPriority.LOW -> PriorityLowColor
}

@StringRes
fun TaskCategory.labelRes(): Int = when (this) {
    TaskCategory.WORK -> R.string.category_work
    TaskCategory.PERSONAL -> R.string.category_personal
    TaskCategory.HEALTH -> R.string.category_health
    TaskCategory.ERRANDS -> R.string.category_errands
    TaskCategory.FOCUS -> R.string.category_focus
}

fun TaskCategory.icon(): ImageVector = when (this) {
    TaskCategory.WORK -> Icons.Outlined.WorkOutline
    TaskCategory.PERSONAL -> Icons.Outlined.PersonOutline
    TaskCategory.HEALTH -> Icons.Outlined.FavoriteBorder
    TaskCategory.ERRANDS -> Icons.Outlined.ShoppingBag
    TaskCategory.FOCUS -> Icons.Outlined.Bolt
}

fun TaskCategory.accentColor(): Color = when (this) {
    TaskCategory.WORK -> CategoryWorkColor
    TaskCategory.PERSONAL -> CategoryPersonalColor
    TaskCategory.HEALTH -> CategoryHealthColor
    TaskCategory.ERRANDS -> CategoryErrandsColor
    TaskCategory.FOCUS -> CategoryFocusColor
}
