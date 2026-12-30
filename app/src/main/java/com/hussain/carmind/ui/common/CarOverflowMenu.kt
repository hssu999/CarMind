package com.hussain.carmind.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.Typography

/**
 * Automotive RTL three-dot overflow menu button (`⋮`) with high-contrast dark styling.
 */
@Composable
fun CarOverflowMenuButton(
    modifier: Modifier = Modifier,
    buttonSize: Dp = 48.dp,
    accentColor: Color = CarColors.Cyan,
    contentDescription: String = "المزيد من الخيارات",
    menuContent: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(maxOf(buttonSize, 48.dp))
        ) {
            Surface(
                modifier = Modifier.size(buttonSize),
                shape = RoundedCornerShape(12.dp),
                color = CarColors.SurfaceElevated,
                border = BorderStroke(1.dp, if (expanded) accentColor else CarColors.Border)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = CarMindIcons.MoreVert,
                        contentDescription = contentDescription,
                        tint = if (expanded) accentColor else CarColors.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(16.dp),
            containerColor = CarColors.SurfaceElevated,
            border = BorderStroke(1.dp, CarColors.Border)
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                menuContent { expanded = false }
            }
        }
    }
}

@Composable
fun CarOverflowMenuItem(
    title: String,
    icon: ImageVector,
    tint: Color = CarColors.TextPrimary,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Text(
                text = title,
                style = Typography.labelLarge,
                color = if (enabled) tint else CarColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) tint else CarColors.TextMuted,
                modifier = Modifier.size(19.dp)
            )
        },
        enabled = enabled,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        colors = MenuDefaults.itemColors(
            textColor = tint,
            leadingIconColor = tint,
            disabledTextColor = CarColors.TextMuted,
            disabledLeadingIconColor = CarColors.TextMuted
        )
    )
}
