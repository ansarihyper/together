package com.mzs.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsScrim
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurface
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsThemeTokens

/**
 * Standard dark-surface Material 3 ModalBottomSheet template for MZS.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MzsBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    title: String? = null,
    subtitle: String? = null,
    headerTrailing: (@Composable () -> Unit)? = null,
    showDivider: Boolean = title != null,
    containerColor: Color = MzsSurface,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = MzsRadii.sheet, topEnd = MzsRadii.sheet),
        containerColor = containerColor,
        scrimColor = MzsScrim,
        tonalElevation = 0.dp,
        dragHandle = { MzsSheetDragHandle() },
    ) {
        MzsBottomSheetContent(
            title = title,
            subtitle = subtitle,
            headerTrailing = headerTrailing,
            showDivider = showDivider,
            content = content,
        )
    }
}

@Composable
fun MzsSheetDragHandle(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(top = MzsSpacing.md, bottom = MzsSpacing.sm)
            .width(38.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.22f)),
    )
}

@Composable
fun MzsBottomSheetContent(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    headerTrailing: (@Composable () -> Unit)? = null,
    showDivider: Boolean = title != null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = MzsSpacing.xl),
    ) {
        if (!title.isNullOrBlank() || !subtitle.isNullOrBlank() || headerTrailing != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MzsSpacing.screenHorizontal, vertical = MzsSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (!title.isNullOrBlank()) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium,
                        )
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(MzsSpacing.xxs))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MzsTextSecondary,
                        )
                    }
                }
                if (headerTrailing != null) {
                    headerTrailing()
                }
            }
            if (showDivider) {
                HorizontalDivider(
                    modifier = Modifier.padding(top = MzsSpacing.sm, bottom = MzsSpacing.md),
                    color = MzsThemeTokens.colors.divider,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MzsSpacing.screenHorizontal),
            content = content,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun MzsBottomSheetPreview() {
    MZSTheme {
        Surface(color = MzsBackground) {
            Column(
                modifier = Modifier
                    .padding(top = 24.dp)
                    .clip(RoundedCornerShape(topStart = MzsRadii.sheet, topEnd = MzsRadii.sheet))
                    .background(MzsSurface),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MzsSheetDragHandle()
                MzsBottomSheetContent(
                    title = "Sheet Template",
                    subtitle = "Reusable modal surface for settings and actions",
                ) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Slot content goes here",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MzsTextSecondary,
                        )
                    }
                }
            }
        }
    }
}
