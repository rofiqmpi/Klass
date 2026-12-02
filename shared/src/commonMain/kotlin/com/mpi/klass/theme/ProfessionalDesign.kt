package com.mpi.klass.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Professional design tokens and components (Mobbin research, 2026-12-02:
 * Atoms, DICE, Google Calendar, Duolingo, Trust Wallet, Naver Pay, Muse AI).
 *
 * Rules applied here:
 * - ONE accent colour (the existing cobalt primary), used only for primary
 *   buttons, links and status labels, on a near-white base.
 * - Strict type hierarchy: one large bold title per screen, body at one
 *   regular size, secondary text grey and smaller.
 * - Soft large-radius cards (20–24dp), pill buttons, thin outline icons.
 * - Section labels are small grey caps; lists are icon + bold title +
 *   grey subtitle + chevron; long names truncate, fonts never shrink.
 * - Restraint: one card or one message owns the screen at a time.
 *
 * These components are used ONLY by the redesigned screens (Menu, Routine
 * Generator wizard, Books, Classrooms, Teachers, Teacher Preferences,
 * Notifications, Profile, Edit Profile). Home, Guest Home, Welcome and
 * Login/onboarding screens are intentionally untouched.
 */
object ProTokens {
    /** Side margin for screen content. */
    val screenPadding: Dp = 20.dp

    /** Standard card radius. */
    val cardRadius: Dp = 20.dp

    /** Hero card radius. */
    val heroRadius: Dp = 24.dp

    /** Card inner padding. */
    val cardPadding: Dp = 16.dp

    /** Hero card inner padding. */
    val heroPadding: Dp = 20.dp

    /** Minimum primary-button height (touch target >= 48dp). */
    val buttonHeight: Dp = 52.dp

    val titleSize = 24.sp
    val sectionLabelSize = 12.sp
    val bodySize = 15.sp
    val subtitleSize = 13.sp
}

/**
 * Professional section label: small grey caps, per the Mobbin list pattern
 * ("Unscheduled", "Tokens", "HOUSEWORK"). Drop-in replacement for
 * GoogleSectionHeader on redesigned screens; the [accent] argument is kept
 * for call-site compatibility and is intentionally not used — section labels
 * are always neutral grey.
 */
@Composable
fun ProSectionLabel(
    title: String,
    hindSiliguri: FontFamily,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") accent: Color = MaterialTheme.colorScheme.primary,
) {
    Text(
        text = title.uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = ProTokens.sectionLabelSize,
        fontFamily = hindSiliguri,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = ProTokens.screenPadding,
                vertical = 12.dp,
            ),
    )
}

/**
 * Professional hero card: one idea owns the screen. 24dp radius, generous
 * padding, flat surface with a 1dp outline. Used for the single hero per
 * screen (e.g. the next class on Notifications).
 */
@Composable
fun ProHeroCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        shape = RoundedCornerShape(ProTokens.heroRadius),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.padding(ProTokens.heroPadding)) { content() }
    }
}

/** Small grey caps label used inside hero cards ("NEXT CLASS", "TODAY"). */
@Composable
fun ProHeroLabel(
    text: String,
    hindSiliguri: FontFamily,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    Text(
        text = text.uppercase(),
        color = accent,
        fontSize = ProTokens.sectionLabelSize,
        fontFamily = hindSiliguri,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * Professional primary button: full-width pill in the single cobalt accent,
 * 52dp tall, disabled until the form is valid. Replaces rectangular
 * 12–16dp buttons on redesigned screens.
 */
@Composable
fun ProPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontFamily: FontFamily = getPlatformAppFontFamily(),
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp),
        modifier = modifier.heightIn(min = ProTokens.buttonHeight),
    ) {
        Text(
            text = text,
            fontSize = ProTokens.bodySize,
            fontWeight = FontWeight.SemiBold,
            fontFamily = fontFamily,
        )
    }
}

/**
 * Professional tonal button: grey pill for secondary / cancel actions
 * (Muse AI pattern: half-width Deny grey / Allow blue).
 */
@Composable
fun ProTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontFamily: FontFamily = getPlatformAppFontFamily(),
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = cs.surfaceContainerHigh,
        border = BorderStroke(1.dp, cs.outlineVariant),
        shadowElevation = 0.dp,
        modifier = modifier.heightIn(min = ProTokens.buttonHeight),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                fontSize = ProTokens.bodySize,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily,
                color = cs.onSurface,
            )
        }
    }
}

