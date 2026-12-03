package com.onlasdan.studio.ui.framework

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onlasdan.studio.R
import com.onlasdan.studio.ui.theme.AppRadius
import com.onlasdan.studio.ui.theme.FieldButtonStyle
import com.onlasdan.studio.ui.theme.FieldTitleStyle
import com.onlasdan.studio.ui.theme.HeroKickerStyle
import com.onlasdan.studio.ui.theme.HeroMetaStyle
import com.onlasdan.studio.ui.theme.HeroNumberStyle
import com.onlasdan.studio.ui.theme.LembaranFieldHairline
import com.onlasdan.studio.ui.theme.Motion
import com.onlasdan.studio.ui.theme.RowDescriptionStyle
import com.onlasdan.studio.ui.theme.RowTitleStyle
import com.onlasdan.studio.ui.theme.SheetSectionStyle
import com.onlasdan.studio.ui.theme.SheetShape
import kotlinx.coroutines.withContext

/**
 * The field status row (Shizuku or storage access) under two hairlines.
 * The app-identity header (name, "GTA · IMG · TXD", version badge) was
 * removed 2026-12-03: the user called it useless. When there is no status
 * content this renders nothing at all.
 */
@Composable
fun LembaranFieldHeader(
    modifier: Modifier = Modifier,
    statusContent: (@Composable () -> Unit)? = null
) {
    if (statusContent == null) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary)
            .statusBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = LembaranFieldHairline)
        statusContent()
        HorizontalDivider(thickness = 1.dp, color = LembaranFieldHairline)
    }
}

/**
 * One field-toned status line (permit row in the design): a quiet label and a
 * white action on the vermilion field.
 */
