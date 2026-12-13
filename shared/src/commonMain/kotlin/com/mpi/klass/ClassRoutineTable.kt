package com.mpi.klass

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class RoutineSlot(
    val time: String = "",
    val subject: String = "",
    val code: String = "",
    val room: String = "",
)

data class DayRoutineConfig(
    val name: String,
    val rowCount: Int,
)

private fun Modifier.verticalDayText(): Modifier = this.layout { measurable, constraints ->
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = 0,
            maxWidth = constraints.maxHeight,
            minHeight = 0,
            maxHeight = constraints.maxWidth,
        )
    )
    layout(placeable.height, placeable.width) {
        placeable.placeRelativeWithLayer(
            x = -(placeable.width - placeable.height) / 2,
            y = -(placeable.height - placeable.width) / 2,
            layerBlock = {
                rotationZ = -90f
            }
        )
    }
}

@Composable
fun ClassRoutineTable(
    hindSiliguri: FontFamily,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    entries: List<RoutineEntry> = emptyList(),
    periodsPerDay: Int = 7,
    shift: String = RoutineRules.SHIFT_1,
    config: RoutineConfig = RoutineConfig(),
    showGroupOrRoomHint: Boolean = false,
    onSlotClick: ((RoutineEntry) -> Unit)? = null,
) {
    // Web medium/wide: routin-style table; phone web + Android keep mobile UI.
    if (isWebPlatform && LocalKlassLayoutClass.current != KlassLayoutClass.PHONE) {
        WebRoutineTable(modifier, entries, periodsPerDay, shift, config, onSlotClick)
        return
    }
    val cs = MaterialTheme.colorScheme
    val routineAccent = com.mpi.klass.theme.KlassFeaturePalette.routine(isDark)
    val labAccent = com.mpi.klass.theme.KlassFeaturePalette.teaching(isDark)
    val dayHeaderBg = routineAccent.softTint.copy(alpha = if (isDark) 0.34f else 0.16f)
    val dayHeaderFg = routineAccent.primary
    val headerBg = if (isDark) cs.surfaceContainerHigh.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.88f)
    val headerTextColor = cs.onSurfaceVariant
    val theoryCellBg = if (isDark) cs.surfaceContainerLow.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.86f)
    val practicalCellBg = labAccent.softTint.copy(alpha = if (isDark) 0.28f else 0.15f)
    val practicalBorderCol = labAccent.borderTint
    val emptyCellBg = if (isDark) cs.surfaceContainerLow.copy(alpha = 0.42f) else cs.surfaceContainer
    val gapThickness = 3.dp
    val cellShape = RoundedCornerShape(7.dp)

    val colDayWeight = 0.65f
    val colTimeWeight = 1.50f
    val colSubjectWeight = 2.70f
    val colCodeWeight = 0.95f
    val colRoomWeight = 0.95f
    val totalDataWeight = colTimeWeight + colSubjectWeight + colCodeWeight + colRoomWeight

    val entriesByDay = remember(entries) {
        entries.groupBy { it.day.trim().lowercase() }
            .mapValues { (_, list) -> list.sortedBy { it.periodIndex } }
    }

    val defaultRowCounts = remember { listOf(4, 4, 3, 5, 4) }

    val days = remember(entriesByDay, entries.isEmpty()) {
        RoutineRules.WORKING_DAYS.mapIndexed { idx, dayName ->
            val daySlots = entriesByDay[dayName.lowercase()] ?: emptyList()
            val count = if (entries.isEmpty()) {
                defaultRowCounts.getOrElse(idx) { 4 }
            } else {
                daySlots.size.coerceAtLeast(3)
            }
            DayRoutineConfig(dayName, count)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("routine_table"),
        verticalArrangement = Arrangement.spacedBy(gapThickness),
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.75f),
            horizontalArrangement = Arrangement.spacedBy(gapThickness),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoutineHeaderCell("Day", colDayWeight, dayHeaderBg, dayHeaderFg, hindSiliguri, cellShape)
            RoutineHeaderCell("Time", colTimeWeight, headerBg, headerTextColor, hindSiliguri, cellShape)
            RoutineHeaderCell("Subject", colSubjectWeight, headerBg, headerTextColor, hindSiliguri, cellShape)
            RoutineHeaderCell("Code", colCodeWeight, headerBg, headerTextColor, hindSiliguri, cellShape)
            RoutineHeaderCell("Room", colRoomWeight, headerBg, headerTextColor, hindSiliguri, cellShape)
        }

        days.forEachIndexed { dayIndex, dayConfig ->
            val dayWeight = dayConfig.rowCount.toFloat()
            val dayEntries = entriesByDay[dayConfig.name.lowercase()] ?: emptyList()
            val dayAccent = com.mpi.klass.theme.dayPaletteAt(dayIndex, isDark)
            val dayBadgeBg = dayAccent.softTint.copy(alpha = if (isDark) 0.32f else 0.16f)
            val dayBadgeFg = dayAccent.primary

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(dayWeight),
                horizontalArrangement = Arrangement.spacedBy(gapThickness),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Day column card with distinct sun-thu rainbow semantic color
                Surface(
                    modifier = Modifier
                        .weight(colDayWeight)
                        .fillMaxHeight(),
                    shape = cellShape,
                    color = dayBadgeBg,
                    border = BorderStroke(0.75.dp, dayAccent.borderTint),
                    shadowElevation = 0.dp,
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = dayConfig.name.uppercase(),
                            color = dayBadgeFg,
                            fontSize = 10.sp,
                            letterSpacing = 0.6.sp,
                            fontFamily = hindSiliguri,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.verticalDayText(),
                        )
                    }
                }

                // Periods Column
                Column(
                    modifier = Modifier
                        .weight(totalDataWeight)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(gapThickness),
                ) {
                    for (rowIndex in 0 until dayConfig.rowCount) {
                        val entry = dayEntries.getOrNull(rowIndex)
                        val slotData = if (entry != null) {
                            val timeText = if (entry.startTime.isNotBlank() && entry.endTime.isNotBlank()) {
                                "${entry.startTime.replace(" AM", "").replace(" PM", "")}-${entry.endTime}"
                            } else {
                                ""
                            }
                            val subjText = if (showGroupOrRoomHint) {
                                "${entry.subjectTitle} (${entry.department} ${entry.group})"
                            } else {
                                entry.subjectTitle
                            }
                            RoutineSlot(
                                time = timeText,
                                subject = subjText,
                                code = entry.subjectCode,
                                room = entry.roomNumber,
                            )
                        } else {
                            RoutineSlot()
                        }

                        val isPractical = entry?.isPractical == true
                        val rowBg = when {
                            entry == null -> emptyCellBg
                            isPractical -> practicalCellBg
                            else -> theoryCellBg
                        }
                        val cellBorder = when {
                            entry == null -> BorderStroke(0.5.dp, cs.outlineVariant.copy(alpha = 0.48f))
                            isPractical -> BorderStroke(0.75.dp, practicalBorderCol)
                            else -> BorderStroke(0.5.dp, cs.outlineVariant.copy(alpha = 0.48f))
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .then(
                                    if (entry != null && onSlotClick != null) {
                                        Modifier.clickable { onSlotClick(entry) }
                                    } else {
                                        Modifier
                                    }
                                ),
                            horizontalArrangement = Arrangement.spacedBy(gapThickness),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RoutineDataCell(
                                text = slotData.time,
                                weight = colTimeWeight,
                                bg = rowBg,
                                border = cellBorder,
                                textColor = cs.onSurfaceVariant,
                                hindSiliguri = hindSiliguri,
                                shape = cellShape,
                                singleLineClip = true,
                            )
                            RoutineDataCell(
                                text = slotData.subject,
                                weight = colSubjectWeight,
                                bg = rowBg,
                                border = cellBorder,
                                textColor = if (isPractical) labAccent.primary else cs.onSurface,
                                fontWeight = if (isPractical) FontWeight.Bold else FontWeight.Medium,
                                hindSiliguri = hindSiliguri,
                                shape = cellShape,
                                singleLineClip = false,
                            )
                            RoutineDataCell(
                                text = slotData.code,
                                weight = colCodeWeight,
                                bg = rowBg,
                                border = cellBorder,
                                textColor = cs.onSurfaceVariant,
                                hindSiliguri = hindSiliguri,
                                shape = cellShape,
                                singleLineClip = true,
                            )
                            RoutineDataCell(
                                text = slotData.room,
                                weight = colRoomWeight,
                                bg = rowBg,
                                border = cellBorder,
                                textColor = if (entry != null) dayAccent.primary else cs.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                hindSiliguri = hindSiliguri,
                                shape = cellShape,
                                singleLineClip = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.RoutineHeaderCell(
    label: String,
    weight: Float,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    hindSiliguri: FontFamily,
    shape: RoundedCornerShape,
) {
    Surface(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight(),
        shape = shape,
        color = bg,
        shadowElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = fg,
                fontSize = 11.sp,
                fontFamily = hindSiliguri,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.RoutineDataCell(
    text: String,
    weight: Float,
    bg: androidx.compose.ui.graphics.Color,
    border: BorderStroke?,
    textColor: androidx.compose.ui.graphics.Color,
    hindSiliguri: FontFamily,
    shape: RoundedCornerShape,
    singleLineClip: Boolean,
    fontWeight: FontWeight = FontWeight.Normal,
) {
    Surface(
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight(),
        shape = shape,
        color = bg,
        border = border,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = if (singleLineClip) 1.dp else 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                fontSize = 9.5.sp,
                fontFamily = hindSiliguri,
                fontWeight = fontWeight,
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = !singleLineClip,
                overflow = if (singleLineClip) TextOverflow.Clip else TextOverflow.Ellipsis,
            )
        }
    }
}

// ── Web (medium/wide) routine table ─────────────────────────────────────────
// Facebook-style polished card: institute/department/group headings, one
// bordered table with Day/Time + period columns, subject cells, muted "X"
// for empty periods, multi-period classes merged, today's row highlighted.
// Data comes from the app's own published routine entries; when nothing is
// published yet (Firestore routines/master_6m_published does not exist), the
// institute's current CST 4/1 Group A routine from the user's routin site is
// shown instead of an all-X grid. As soon as a routine is published in the
// app, the published entries replace this fallback automatically.
private fun webFallbackRoutineEntries(): List<RoutineEntry> {
    // day, periodIndex, subject, code, teacher, room, span
    val rows = listOf(
        listOf("Sunday", "0", "Environmental Studies", "29041", "Ajoy Sir", "231", "1"),
        listOf("Sunday", "1", "Computer Peripherals", "28543", "Fatema mem", "231", "1"),
        listOf("Sunday", "2", "Data Structure", "28542", "Saki mem", "231", "1"),
        listOf("Sunday", "3", "Web Development-1", "28544", "Atiqul Islam", "SWL", "2"),
        listOf("Sunday", "5", "Business Communication", "28831", "Anzumanara mem", "231", "1"),
        listOf("Monday", "1", "Web Development-1", "28544", "Atiqul Islam", "231", "1"),
        listOf("Monday", "2", "Data Structure", "28542", "Saki mem", "MAPP", "2"),
        listOf("Monday", "4", "Computer Peripherals", "28543", "Fatema mem", "231", "1"),
        listOf("Monday", "5", "Environmental Studies", "29041", "Ajoy Sir", "232", "2"),
        listOf("Tuesday", "0", "Java Programming", "28541", "Rakibul Hasan", "NWL", "2"),
        listOf("Tuesday", "2", "Data Structure", "28542", "Saki mem", "SWL", "1"),
        listOf("Tuesday", "3", "Digital Electronics-2", "26841", "Azizul Haque", "MDEL", "2"),
        listOf("Tuesday", "5", "Computer Peripherals", "28543", "Fatema mem", "231", "1"),
        listOf("Wednesday", "0", "Java Programming", "28541", "Rakibul Hasan", "232", "1"),
        listOf("Wednesday", "1", "Digital Electronics-2", "26841", "Azizul Haque", "232", "1"),
        listOf("Wednesday", "2", "Environmental Studies", "29041", "Ajoy Sir", "232", "1"),
        listOf("Wednesday", "3", "Computer Peripherals", "28543", "Fatema mem", "HWL", "2"),
        listOf("Thursday", "0", "Business Communication", "28831", "Anzumanara mem", "231", "1"),
        listOf("Thursday", "1", "Java Programming", "28541", "Rakibul Hasan", "231", "1"),
        listOf("Thursday", "2", "Web Development-1", "28544", "Atiqul Islam", "SWL", "2"),
        listOf("Thursday", "4", "Digital Electronics-2", "26841", "Azizul Haque", "231", "1"),
    )
    val out = mutableListOf<RoutineEntry>()
    for (r in rows) {
        val span = r[6].toInt()
        for (i in 0 until span) {
            out += RoutineEntry(
                id = "web_fallback_${r[0]}_${r[1].toInt() + i}",
                day = r[0],
                periodIndex = r[1].toInt() + i,
                shift = RoutineRules.SHIFT_1,
                department = "CST",
                semester = "৪র্থ সেমিস্টার",
                group = "Group A",
                subjectCode = r[3],
                subjectTitle = r[2],
                teacherName = r[4],
                roomNumber = r[5],
            )
        }
    }
    return out
}

@Composable
private fun WebRoutineTable(
    modifier: Modifier,
    entries: List<RoutineEntry>,
    periodsPerDay: Int,
    shift: String,
    config: RoutineConfig,
    onSlotClick: ((RoutineEntry) -> Unit)?,
) {
    val border = Color(0xFFE4E6EB)
    val ink = Color(0xFF050505)
    val cellInk = Color(0xFF1C1E21)
    val grey = Color(0xFF65676B)
    val fbBlue = Color(0xFF1877F2)
    val effectiveEntries = remember(entries) {
        if (entries.isEmpty()) webFallbackRoutineEntries() else entries
    }
    val first = effectiveEntries.firstOrNull()
    val departmentName = when (first?.department?.trim()?.uppercase()) {
        "CST" -> "Computer Science & Technology"
        "CT" -> "Civil Technology"
        "ET" -> "Electrical Technology"
        "MT" -> "Mechanical Technology"
        "PT" -> "Power Technology"
        "ENT" -> "Electronics Technology"
        "EMT" -> "Electromedical Technology"
        else -> first?.department.orEmpty()
    }
    val semNum = first?.semester?.let { RoutineRules.semesterNumber(it) }
    val groupLabel = listOfNotNull(
        semNum?.let { "$it/1" },
        first?.department?.takeIf { it.isNotBlank() },
        first?.group?.removePrefix("Group ")?.trim()?.takeIf { it.isNotBlank() },
    ).joinToString("-").replaceFirst("-", "/")
    val ordinals = listOf("1st", "2nd", "3rd", "4th", "5th", "6th", "7th", "8th", "9th", "10th")
    val entriesByDay = remember(effectiveEntries) {
        effectiveEntries.groupBy { it.day.trim().lowercase() }
            .mapValues { (_, list) -> list.associateBy { it.periodIndex } }
    }
    val todayName = remember { currentDayNameEnglish() }

    Surface(
        color = Color.White.copy(alpha = 0.97f),
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 2.dp,
        modifier = modifier.testTag("web_routine_table"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Mymensingh Polytechnic Institute",
                color = ink, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (departmentName.isNotBlank()) {
                Text(
                    text = departmentName,
                    color = fbBlue, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Row(
                modifier = Modifier.padding(top = 6.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (groupLabel.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(fbBlue.copy(alpha = 0.12f))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = groupLabel,
                            color = fbBlue, fontSize = 14.sp,
                            fontWeight = FontWeight.Bold, maxLines = 1,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = "Class Routine",
                    color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .border(1.dp, border, RoundedCornerShape(14.dp)),
            ) {
                // Header row: fixed height so every cell lines up evenly
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(fbBlue),
                ) {
                    WebRoutineCell(
                        text = "Day/Time", weight = 0.95f, bg = fbBlue,
                        border = border, ink = Color.White, bold = true,
                        fontSize = 14f,
                    )
                    for (period in 0 until periodsPerDay) {
                        val (start, end) = RoutineRules.periodTimeRange(shift, period, config)
                        WebRoutineCell(
                            text = "${ordinals.getOrElse(period) { "${period + 1}th" }}\n$start–$end",
                            weight = 1f, bg = fbBlue,
                            border = border, ink = Color.White, bold = true,
                            fontSize = 13f,
                        )
                    }
                }
                RoutineRules.WORKING_DAYS.forEachIndexed { dayIndex, day ->
                    val dayEntries = entriesByDay[day.lowercase()] ?: emptyMap()
                    val isToday = day.equals(todayName, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        WebRoutineCell(
                            text = if (isToday) "$day\n• Today" else day,
                            weight = 0.95f,
                            bg = if (isToday) fbBlue else Color(0xFFF0F2F5),
                            border = border,
                            ink = if (isToday) Color.White else cellInk,
                            bold = true, fillHeight = true, fontSize = 14f,
                        )
                        var period = 0
                        while (period < periodsPerDay) {
                            val entry = dayEntries[period]
                            if (entry == null) {
                                WebRoutineCell(
                                    text = "X", weight = 1f,
                                    bg = if (isToday) Color(0xFFEFF6FF)
                                        else if (dayIndex % 2 == 0) Color.White
                                        else Color(0xFFF8FAFC),
                                    border = border, ink = grey.copy(alpha = 0.55f),
                                    fillHeight = true, fontSize = 15f,
                                )
                                period++
                            } else {
                                var span = 1
                                while (period + span < periodsPerDay) {
                                    val next = dayEntries[period + span] ?: break
                                    if (next.subjectCode == entry.subjectCode &&
                                        next.subjectTitle == entry.subjectTitle &&
                                        next.teacherName == entry.teacherName &&
                                        next.roomNumber == entry.roomNumber
                                    ) span++ else break
                                }
                                val lines = listOf(
                                    entry.subjectTitle,
                                    if (entry.subjectCode.isNotBlank()) "(${entry.subjectCode})" else "",
                                    entry.teacherName,
                                    entry.roomNumber,
                                ).filter { it.isNotBlank() }
                                WebRoutineCell(
                                    text = lines.joinToString("\n"),
                                    weight = span.toFloat(),
                                    bg = if (isToday) Color(0xFFEFF6FF)
                                        else if (dayIndex % 2 == 0) Color.White
                                        else Color(0xFFF8FAFC),
                                    border = border, ink = cellInk, fillHeight = true,
                                    fontSize = 13.5f,
                                    onClick = onSlotClick?.let { cb -> { cb(entry) } },
                                )
                                period += span
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.WebRoutineCell(
    text: String,
    weight: Float,
    bg: Color,
    border: Color,
    ink: Color,
    bold: Boolean = false,
    fillHeight: Boolean = false,
    fontSize: Float = 14f,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .weight(weight)
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier.fillMaxHeight())
            .background(bg)
            .border(0.5.dp, border)
            .then(
                if (onClick != null) Modifier.clickable { onClick() } else Modifier
            )
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = ink,
            fontSize = fontSize.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            lineHeight = (fontSize + 4).sp,
            softWrap = true,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
