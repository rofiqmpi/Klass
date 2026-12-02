package com.mpi.klass.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Minimal design system for Klass.
 *
 * One restrained palette (MaterialTheme colorScheme is the base; primary cobalt
 * is the single action accent), flat surfaces, 1dp outlines, no rainbow
 * gradients and no heavy shadows. Spacing, radii and type are fixed here so
 * every screen uses the same tokens instead of inventing its own.
 *
 * Kept deliberately small: the existing Minimal* primitives in
 * UiPolishComponents (MinimalBackdrop, MinimalCardSurface, MinimalIconChip
 * label chip, MinimalSearchBar, MinimalFullScreenSheet, GoogleTopAppBar,
 * GoogleSectionHeader) stay the canonical implementations; this file only
 * adds the tokens, the shared screen transition, and the components that
 * did not exist yet.
 */
object MinimalTokens {
    // Spacing
    val spaceXs: Dp = 4.dp
    val spaceSm: Dp = 8.dp
    val spaceMd: Dp = 12.dp
    val spaceLg: Dp = 16.dp
    val spaceXl: Dp = 24.dp
    val screenPadding: Dp = 16.dp
    val cardPadding: Dp = 16.dp

    // Radii
    val cardRadius: Dp = 12.dp
    val sheetRadius: Dp = 24.dp
    val chipRadius: Dp = 20.dp

    // Motion (single source of truth for screen transitions)
    const val SCREEN_TRANSITION_MS = 280
    const val SUB_SCREEN_TRANSITION_MS = 260
    const val MICRO_TRANSITION_MS = 180

    // Typography scale (font sizes; family comes from getAppTypography)
    val titleSize = 20.sp
    val sectionTitleSize = 17.sp
    val bodySize = 14.sp
    val captionSize = 12.sp
}

/** Canonical tab order used to derive forward/back navigation direction. */
private val minimalTabOrder = listOf(
    "home", "menu", "profile", "notification", "books", "teachers",
    "classrooms", "routine_manager", "teacher_prefs", "appearance",
    "admin_signin_control", "admin_approvals",
)

/** True when moving from [initialTab] to [targetTab] is a forward (drill-in) navigation. */
fun minimalIsForwardNav(initialTab: String?, targetTab: String?): Boolean {
    val from = minimalTabOrder.indexOf(initialTab).takeIf { it >= 0 } ?: 0
    val to = minimalTabOrder.indexOf(targetTab).takeIf { it >= 0 } ?: 0
    // Unknown tabs (sub-screens, guests) are treated as forward drill-ins,
    // except an explicit return to a base tab, which is always back.
    if (targetTab == "home" || targetTab == "menu") return false
    if (initialTab == "home" || initialTab == "menu") return true
    return to >= from
}

/**
 * The ONE shared screen transition, used by every AnimatedContent that swaps
 * screens (RoleHome, GuestHome, App) and by sub-screen hosts.
 * Forward: new screen slides in from the right (+~24dp) and fades in, old
 * slides out to the left and fades out. Back: mirrored.
 * 280ms, tween with FastOutSlowInEasing.
 */
fun minimalScreenTransform(initialTab: String?, targetTab: String?): ContentTransform =
    minimalScreenTransform(minimalIsForwardNav(initialTab, targetTab))

/** Boolean overload for non-tab transitions (e.g. App-level Welcome <-> signed-in). */
fun minimalScreenTransform(forward: Boolean): ContentTransform {
    val duration = MinimalTokens.SCREEN_TRANSITION_MS
    val spec = tween<IntOffset>(duration, easing = FastOutSlowInEasing)
    val fadeSpec = tween<Float>(duration, easing = FastOutSlowInEasing)
    return if (forward) {
        (slideInHorizontally(spec) { it / 12 } + fadeIn(fadeSpec)) togetherWith
            (slideOutHorizontally(spec) { -it / 12 } + fadeOut(fadeSpec))
    } else {
        (slideInHorizontally(spec) { -it / 12 } + fadeIn(fadeSpec)) togetherWith
            (slideOutHorizontally(spec) { it / 12 } + fadeOut(fadeSpec))
    }
}

/** Sub-screen enter/exit used by KlassSubScreenHost: same slide + fade at 260ms. */
fun minimalSubScreenEnter(): EnterTransition =
    slideInHorizontally(tween<IntOffset>(MinimalTokens.SUB_SCREEN_TRANSITION_MS, easing = FastOutSlowInEasing)) { it / 12 } +
        fadeIn(tween<Float>(MinimalTokens.SUB_SCREEN_TRANSITION_MS, easing = FastOutSlowInEasing))

