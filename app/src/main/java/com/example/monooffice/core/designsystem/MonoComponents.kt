package com.example.monooffice.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun MonoSurfaceCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalMonoColors.current
    val style = LocalMonoStyle.current
    val bg = if (elevated) colors.elevatedSurface else colors.surface
    val shape = RoundedCornerShape(style.cardRadius)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = bg,
        tonalElevation = if (elevated) 2.dp else 0.dp,
        border = BorderStroke(1.dp, borderColor ?: colors.border)
    ) {
        Column(content = content)
    }
}

@Composable
fun MonoLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 30.dp
) {
    val colors = LocalMonoColors.current
    val style = LocalMonoStyle.current
    val shape = RoundedCornerShape(style.buttonRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(colors.elevatedSurface, colors.accentSubtle)
                )
            )
            .border(1.dp, colors.borderStrong, shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "M",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = MonoDisplayFont
            ),
            color = colors.primaryText
        )
    }
}

@Composable
fun MonoTagChip(
    label: String,
    accent: Color? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalMonoColors.current
    val style = LocalMonoStyle.current
    val fg = accent ?: colors.secondaryText
    val chipRadius = (style.buttonRadius * 0.7f).coerceAtLeast(3.dp)
    val shape = RoundedCornerShape(chipRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(fg.copy(alpha = 0.13f))
            .border(1.dp, fg.copy(alpha = 0.28f), shape)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MonoOfflineBadge(modifier: Modifier = Modifier) {
    val colors = LocalMonoColors.current
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(colors.elevatedSurface)
            .border(1.dp, colors.borderStrong, CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .semantics { contentDescription = "100 percent local offline storage mode" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = colors.success,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = "LOCAL ONLY",
            style = MaterialTheme.typography.labelSmall,
            color = colors.primaryText
        )
    }
}

@Composable
fun MonoToolbarToggle(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val colors = LocalMonoColors.current
    val style = LocalMonoStyle.current
    val bg = if (selected) colors.accentSubtle else Color.Transparent
    val fg = if (selected) colors.accent else colors.primaryText
    val borderColor = if (selected) colors.accent.copy(alpha = 0.45f) else Color.Transparent
    val shape = RoundedCornerShape(style.buttonRadius)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun MonoEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actionTestTag: String = "empty_state_action",
    @DrawableRes illustrationResId: Int? = null
) {
    val colors = LocalMonoColors.current
    val style = LocalMonoStyle.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (illustrationResId != null) {
            Box(
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .fillMaxWidth(0.65f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(style.cardRadius))
                    .border(1.dp, colors.borderStrong, RoundedCornerShape(style.cardRadius))
            ) {
                Image(
                    painter = painterResource(id = illustrationResId),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(style.cardRadius))
                    .background(colors.elevatedSurface)
                    .border(1.dp, colors.borderStrong, RoundedCornerShape(style.cardRadius)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.primaryText,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.secondaryText,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onAction,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(actionTestTag),
                shape = RoundedCornerShape(style.buttonRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                )
            ) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