/** One hero title row: large bold title + one grey subtitle line. */
@Composable
fun ProHeroTitle(
    title: String,
    subtitle: String? = null,
    hindSiliguri: FontFamily = getPlatformAppFontFamily(),
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = cs.onSurface,
            fontSize = ProTokens.titleSize,
            fontFamily = hindSiliguri,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = cs.onSurfaceVariant,
                fontSize = ProTokens.subtitleSize,
                fontFamily = hindSiliguri,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/**
 * Visual launcher tile (visual redesign, 2026-12-02): the screen owns a
 * big pastel-tinted tile with a LARGE icon and a one/two-word bold label —
 * not a text row. Used for the Menu grid and other launcher-style grids.
 * The tile itself is the touch target (>= 48dp in both dimensions).
 */
@Composable
fun VisualTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    isDark: Boolean,
    hindSiliguri: FontFamily,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(ProTokens.cardRadius),
        color = accent.copy(alpha = if (isDark) 0.16f else 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (isDark) 0.35f else 0.22f)),
        shadowElevation = 0.dp,
        modifier = modifier
            .height(116.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (badgeText != null) {
                Surface(
                    shape = CircleShape,
                    color = accent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                ) {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = hindSiliguri,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(36.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = label,
                    color = cs.onSurface,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = hindSiliguri,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Visual icon chip: a tiny tinted pill with an icon + one short label.
 * Status, department, shift and room are shown as chips — never as
 * "A • B • C" text lines.
 */
@Composable
fun VisualIconChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    isDark: Boolean,
    hindSiliguri: FontFamily,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.18f else 0.10f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f)),
        shadowElevation = 0.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = hindSiliguri,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Visual stat tile: a big numeral/value with an icon and one tiny label.
 * Used for summary rows (books/teachers/rooms/semesters, theory/practical/
 * credits) so counts are seen, not read as sentences.
 */
@Composable
fun VisualStatTile(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    isDark: Boolean,
    hindSiliguri: FontFamily,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(ProTokens.cardRadius),
        color = accent.copy(alpha = if (isDark) 0.16f else 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (isDark) 0.35f else 0.22f)),
        shadowElevation = 0.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = value,
                color = cs.onSurface,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = hindSiliguri,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                color = cs.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = hindSiliguri,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Visual field tile: a detail field shown as a small visual card — big
 * icon in a pastel circle, tiny grey caps label, bold value. Used for
 * Profile and teacher-detail fields instead of label/value text rows.
 */
@Composable
fun VisualFieldTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    isDark: Boolean,
    hindSiliguri: FontFamily,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        shape = RoundedCornerShape(ProTokens.cardRadius),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        shadowElevation = 0.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (isDark) 0.20f else 0.12f),
                    border = BorderStroke(0.75.dp, accent.copy(alpha = 0.35f)),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                if (trailingContent != null) {
                    Box(modifier = Modifier.padding(top = 2.dp)) { trailingContent() }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label.uppercase(),
                    color = cs.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = hindSiliguri,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = value,
                    color = cs.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = hindSiliguri,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Visual grid of [VisualTile]s: two columns of large icon tiles with
 * 12dp gaps. Used by the Menu (and any launcher-style screen).
 */
@Composable
fun VisualTileGrid(
    tiles: List<VisualTileSpec>,
    isDark: Boolean,
    hindSiliguri: FontFamily,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        tiles.chunked(2).forEach { rowTiles ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                rowTiles.forEach { spec ->
                    VisualTile(
                        icon = spec.icon,
                        label = spec.label,
                        accent = spec.accent,
                        isDark = isDark,
                        hindSiliguri = hindSiliguri,
                        badgeText = spec.badgeText,
                        testTag = spec.testTag,
                        onClick = spec.onClick,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowTiles.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Spec for one [VisualTile] inside a [VisualTileGrid]. */
data class VisualTileSpec(
    val icon: ImageVector,
    val label: String,
    val accent: Color,
    val badgeText: String? = null,
    val testTag: String? = null,
    val onClick: () -> Unit,
)
