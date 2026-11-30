package com.example.monooffice.features.suite

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.monooffice.core.database.CalendarEventEntity
import com.example.monooffice.core.database.SuiteRepository
import com.example.monooffice.core.designsystem.LocalMonoColors
import com.example.monooffice.core.designsystem.MonoCodeFont
import com.example.monooffice.core.designsystem.MonoEmptyState
import com.example.monooffice.core.designsystem.MonoSurfaceCard
import com.example.monooffice.core.designsystem.MonoTagChip
import kotlinx.coroutines.launch
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale
import java.util.UUID

private val CALENDAR_COLORS = listOf("#6B8AFF", "#45B884", "#E39B4B", "#E06C75", "#9D85FF")
private val RECURRENCE_OPTIONS = listOf("NONE", "DAILY", "WEEKLY", "MONTHLY")

@Composable
fun CalendarScreen(
    suiteRepository: SuiteRepository,
    onNavigateBack: () -> Unit
) {
    val colors = LocalMonoColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val events by suiteRepository.allEvents.collectAsStateWithLifecycle(initialValue = emptyList())

    BackHandler(onBack = onNavigateBack)

    val todayCal = remember { Calendar.getInstance() }
    var displayYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) } // 0-based
    var selectedDateIso by remember {
        mutableStateOf(
            String.format(
                Locale.US,
                "%04d-%02d-%02d",
                todayCal.get(Calendar.YEAR),
                todayCal.get(Calendar.MONTH) + 1,
                todayCal.get(Calendar.DAY_OF_MONTH)
            )
        )
    }
    var viewMode by remember { mutableStateOf("MONTH") } // MONTH, WEEK3, AGENDA
    var editingEvent by remember { mutableStateOf<CalendarEventEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var pendingReminderEvent by remember { mutableStateOf<CalendarEventEntity?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val ev = pendingReminderEvent
        pendingReminderEvent = null
        if (granted && ev != null) {
            val scheduled = CalendarReminderHelper.scheduleReminder(context, ev)
            statusBanner = if (scheduled) "Saved event & scheduled local reminder." else "Event saved."
        } else if (ev != null) {
            statusBanner = "Event saved (notification permission denied for reminder)."
        }
    }

    val exportIcsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/calendar")
    ) { uri ->
        if (uri != null) {
            val ics = IcsCodec.exportEvents(events)
            statusBanner = if (writeTextToUri(context, uri, ics)) "Exported ${events.size} event(s) to .ics." else "Export failed."
        }
    }

    val importIcsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = readTextFromUri(context, uri)
            if (raw != null) {
                val imported = IcsCodec.parseEvents(raw)
                scope.launch {
                    imported.forEach { suiteRepository.upsertEvent(it) }
                }
                statusBanner = "Imported ${imported.size} event(s) from .ics."
            } else {
                statusBanner = "Could not read .ics file."
            }
        }
    }

    val eventsByDate = remember(events) { events.groupBy { it.dateIso } }
    val week3Dates = remember(selectedDateIso) {
        val parts = selectedDateIso.split("-")
        val baseCal = Calendar.getInstance().apply {
            if (parts.size == 3) {
                set(parts[0].toIntOrNull() ?: 2026, (parts[1].toIntOrNull() ?: 1) - 1, parts[2].toIntOrNull() ?: 1)
            }
        }
        (0..2).map { offset ->
            val c = (baseCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
            String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
        }
    }
    val dayEvents = remember(events, selectedDateIso, viewMode, week3Dates) {
        when (viewMode) {
            "AGENDA" -> events
            "WEEK3" -> events.filter { it.dateIso in week3Dates }
            else -> events.filter { it.dateIso == selectedDateIso }
        }
    }

    val monthName = DateFormatSymbols(Locale.US).months[displayMonth]

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SuiteTopBar(
                title = "Mono Calendar",
                subtitle = "$monthName $displayYear • ${events.size} event(s)",
                onNavigateBack = onNavigateBack,
                backTestTag = "calendar_back_button"
            ) {
                IconButton(onClick = { importIcsLauncher.launch(arrayOf("text/calendar", "text/plain", "*/*")) }) {
                    Icon(Icons.Outlined.FileOpen, contentDescription = "Import ICS", tint = colors.primaryText)
                }
                IconButton(onClick = { exportIcsLauncher.launch("MonoCalendar.ics") }) {
                    Icon(Icons.Outlined.Download, contentDescription = "Export ICS", tint = colors.primaryText)
                }
            }

            if (statusBanner != null) {
                MonoSurfaceCard(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                    borderColor = colors.accent.copy(alpha = 0.4f)
                ) {
                    Text(statusBanner!!, style = MaterialTheme.typography.bodySmall, color = colors.primaryText, modifier = Modifier.padding(10.dp))
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                contentPadding = PaddingValues(top = 10.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    MonoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = {
                                    if (displayMonth == 0) {
                                        displayMonth = 11
                                        displayYear -= 1
                                    } else displayMonth -= 1
                                }) {
                                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous month", tint = colors.primaryText)
                                }
                                Text("$monthName $displayYear", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                                IconButton(onClick = {
                                    if (displayMonth == 11) {
                                        displayMonth = 0
                                        displayYear += 1
                                    } else displayMonth += 1
                                }) {
                                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next month", tint = colors.primaryText)
                                }
                            }

                            // Weekday headers
                            Row(modifier = Modifier.fillMaxWidth()) {
                                listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                                    Text(
                                        text = d,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            val cal = Calendar.getInstance().apply {
                                set(displayYear, displayMonth, 1)
                            }
                            val firstOffset = cal.get(Calendar.DAY_OF_WEEK) - 1
                            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                            val totalCells = ((firstOffset + daysInMonth + 6) / 7) * 7

                            for (week in 0 until (totalCells / 7)) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    for (dow in 0 until 7) {
                                        val cellIndex = week * 7 + dow
                                        val dayNum = cellIndex - firstOffset + 1
                                        if (dayNum in 1..daysInMonth) {
                                            val iso = String.format(Locale.US, "%04d-%02d-%02d", displayYear, displayMonth + 1, dayNum)
                                            val selected = iso == selectedDateIso
                                            val dayList = eventsByDate[iso].orEmpty()
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(44.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(if (selected) colors.accentSubtle else colors.surface)
                                                    .border(
                                                        width = if (selected) 1.dp else 0.dp,
                                                        color = if (selected) colors.accent else colors.surface,
                                                        shape = RoundedCornerShape(6.dp)
                                                    )
                                                    .clickable {
                                                        selectedDateIso = iso
                                                    },
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                                    ),
                                                    color = if (selected) colors.accent else colors.primaryText
                                                )
                                                if (dayList.isNotEmpty()) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        dayList.take(3).forEach { ev ->
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(5.dp)
                                                                    .clip(CircleShape)
                                                                    .background(parseHexColorSafe(ev.colorHex, colors.accent))
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f).height(44.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (viewMode) {
                                "AGENDA" -> "ALL UPCOMING AGENDA"
                                "WEEK3" -> "3-DAY TIMELINE"
                                else -> "DAY • $selectedDateIso"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = viewMode == "MONTH", onClick = { viewMode = "MONTH" }, label = { Text("Day") })
                            FilterChip(selected = viewMode == "WEEK3", onClick = { viewMode = "WEEK3" }, label = { Text("3-Day") })
                            FilterChip(selected = viewMode == "AGENDA", onClick = { viewMode = "AGENDA" }, label = { Text("Agenda") })
                        }
                    }
                }

                if (viewMode == "WEEK3") {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            week3Dates.forEach { dIso ->
                                val itemsForDay = eventsByDate[dIso].orEmpty()
                                MonoSurfaceCard(
                                    modifier = Modifier.weight(1f),
                                    borderColor = if (dIso == selectedDateIso) colors.accent else null
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(dIso.substring(5), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = colors.accent)
                                        if (itemsForDay.isEmpty()) {
                                            Text("Free", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                        } else {
                                            itemsForDay.forEach { ev ->
                                                Surface(
                                                    color = parseHexColorSafe(ev.colorHex, colors.accent).copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(6.dp),
                                                    modifier = Modifier.fillMaxWidth().clickable {
                                                        editingEvent = ev
                                                        showEditor = true
                                                    }
                                                ) {
                                                    Column(modifier = Modifier.padding(6.dp)) {
                                                        Text(ev.startTime, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoCodeFont), color = colors.secondaryText)
                                                        Text(ev.title, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, maxLines = 2)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (dayEvents.isEmpty()) {
                    item {
                        MonoEmptyState(
                            icon = Icons.Outlined.CalendarMonth,
                            title = "No events scheduled",
                            subtitle = "Create local events or import a standard .ics calendar file.",
                            actionLabel = "New Event",
                            onAction = {
                                editingEvent = null
                                showEditor = true
                            }
                        )
                    }
                } else {
                    items(dayEvents, key = { it.id }) { ev ->
                        val tagColor = parseHexColorSafe(ev.colorHex, colors.accent)
                        MonoSurfaceCard(
                            onClick = {
                                editingEvent = ev
                                showEditor = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 4.dp, height = 42.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(tagColor)
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(ev.title, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                    Text(
                                        text = "${ev.dateIso} • ${ev.startTime} - ${ev.endTime}" +
                                            if (ev.location.isNotBlank()) " • ${ev.location}" else "",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoCodeFont),
                                        color = colors.secondaryText
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MonoTagChip(label = ev.calendarName, accent = tagColor)
                                        if (ev.recurrence != "NONE") {
                                            MonoTagChip(label = ev.recurrence, accent = colors.secondaryText)
                                        }
                                    }
                                }
                                IconButton(onClick = { scope.launch { suiteRepository.deleteEvent(ev.id) } }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete event", tint = colors.secondaryText)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingEvent = null
                showEditor = true
            },
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("calendar_add_fab")
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add event")
        }
    }

    if (showEditor) {
        var title by remember { mutableStateOf(editingEvent?.title ?: "") }
        var dateIso by remember { mutableStateOf(editingEvent?.dateIso ?: selectedDateIso) }
        var startTime by remember { mutableStateOf(editingEvent?.startTime ?: "09:00") }
        var endTime by remember { mutableStateOf(editingEvent?.endTime ?: "10:00") }
        var location by remember { mutableStateOf(editingEvent?.location ?: "") }
        var calendarName by remember { mutableStateOf(editingEvent?.calendarName ?: "Personal") }
        var colorHex by remember { mutableStateOf(editingEvent?.colorHex ?: CALENDAR_COLORS.first()) }
        var recurrence by remember { mutableStateOf(editingEvent?.recurrence ?: "NONE") }
        var reminderMinutes by remember { mutableIntStateOf(editingEvent?.reminderMinutes ?: 15) }
        var description by remember { mutableStateOf(editingEvent?.description ?: "") }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editingEvent == null) "New Calendar Event" else "Edit Event") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text("Start") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = endTime, onValueChange = { endTime = it }, label = { Text("End") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = calendarName, onValueChange = { calendarName = it }, label = { Text("Calendar tag") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                    Text("COLOR TAG", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CALENDAR_COLORS.forEach { hex ->
                            Surface(
                                onClick = { colorHex = hex },
                                shape = CircleShape,
                                color = parseHexColorSafe(hex, colors.accent),
                                border = if (colorHex == hex) BorderStroke(2.dp, colors.primaryText) else null,
                                modifier = Modifier.size(28.dp)
                            ) {}
                        }
                    }
                    Text("REMINDER", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "None", 10 to "10m", 15 to "15m", 30 to "30m", 60 to "1h").forEach { (mins, lbl) ->
                            FilterChip(selected = reminderMinutes == mins, onClick = { reminderMinutes = mins }, label = { Text(lbl) })
                        }
                    }
                    Text("REPEAT", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RECURRENCE_OPTIONS.forEach { rec ->
                            FilterChip(selected = recurrence == rec, onClick = { recurrence = rec }, label = { Text(rec) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            val saved = CalendarEventEntity(
                                id = editingEvent?.id ?: UUID.randomUUID().toString(),
                                title = title.trim(),
                                description = description.trim(),
                                location = location.trim(),
                                dateIso = dateIso.trim().ifEmpty { selectedDateIso },
                                startTime = startTime.trim().ifEmpty { "09:00" },
                                endTime = endTime.trim().ifEmpty { "10:00" },
                                calendarName = calendarName.trim().ifEmpty { "Personal" },
                                colorHex = colorHex,
                                recurrence = recurrence,
                                reminderMinutes = reminderMinutes
                            )
                            scope.launch { suiteRepository.upsertEvent(saved) }
                            if (saved.reminderMinutes > 0) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    pendingReminderEvent = saved
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    val ok = CalendarReminderHelper.scheduleReminder(context, saved)
                                    statusBanner = if (ok) "Saved event & scheduled ${saved.reminderMinutes}m local reminder." else "Event saved."
                                }
                            } else {
                                CalendarReminderHelper.cancelReminder(context, saved.id)
                                statusBanner = "Event saved."
                            }
                            selectedDateIso = saved.dateIso
                            showEditor = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text("Cancel") } }
        )
    }
}
