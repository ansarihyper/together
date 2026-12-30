package com.mzs.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mzs.app.ui.theme.MZSTheme
import com.mzs.app.ui.theme.MzsBackground
import com.mzs.app.ui.theme.MzsError
import com.mzs.app.ui.theme.MzsPrimary
import com.mzs.app.ui.theme.MzsRadii
import com.mzs.app.ui.theme.MzsSpacing
import com.mzs.app.ui.theme.MzsSurface
import com.mzs.app.ui.theme.MzsSurfaceVariant
import com.mzs.app.ui.theme.MzsTextPrimary
import com.mzs.app.ui.theme.MzsTextSecondary
import com.mzs.app.ui.theme.MzsTextTertiary
import com.mzs.app.ui.theme.MzsThemeTokens

@Composable
fun MzsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    isPassword: Boolean = false,
    isError: Boolean = false,
    supportingText: String? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    shape: Shape = RoundedCornerShape(MzsRadii.field),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> MzsError
            isFocused -> MzsPrimary
            else -> MzsThemeTokens.colors.divider
        },
        animationSpec = tween(durationMillis = 160),
        label = "mzsFieldBorder",
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled -> MzsSurface.copy(alpha = 0.55f)
            isFocused -> MzsSurfaceVariant
            else -> MzsSurface
        },
        animationSpec = tween(durationMillis = 160),
        label = "mzsFieldContainer",
    )

    val iconTint by animateColorAsState(
        targetValue = when {
            isError -> MzsError
            isFocused -> MzsPrimary
            else -> MzsTextTertiary
        },
        animationSpec = tween(durationMillis = 160),
        label = "mzsFieldIcon",
    )

    val visualTransformation = if (isPassword && !passwordVisible) {
        PasswordVisualTransformation()
    } else {
        VisualTransformation.None
    }

    Column(modifier = modifier) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isError) MzsError else MzsTextSecondary,
                modifier = Modifier.padding(start = MzsSpacing.xs, bottom = MzsSpacing.sm),
            )
        }

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            readOnly = readOnly,
            singleLine = singleLine,
            maxLines = maxLines,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = if (enabled) MzsTextPrimary else MzsTextTertiary,
            ),
            cursorBrush = SolidColor(if (isError) MzsError else MzsPrimary),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(shape)
                        .background(containerColor)
                        .border(
                            width = if (isFocused || isError) 1.5.dp else 1.dp,
                            color = borderColor,
                            shape = shape,
                        )
                        .padding(
                            start = MzsSpacing.lg,
                            end = if (isPassword || trailingIcon != null) MzsSpacing.xs else MzsSpacing.lg,
                            top = MzsSpacing.md,
                            bottom = MzsSpacing.md,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(MzsSpacing.md))
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MzsTextTertiary,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }

                    if (isPassword) {
                        IconButton(
                            onClick = { passwordVisible = !passwordVisible },
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                tint = MzsTextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else if (trailingIcon != null) {
                        trailingIcon()
                    }
                }
            },
        )

        AnimatedVisibility(visible = !supportingText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(MzsSpacing.xs))
            Text(
                text = supportingText.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MzsError else MzsTextSecondary,
                modifier = Modifier.padding(start = MzsSpacing.xs, top = MzsSpacing.xs),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1F)
@Composable
private fun MzsTextFieldPreview() {
    MZSTheme {
        Surface(color = MzsBackground) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MzsTextField(
                    value = "",
                    onValueChange = {},
                    label = "Email",
                    placeholder = "you@example.com",
                    leadingIcon = Icons.Rounded.MailOutline,
                )
                MzsTextField(
                    value = "secret123",
                    onValueChange = {},
                    label = "Password",
                    leadingIcon = Icons.Rounded.Lock,
                    isPassword = true,
                )
            }
        }
    }
}