fun minimalSubScreenExit(): ExitTransition =
    slideOutHorizontally(tween<IntOffset>(MinimalTokens.SUB_SCREEN_TRANSITION_MS, easing = FastOutSlowInEasing)) { it / 12 } +
        fadeOut(tween<Float>(MinimalTokens.SUB_SCREEN_TRANSITION_MS, easing = FastOutSlowInEasing))

/** Flat screen background: solid Material background, no gradient. */
@Composable
fun Modifier.minimalScreenBackground(): Modifier =
    this.background(MaterialTheme.colorScheme.background)

/** Single-colour icon in a soft tinted circle — the visual anchor of minimal rows/cards. */
@Composable
fun MinimalIconBadge(
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
) {
    val cs = MaterialTheme.colorScheme
    val resolved = if (accent == Color.Unspecified) cs.primary else accent
    Box(
        modifier = modifier
            .size(size)
            .background(resolved.copy(alpha = 0.12f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolved,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Minimal section: plain transparent content with a hairline divider below.
 * No card, no border, no tile — lists use plain rows, never card surfaces.
 */
@Composable
fun MinimalCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
    ) {
        Box(modifier = Modifier.padding(MinimalTokens.cardPadding)) { content() }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = cs.outlineVariant.copy(alpha = 0.5f),
        )
    }
}

/** Minimal screen header: 20sp semibold title, optional 14sp subtitle, max 2 actions. */
@Composable
fun MinimalHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    fontFamily: FontFamily = getPlatformAppFontFamily(),
    actions: @Composable RowScope.() -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = MinimalTokens.screenPadding,
                vertical = MinimalTokens.spaceMd,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = MinimalTokens.titleSize,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(MinimalTokens.spaceXs))
                Text(
                    text = subtitle,
                    fontSize = MinimalTokens.bodySize,
                    fontFamily = fontFamily,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) { actions() }
    }
}

/** Minimal section title: 17sp semibold, 16dp horizontal padding. */
@Composable
fun MinimalSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily = getPlatformAppFontFamily(),
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = MinimalTokens.screenPadding,
                vertical = MinimalTokens.spaceSm,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            fontSize = MinimalTokens.sectionTitleSize,
            fontWeight = FontWeight.SemiBold,
            fontFamily = fontFamily,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row { trailing() }
    }
}

/** Primary action button: filled primary, 12dp corners, no shadow. */
@Composable
fun MinimalPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontFamily: FontFamily = getPlatformAppFontFamily(),
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(MinimalTokens.cardRadius),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp),
        modifier = modifier,
    ) {
        Text(
            text = text,
            fontSize = MinimalTokens.bodySize,
            fontWeight = FontWeight.SemiBold,
            fontFamily = fontFamily,
        )
    }
}

/** Quiet text button in primary colour. */
@Composable
fun MinimalTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontFamily: FontFamily = getPlatformAppFontFamily(),
) {
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Text(
            text = text,
            fontSize = MinimalTokens.bodySize,
            fontWeight = FontWeight.SemiBold,
            fontFamily = fontFamily,
        )
    }
}

/** Outlined button: 1dp outline, 12dp corners. */
@Composable
fun MinimalOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontFamily: FontFamily = getPlatformAppFontFamily(),
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(MinimalTokens.cardRadius),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Text(
            text = text,
            fontSize = MinimalTokens.bodySize,
            fontWeight = FontWeight.SemiBold,
            fontFamily = fontFamily,
        )
    }
}

/** Empty state: centred icon badge + title + caption, used by all list screens. */
@Composable
fun MinimalEmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    fontFamily: FontFamily = getPlatformAppFontFamily(),
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(MinimalTokens.spaceXl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MinimalIconBadge(icon = icon, accent = cs.primary, size = 64.dp, iconSize = 30.dp)
        Spacer(modifier = Modifier.height(MinimalTokens.spaceLg))
        Text(
            text = title,
            fontSize = MinimalTokens.sectionTitleSize,
            fontWeight = FontWeight.SemiBold,
            fontFamily = fontFamily,
            color = cs.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(MinimalTokens.spaceSm))
            Text(
                text = subtitle,
                fontSize = MinimalTokens.bodySize,
                fontFamily = fontFamily,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
