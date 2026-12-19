package com.hussain.carmind.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hussain.carmind.ui.screens.dashboard.HelpInfoButton
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.Typography

/**
 * Reusable sub-screen navigation header featuring a prominent RTL Back-to-Home button,
 * concise screen title/subtitle, and a `?` practical guide button.
 */
@Composable
fun SubScreenTopBar(
    titleArabic: String,
    subtitleArabic: String? = null,
    onBackToHome: () -> Unit,
    helpTitleArabic: String,
    helpExplanationArabic: String,
    helpTipArabic: String? = null,
    modifier: Modifier = Modifier,
    backLabelArabic: String = "الرئيسية",
    overflowMenuContent: (@Composable ColumnScope.(dismiss: () -> Unit) -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = CarColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CarColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onBackToHome,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                color = CarColors.SurfaceElevated,
                border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = CarMindIcons.ArrowBack,
                        contentDescription = backLabelArabic,
                        tint = CarColors.Cyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = backLabelArabic,
                        style = Typography.labelLarge,
                        color = CarColors.Cyan,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = titleArabic,
                    style = Typography.titleMedium,
                    color = CarColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitleArabic.isNullOrBlank()) {
                    Text(
                        text = subtitleArabic,
                        style = Typography.labelSmall,
                        color = CarColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HelpInfoButton(
                titleArabic = helpTitleArabic,
                explanationArabic = helpExplanationArabic,
                tipArabic = helpTipArabic,
                buttonSize = 36.dp
            )

            if (overflowMenuContent != null) {
                CarOverflowMenuButton(
                    buttonSize = 40.dp,
                    menuContent = overflowMenuContent
                )
            }
        }
    }
}
