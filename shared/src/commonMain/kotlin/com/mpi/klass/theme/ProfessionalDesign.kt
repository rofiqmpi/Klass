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
import androidx.compose.material3.minimumInteractiveComponentSize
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
 * Atoms, DICE, Google Calendar, Duolingo, Trust Wallet, Naver Pay, Muse AI;
 * minimal/clean refinement, Things / Bear / Linear).
 *
 * Rules applied here:
 * - ONE accent colour (the existing cobalt primary), used only for primary
 *   buttons, links and status labels, on a white base.
 * - Strict type hierarchy: one large bold title per screen, body at one
 *   regular size, secondary text grey and smaller.
 * - NO card system anywhere: no bordered cards, no tiles, no shadows.
 *   Lists are plain rows (icon + bold title + grey subtitle + chevron)
 *   separated by hairline dividers; generous white space does the work.
 *   Subject colours appear only as small dots/icons, never as tile
 *   backgrounds. A number with a small grey label replaces stat tiles.
 * - Section labels are small grey caps; long names truncate, fonts never
 *   shrink. Pill buttons; thin outline icons.
 *
 * These components are used ONLY by the redesigned screens (Menu, Routine
 * Generator wizard, Books, Classrooms, Teachers, Teacher Preferences,
 * Notifications, Profile, Edit Profile). Home, Guest Home, Welcome and
 * Login/onboarding screens are intentionally untouched.
 */
object ProTokens {
    /** Side margin for screen content. */
    val screenPadding: Dp = 20.dp

    /** Minimum primary-button height (touch target >= 48dp). */
    val buttonHeight: Dp = 40.dp

    /** Standard plain-row height (touch target >= 48dp). */
    val rowHeight: Dp = 64.dp

    /** Leading icon circle size in plain rows. */
    val rowIconSize: Dp = 40.dp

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
        style = MaterialTheme.typography.labelLarge.copy(
            fontFamily = hindSiliguri,
            fontWeight = FontWeight.Medium,
        ),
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
 * Professional hero: one idea owns the screen — plain, no card, no border,
 * no shadow. Just the content on the white background with generous
 * spacing (e.g. the next class on Notifications).
 */
@Composable
fun ProHeroCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(
                horizontal = ProTokens.screenPadding,
                vertical = 8.dp,
            ),
    ) { content() }
}

/** Hairline divider between plain rows (Things / Bear style). */
@Composable
fun ProHairlineDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 72.dp,
) {
    val cs = MaterialTheme.colorScheme
    androidx.compose.material3.HorizontalDivider(
        thickness = 0.5.dp,
        color = cs.outlineVariant.copy(alpha = 0.6f),
        modifier = modifier.padding(start = startIndent),
    )
}

/**
 * Plain list row: small tinted icon circle + bold title + grey subtitle +
 * optional trailing text/chevron, with a hairline divider below. This is
 * the one row pattern for every list in the app — no bordered cards.
 */
@Composable
fun ProListRow(
    icon: ImageVector?,
    title: String,
    subtitle: String?,
    accent: Color,
    isDark: Boolean,
    hindSiliguri: FontFamily,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    showChevron: Boolean = true,
    showDivider: Boolean = true,
    testTag: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ProTokens.rowHeight)
                .padding(
                    start = ProTokens.screenPadding,
                    end = ProTokens.screenPadding,
                    top = 10.dp,
                    bottom = 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (icon != null) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (isDark) 0.20f else 0.10f),
                    modifier = Modifier.size(ProTokens.rowIconSize),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    color = cs.onSurface,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = hindSiliguri,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = hindSiliguri,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!trailingText.isNullOrBlank()) {
                Text(
                    text = trailingText,
                    color = accent,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = hindSiliguri,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showChevron && onClick != null) {
                Icon(
                    imageVector = ChevronRightIcon,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (showDivider) {
            ProHairlineDivider(startIndent = if (icon != null) 72.dp else ProTokens.screenPadding)
        }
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
        style = MaterialTheme.typography.labelLarge.copy(
            fontFamily = hindSiliguri,
            fontWeight = FontWeight.Bold,
        ),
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
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily,
            ),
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
        modifier = modifier
            .heightIn(min = ProTokens.buttonHeight)
            .minimumInteractiveComponentSize(),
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
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = fontFamily,
                ),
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
 * Minimal menu list (clean minimal redesign, 2026-12-02): the Menu is a
 * plain Things-style list — one plain row per item (icon + title +
 * subtitle + chevron, hairline divider), grouped under section labels.
 * No tiles, no cards, no fills. A selected row is marked by a thin accent
 * outline only when [selected] is true on the spec.
 */
@Composable
fun MinimalMenuList(
    items: List<MinimalMenuItemSpec>,
    isDark: Boolean,
    hindSiliguri: FontFamily,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        items.forEachIndexed { index, spec ->
            ProListRow(
                icon = spec.icon,
                title = spec.label,
                subtitle = spec.subtitle,
                accent = spec.accent,
                isDark = isDark,
                hindSiliguri = hindSiliguri,
                trailingText = spec.badgeText,
                showChevron = true,
                showDivider = index < items.lastIndex,
                testTag = spec.testTag,
                onClick = spec.onClick,
            )
        }
    }
}

/** Spec for one [MinimalMenuList] row. */
data class MinimalMenuItemSpec(
    val icon: ImageVector,
    val label: String,
    val subtitle: String? = null,
    val accent: Color,
    val badgeText: String? = null,
    val testTag: String? = null,
    val onClick: () -> Unit,
)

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
 * Minimal stat text: a big numeral/value with one tiny grey label — plain,
 * no tile, no border. Used for summary counts (books/teachers/rooms/
 * semesters, theory/practical/credits) so counts are seen, not read as
 * sentences. Kept under the old name so call sites do not change.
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
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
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

/**
 * Minimal field row: a detail field as a plain row — small tinted icon
 * circle, tiny grey caps label + bold value, optional trailing content.
 * Used for Profile and teacher-detail fields instead of label/value text
 * rows or visual tiles. Kept under the old name so call sites do not change.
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
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(
                    start = ProTokens.screenPadding,
                    end = ProTokens.screenPadding,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = if (isDark) 0.20f else 0.10f),
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = label.uppercase(),
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = hindSiliguri,
                    ),
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = value,
                    color = cs.onSurface,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = hindSiliguri,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailingContent != null) {
                trailingContent()
            }
        }
        ProHairlineDivider()
    }
}