@Composable
fun LembaranStatusRow(
    label: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    indicatorColor: Color? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (indicatorColor != null) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(indicatorColor, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .clip(RoundedCornerShape(AppRadius.control))
                .clickable(onClick = onAction)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

// CompositionLocals for the hero-value slot roll, provided by MainActivity
// around the tab content. LocalSlotPrevText is the hero value of the tab
// being left; its default (no provider) resolves to the text being drawn,
// so a missing provider can never blank the value. LocalSlotUp is true when
// the new tab has a higher dock index (roll up) and false when it has a
// lower one (roll down).
enum class SlotSheetRole { IDLE, OUTGOING, INCOMING }

val LocalSlotPrevText = compositionLocalOf<String?> { null }
val LocalSlotPrevKicker = compositionLocalOf<String?> { null }
val LocalSlotPrevMeta = compositionLocalOf<String?> { null }
val LocalSlotUp = compositionLocalOf { true }
val LocalSlotSheetRole = compositionLocalOf { SlotSheetRole.IDLE }
val LocalSlotSheetProgress = compositionLocalOf<() -> Float> { { 1f } }

/**
 * RollingHeroText: a slot-machine roll for the hero value. The previous text
 * rolls out and the new text rolls in, one character column at a time,
 * in the direction of the tab switch (up to a higher tab, down to a
 * lower one). Columns stagger left-to-right (~28ms per column).
 *
 * Uses a single Animatable driven under Motion.FixedDurationScale (immune to
 * system animator scale = 0), read exclusively inside graphicsLayer so there
 * is zero recomposition or relayout during the roll. When idle (fromText ==
 * toText), it collapses to plain Text with no phantom space columns.
 */
@Composable
fun RollingHeroText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle,
    color: Color
) {
    val prevFromLocal = LocalSlotPrevText.current
    val rollUp = LocalSlotUp.current

    val initialFrom = if (prevFromLocal != null && prevFromLocal != text) prevFromLocal else text
    var fromText by remember { mutableStateOf(initialFrom) }
    var toText by remember { mutableStateOf(text) }
    var currentRollUp by remember { mutableStateOf(rollUp) }
    val progress = remember { Animatable(if (initialFrom != text) 0f else 1f) }

    LaunchedEffect(text) {
        if (fromText == text && toText == text) return@LaunchedEffect
        if (toText != text) {
            val oldText = toText
            progress.snapTo(0f)
            fromText = oldText
            toText = text
            currentRollUp = rollUp
        }
        val maxCols = maxOf(fromText.length, toText.length).coerceAtLeast(1)
        val colDurationMs = 460
        val staggerMs = 35
        val totalDurationMs = colDurationMs + (maxCols - 1) * staggerMs
        withContext(Motion.FixedDurationScale) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = totalDurationMs, easing = LinearEasing)
            )
        }
        fromText = text
        toText = text
    }

    if (fromText == toText) {
        Text(
            text = toText,
            style = style,
            color = color,
            modifier = modifier,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        return
    }

    val maxLen = maxOf(fromText.length, toText.length)
    val colDurationMs = 460
    val staggerMs = 35
    val totalDurationMs = (colDurationMs + (maxLen - 1) * staggerMs).coerceAtLeast(1)
    val durFrac = colDurationMs.toFloat() / totalDurationMs
    val dir = if (currentRollUp) 1f else -1f
    val slotEasing = remember { CubicBezierEasing(0.65f, 0f, 0.35f, 1f) }
    val density = LocalDensity.current
    val fallbackHeightPx = remember(style, density) {
        with(density) {
            val unit = if (style.lineHeight.isSp) style.lineHeight else style.fontSize
            unit.toPx()
        }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until maxLen) {
            val fromChar = fromText.getOrNull(i)
            val toChar = toText.getOrNull(i)
            if (fromChar == null && toChar == null) continue
            val startFrac = (i * staggerMs).toFloat() / totalDurationMs

            Box(
                modifier = Modifier.clipToBounds(),
                contentAlignment = Alignment.Center
            ) {
                if (fromChar != null) {
                    Text(
                        text = fromChar.toString(),
                        style = style,
                        color = color,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.graphicsLayer {
                            val h = if (size.height > 0f) size.height else fallbackHeightPx
                            val rawP = ((progress.value - startFrac) / durFrac).coerceIn(0f, 1f)
                            val colP = slotEasing.transform(rawP)
                            translationY = -dir * colP * h
                        }
                    )
                }
                if (toChar != null) {
                    Text(
                        text = toChar.toString(),
                        style = style,
                        color = color,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.graphicsLayer {
                            val h = if (size.height > 0f) size.height else fallbackHeightPx
                            val rawP = ((progress.value - startFrac) / durFrac).coerceIn(0f, 1f)
                            val colP = slotEasing.transform(rawP)
                            translationY = dir * (1f - colP) * h
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SlotText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle,
    color: Color
) {
    RollingHeroText(
        text = text,
        modifier = modifier,
        style = style,
        color = color
    )
}

/**
 * The white-on-vermilion hero: mono kicker, 56sp number, one-line meta.
 */
/**
 * ScrambleText: slot-machine-style character scramble for header kicker/meta.
 * Only animates when prevText is provided and differs from text (or when text
 * changes while composed). Characters lock in sequentially left-to-right.
 */
@Composable
fun ScrambleText(
    text: String,
    prevText: String?,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis
) {
    val initialActive = prevText != null && prevText != text
    var fromLen by remember { mutableStateOf(prevText?.length ?: text.length) }
    var targetText by remember { mutableStateOf(text) }
    var active by remember { mutableStateOf(initialActive) }
    val progress = remember { Animatable(if (initialActive) 0f else 1f) }

    LaunchedEffect(text) {
        if (!active && targetText == text) return@LaunchedEffect
        if (targetText != text) {
            fromLen = targetText.length
            targetText = text
            active = true
            progress.snapTo(0f)
        }
        withContext(Motion.FixedDurationScale) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 460, easing = LinearEasing)
            )
        }
        active = false
    }

    val p = progress.value
    val display = if (!active || p >= 1f) {
        targetText
    } else {
        val pool = if (targetText.all { !it.isLowerCase() }) {
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        } else {
            "abcdefghijklmnopqrstuvwxyz0123456789"
        }
        val tick = (p * 16f).toInt()
        val curLen = (fromLen + ((targetText.length - fromLen) * p)).toInt().coerceAtLeast(1)
        val len = curLen.coerceAtMost(targetText.length.coerceAtLeast(fromLen))
        buildString(len) {
            for (i in 0 until len) {
                val targetCh = targetText.getOrNull(i)
                val revealAt = 0.22f + 0.72f * (i.toFloat() / targetText.length.coerceAtLeast(1))
                if (targetCh != null && (p >= revealAt || targetCh == ' ')) {
                    append(targetCh)
                } else {
                    val idx = ((tick * 5 + i * 7) and 0x7fffffff) % pool.length
                    append(pool[idx])
                }
            }
        }
    }

    Text(
        text = display,
        style = style,
        color = color,
        modifier = modifier,
        maxLines = maxLines,
        overflow = overflow
    )
}

@Composable
fun FieldHero(
    kicker: String,
    value: String,
    meta: String,
    modifier: Modifier = Modifier
) {
    LembaranEntrance(delayMillis = 0, offsetY = 16.dp, modifier = modifier, component = "hero") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 14.dp)
        ) {
            ScrambleText(
                text = kicker,
                prevText = LocalSlotPrevKicker.current,
                style = HeroKickerStyle,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(Modifier.height(8.dp))
            RollingHeroText(
                text = value,
                style = HeroNumberStyle,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(Modifier.height(8.dp))
            ScrambleText(
                text = meta,
                prevText = LocalSlotPrevMeta.current,
                style = HeroMetaStyle,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}

/**
 * Compact field title for tool pages that do not carry a large hero number.
 */
@Composable
fun LembaranCompactFieldTitle(
    title: String,
    meta: String,
    modifier: Modifier = Modifier
) {
    LembaranEntrance(delayMillis = 0, offsetY = 16.dp, modifier = modifier, component = "title") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 14.dp)
        ) {
            Text(
                text = title,
                style = FieldTitleStyle,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = meta,
                style = HeroMetaStyle,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * The sheet that rises over the field: 24dp top corners, no shadow. The field
 * behind it is what gives the edge its weight.
 */
@Composable
fun LembaranSheet(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val role = LocalSlotSheetRole.current
    val rollProgressProvider = LocalSlotSheetProgress.current
    val rollUp = LocalSlotUp.current
    val fallbackHeightPx = with(LocalDensity.current) { 520.dp.toPx() }
    val surfaceColor = if (role == SlotSheetRole.INCOMING) Color.Transparent else MaterialTheme.colorScheme.surface

    LembaranEntrance(delayMillis = 40, offsetY = 48.dp, modifier = modifier, component = "sheet") {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SheetShape,
            color = surfaceColor,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .graphicsLayer {
                        if (role != SlotSheetRole.IDLE) {
                            val p = rollProgressProvider()
                            val h = if (size.height > 0f) size.height else fallbackHeightPx
                            val dir = if (rollUp) 1f else -1f
                            translationY = when (role) {
                                SlotSheetRole.OUTGOING -> -dir * p * h
                                SlotSheetRole.INCOMING -> dir * (1f - p) * h
                                SlotSheetRole.IDLE -> 0f
                            }
                        }
                    }
            ) {
                content()
            }
        }
    }
}

/**
 * One content row: 56dp thumbnail + title + one-line description, with an
 * optional mono trailing value. No Card, one hairline underneath.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LembaranRow(
    title: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    description: String? = null,
    meta: String? = null,
    thumbLabel: String? = null,
    thumbColor: Color = MaterialTheme.colorScheme.primary,
    thumbnail: Bitmap? = null,
    icon: ImageVector? = null,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    showDivider: Boolean = true,
    onLongClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                else Color.Transparent
            )
            .then(
                if (onClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick?.invoke() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = MaterialTheme.colorScheme.primary,
                        checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                        uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(AppRadius.thumb))
                    .background(thumbColor),
                contentAlignment = Alignment.Center
            ) {
                when {
                    thumbnail != null -> Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    icon != null -> Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )

                    thumbLabel != null -> Text(
                        text = thumbLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.48.sp
                        ),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = RowTitleStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (description != null && description.isNotBlank()) {
                    Text(
                        text = description,
                        style = RowDescriptionStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (meta != null && meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        if (showDivider) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/**
 * A settings line (the design's `.rowline`): title on the left, value or
 * control on the right, one hairline underneath. No thumbnail.
 */
@Composable
fun LembaranLineRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingText: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(onClick?.let { Modifier.clickable(onClick = it) } ?: Modifier)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null && subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else if (trailingText != null && trailingText.isNotBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }

    if (showDivider) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}
/**
 * LembaranSwitch: a toggle whose thumb is centred in the track's end
 * circle by construction. Track 52x32dp, thumb 24dp, so the gap is
 * exactly 4dp on the top, the bottom, and the outer side, both when the
 * switch is on (thumb in the right end circle) and when it is off
 * (thumb in the left end circle). The thumb slides on a damped spring
 * under Motion.FixedDurationScale, so it animates even when the system
 * animator scale is 0.
 */
@Composable
fun LembaranSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val trackWidth = 52.dp
    val trackHeight = 32.dp
    val thumbDiameter = 24.dp
    val gap = (trackHeight - thumbDiameter) / 2
    val density = LocalDensity.current
    val trackWidthPx = with(density) { trackWidth.toPx() }
    val thumbDiameterPx = with(density) { thumbDiameter.toPx() }
    val gapPx = with(density) { gap.toPx() }
    // Thumb centre x: off = left end circle centre, on = right end circle.
    val offX = gapPx + thumbDiameterPx / 2f
    val onX = trackWidthPx - gapPx - thumbDiameterPx / 2f
    val position = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) {
        withContext(Motion.FixedDurationScale) {
            position.animateTo(
                if (checked) 1f else 0f,
                spring(dampingRatio = 0.9f, stiffness = 500f)
            )
        }
    }
    val thumbCenterX = offX + (onX - offX) * position.value
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(RoundedCornerShape(50))
            .background(if (checked) scheme.primary else scheme.surfaceVariant)
            .clickable(onClick = { onCheckedChange(!checked) }),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { translationX = thumbCenterX - trackWidthPx / 2f }
                .size(thumbDiameter)
                .clip(CircleShape)
                .background(if (checked) scheme.onPrimary else scheme.outline)
        )
    }
}


/** Mono, tracked, uppercase section label inside the sheet. */
@Composable
fun LembaranSectionHeader(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(),
        style = SheetSectionStyle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(top = 14.dp, bottom = 2.dp)
    )
}

/** The design's full-width vermilion action button on the sheet. */
@Composable
fun LembaranActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp),
        shape = RoundedCornerShape(AppRadius.button),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        contentPadding = PaddingValues(vertical = 13.dp)
    ) {
        Text(text = text, style = FieldButtonStyle)
    }
}

/** Empty sheet content: a single thumbnail-sized mark, copy and one action. */
@Composable
fun LembaranEmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    thumbLabel: String = "IMG",
    thumbColor: Color = MaterialTheme.colorScheme.primary,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(AppRadius.thumb))
                .background(thumbColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = thumbLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                shape = RoundedCornerShape(AppRadius.control)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
