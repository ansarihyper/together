package com.mzs.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsAccent
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsGradients
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsThemeTokens

enum class MzsBottomTab(
    val label: String,
    val icon: ImageVector,
) {
    Home("Home", Icons.Rounded.Home),
    Chat("Chat", Icons.Rounded.ChatBubble),
    Together("Together", Icons.Rounded.PlayCircle),
    Settings("Settings", Icons.Rounded.Settings),
}

val MzsBottomNavReservedHeight = 96.dp

/**
 * Floating translucent pill bottom navigation bar with purple/pink active tab highlight.
 */
@Composable
fun MzsBottomNavBar(
    selectedTab: MzsBottomTab,
    onSelectTab: (MzsBottomTab) -> Unit,
    modifier: Modifier = Modifier,
    chatUnreadCount: Int = 0,
) {
    val barShape = RoundedCornerShape(MzsRadii.pill)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = MzsSpacing.lg, vertical = MzsSpacing.md),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .shadow(
                    elevation = 20.dp,
                    shape = barShape,
                    ambientColor = MzsPrimary.copy(alpha = 0.25f),
                    spotColor = Color.Black.copy(alpha = 0.65f),
                )
                .clip(barShape)
                .background(MzsThemeTokens.colors.glassFillStrong)
                .background(MzsGradients.glassSheen)
                .border(width = 1.dp, brush = MzsGradients.glassBorder, shape = barShape)
                .padding(horizontal = MzsSpacing.sm, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MzsBottomTab.entries.forEach { tab ->
                MzsBottomNavItem(
                    tab = tab,
                    selected = tab == selectedTab,
                    badgeCount = if (tab == MzsBottomTab.Chat) chatUnreadCount else 0,
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MzsBottomNavItem(
    tab: MzsBottomTab,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val itemShape = RoundedCornerShape(24.dp)
    val contentColor by animateColorAsState(
        targetValue = if (selected) MzsTextPrimary else MzsThemeTokens.colors.textTertiary,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "navItemColor",
    )

    val backgroundModifier = if (selected) {
        Modifier
            .background(brush = MzsGradients.primaryHorizontal, shape = itemShape)
            .border(width = 0.75.dp, color = Color.White.copy(alpha = 0.18f), shape = itemShape)
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .height(54.dp)
            .clip(itemShape)
            .then(backgroundModifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = contentColor,
                modifier = Modifier.size(21.dp),
            )
            if (badgeCount > 0) {
                val badgeText = if (badgeCount > 9) "9+" else badgeCount.toString()
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 10.dp, y = (-6).dp)
                        .widthIn(min = 16.dp)
                        .height(16.dp)
                        .background(color = if (selected) Color.White else MzsAccent, shape = CircleShape)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 10.sp,
                        ),
                        color = if (selected) MzsAccent else Color.White,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun MzsBottomNavBarPreview() {
    MZSTheme {
        Surface(color = MzsBackground) {
            MzsBottomNavBar(
                selectedTab = MzsBottomTab.Home,
                chatUnreadCount = 3,
                onSelectTab = {},
            )
        }
    }
}
