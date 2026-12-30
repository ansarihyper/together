package com.mzs.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens

/**
 * Minimal edge-to-edge top bar that handles status bar insets inside its background container.
 */
@Composable
fun MzsTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    centerTitle: Boolean = false,
    onBackClick: (() -> Unit)? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    containerColor: Color = Color.Transparent,
    showBottomDivider: Boolean = false,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor)
            .statusBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = MzsSpacing.screenHorizontal),
        ) {
            val resolvedNavIcon: (@Composable () -> Unit)? = when {
                navigationIcon != null -> navigationIcon
                onBackClick != null -> {
                    {
                        MzsTopBarIconButton(
                            onClick = onBackClick,
                            content = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MzsTextPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                        )
                    }
                }
                else -> null
            }

            if (centerTitle) {
                if (resolvedNavIcon != null) {
                    Box(modifier = Modifier.align(Alignment.CenterStart)) {
                        resolvedNavIcon()
                    }
                }

                TitleBlock(
                    title = title,
                    subtitle = subtitle,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 56.dp),
                )

                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
                    content = actions,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (resolvedNavIcon != null) {
                        resolvedNavIcon()
                        Spacer(modifier = Modifier.width(MzsSpacing.md))
                    }

                    TitleBlock(
                        title = title,
                        subtitle = subtitle,
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.weight(1f),
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MzsSpacing.sm),
                        content = actions,
                    )
                }
            }
        }

        if (showBottomDivider) {
            HorizontalDivider(color = MzsThemeTokens.colors.divider)
        }
    }
}

@Composable
fun MzsTopBarIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MzsThemeTokens.colors.glassFillSubtle)
            .border(width = 1.dp, color = MzsThemeTokens.colors.divider, shape = CircleShape),
        content = content,
    )
}

@Composable
private fun TitleBlock(
    title: String,
    subtitle: String?,
    horizontalAlignment: Alignment.Horizontal,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = horizontalAlignment,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MzsTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MzsTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun MzsTopBarPreview() {
    MZSTheme {
        Surface(color = MzsBackground) {
            Column {
                MzsTopBar(
                    title = "MZS",
                    subtitle = "Design System",
                    actions = {
                        PartnerAvatar(
                            displayName = "Alex",
                            size = 36.dp,
                            isOnline = true,
                        )
                    },
                    showBottomDivider = true,
                )
                MzsTopBar(
                    title = "Centered",
                    centerTitle = true,
                    onBackClick = {},
                    actions = {
                        MzsTopBarIconButton(onClick = {}) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "More",
                                tint = MzsTextPrimary,
                            )
                        }
                    },
                )
            }
        }
    }
}
