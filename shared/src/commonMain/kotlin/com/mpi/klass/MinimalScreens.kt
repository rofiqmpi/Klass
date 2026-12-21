package com.mpi.klass

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared building blocks for the restructured screens, in the same visual
 * language as Home/Appearance: slate surfaces, one cobalt accent, soft
 * tinted icon badges, pill chips and gentle rounded rows. Clean and
 * minimal, but warm — no bare text on a blank page.
 */

@Composable
fun MinimalScreenColumn(
    topContentPadding: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        cs.primary.copy(alpha = 0.07f),
                        cs.background,
                        cs.background,
                    ),
                ),
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .padding(top = topContentPadding),
        ) {
            content()
        }
    }
}

@Composable
fun MinimalSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    hindSiliguri: FontFamily,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        leadingIcon = {
            Text(
                text = "⌕",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = cs.primary,
            )
        },
        placeholder = {
            Text(
                text = placeholder,
                fontFamily = hindSiliguri,
                fontSize = 14.sp,
                color = cs.onSurfaceVariant,
            )
        },
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = cs.surfaceContainerLowest,
            unfocusedContainerColor = cs.surfaceContainerLowest,
            focusedBorderColor = cs.primary,
            unfocusedBorderColor = cs.outlineVariant.copy(alpha = 0.6f),
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .shadow(2.dp, RoundedCornerShape(28.dp), clip = false)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    )
}

@Composable
fun MinimalChip(
    label: String,
    selected: Boolean,
    hindSiliguri: FontFamily,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) cs.primary else cs.surfaceContainerLowest,
        contentColor = if (selected) cs.onPrimary else cs.onSurfaceVariant,
        border = if (selected) null else BorderStroke(
            1.dp,
            cs.outlineVariant.copy(alpha = 0.7f),
        ),
        shadowElevation = if (selected) 3.dp else 0.dp,
        modifier = modifier,
    ) {
        Text(
            text = label,
            fontFamily = hindSiliguri,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
        )
    }
}

@Composable
fun MinimalChipRow(
    labels: List<String>,
    selected: String,
    hindSiliguri: FontFamily,
    onSelect: (String) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 5.dp),
    ) {
        labels.forEach { label ->
            MinimalChip(
                label = label,
                selected = label == selected,
                hindSiliguri = hindSiliguri,
                onClick = { onSelect(label) },
            )
        }
    }
}

@Composable
fun MinimalSectionLabel(text: String, hindSiliguri: FontFamily) {
    val cs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 4.dp, height = 16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(cs.primary),
        )
        Text(
            text = text,
            fontFamily = hindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
        )
    }
}

/** One soft rounded row: tinted badge, title, detail, pill trailing chip. */
@Composable
fun MinimalListRow(
    title: String,
    detail: String = "",
    hindSiliguri: FontFamily,
    leadingText: String? = null,
    trailingText: String? = null,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceContainerLowest,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
        ) {
            if (leadingText != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    cs.primary.copy(alpha = 0.22f),
                                    cs.primary.copy(alpha = 0.10f),
                                ),
                            ),
                        ),
                ) {
                    Text(
                        text = leadingText,
                        fontFamily = hindSiliguri,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary,
                        maxLines = 1,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = hindSiliguri,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detail.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = detail,
                        fontFamily = hindSiliguri,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = cs.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailingText != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.primary.copy(alpha = 0.12f),
                ) {
                    Text(
                        text = trailingText,
                        fontFamily = hindSiliguri,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.primary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun MinimalEmptyText(text: String, hindSiliguri: FontFamily) {
    val cs = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            cs.primary.copy(alpha = 0.16f),
                            cs.primary.copy(alpha = 0.06f),
                        ),
                    ),
                ),
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(cs.primary.copy(alpha = 0.55f)),
            )
        }
        Text(
            text = text,
            fontFamily = hindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            color = cs.onSurfaceVariant,
        )
    }
}

@Composable
fun MinimalLoading() {
    val cs = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(cs.primary.copy(alpha = 0.08f)),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(30.dp),
                color = cs.primary,
                strokeWidth = 3.dp,
            )
        }
    }
}

@Composable
fun MinimalAccentDot(color: Color) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
fun MinimalSpacer(height: Dp = 12.dp) {
    Spacer(modifier = Modifier.height(height))
}

/**
 * Admin Settings — registration on/off.
 *
 * Two switches only: teacher registration and student registration.
 * They gate sign-up (creating a new /users document) and nothing else;
 * login for existing accounts always stays open, and admin accounts are
 * added manually in the database, never from a client toggle.
 */
@Composable
fun MinimalAdminRegistrationToggles(
    teacherRegistrationEnabled: Boolean,
    studentRegistrationEnabled: Boolean,
    enabled: Boolean,
    hindSiliguri: FontFamily,
    onTeacherRegistrationToggle: (Boolean) -> Unit,
    onStudentRegistrationToggle: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    MinimalSectionLabel(text = "Registration", hindSiliguri = hindSiliguri)
    MinimalRegistrationToggleRow(
        title = "Teacher registration",
        detail = "New teachers can create an account",
        leadingText = "T",
        checked = teacherRegistrationEnabled,
        enabled = enabled,
        hindSiliguri = hindSiliguri,
        testTag = "teacher_registration_toggle",
        onToggle = onTeacherRegistrationToggle,
    )
    MinimalRegistrationToggleRow(
        title = "Student registration",
        detail = "New students can create an account",
        leadingText = "S",
        checked = studentRegistrationEnabled,
        enabled = enabled,
        hindSiliguri = hindSiliguri,
        testTag = "student_registration_toggle",
        onToggle = onStudentRegistrationToggle,
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        MinimalAccentDot(color = cs.primary)
        Text(
            text = "Login always stays open for existing accounts.",
            fontFamily = hindSiliguri,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = cs.onSurfaceVariant,
        )
    }
}

/** One registration switch in the same soft rounded style as [MinimalListRow]. */
@Composable
fun MinimalRegistrationToggleRow(
    title: String,
    detail: String,
    leadingText: String,
    checked: Boolean,
    enabled: Boolean,
    hindSiliguri: FontFamily,
    testTag: String,
    onToggle: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceContainerLowest,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                cs.primary.copy(alpha = if (checked) 0.22f else 0.10f),
                                cs.primary.copy(alpha = 0.06f),
                            ),
                        ),
                    ),
            ) {
                Text(
                    text = leadingText,
                    fontFamily = hindSiliguri,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (checked) cs.primary else cs.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = hindSiliguri,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    fontFamily = hindSiliguri,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (checked) {
                    cs.primary.copy(alpha = 0.12f)
                } else {
                    cs.surfaceContainerHighest.copy(alpha = 0.6f)
                },
            ) {
                Text(
                    text = if (checked) "On" else "Off",
                    fontFamily = hindSiliguri,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (checked) cs.primary else cs.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag(testTag),
            )
        }
    }
}
