package com.hussain.carmind.ui.screens.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hussain.carmind.domain.ai.AiChatMessage
import com.hussain.carmind.domain.ai.AiChatRole
import com.hussain.carmind.domain.ai.AiChatSession
import com.hussain.carmind.domain.ai.AiQuickPrompts
import com.hussain.carmind.ui.common.AndroidShareHelper
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.CarMindIcons
import com.hussain.carmind.ui.screens.dashboard.carOutlinedFieldColors
import com.hussain.carmind.ui.screens.trips.TripUiHelpers
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.theme.CarColors
import com.hussain.carmind.ui.theme.CarTypography
import com.hussain.carmind.ui.theme.Typography

/**
 * Enhanced multi-turn CarMind AI Chat tab with live car context injection, quick-reply chips,
 * report follow-up context banner, and offline session archive.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiChatTabSection(
    uiState: CarMindUiState,
    onAction: (CarMindAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val chatState = uiState.batch3.aiChat
    val activeSession = chatState.activeSession
    val messages = chatState.activeMessages
    val sessions = chatState.sessions
    val activeVehicle = uiState.activeVehicle

    var showSessionsArchive by rememberSaveable { mutableStateOf(false) }
    var draftText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, activeSession?.id) {
        if (!showSessionsArchive && messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val quickPrompts = remember(chatState.isReportFollowUp) {
        if (chatState.isReportFollowUp) AiQuickPrompts.reportFollowUpPrompts
        else AiQuickPrompts.generalPrompts
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact header bar: New chat + Session Archive toggle + Share current session
        Surface(
            color = CarColors.Surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, CarColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeSession?.title ?: "محادثة فورية مع مستشار CarMind",
                        style = Typography.titleSmall,
                        color = CarColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (uiState.isConnected) {
                        Surface(
                            color = CarColors.EmeraldContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "متصل حياً",
                                style = Typography.labelSmall,
                                color = CarColors.Emerald,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            showSessionsArchive = false
                            onAction(CarMindAction.StartNewAiChat)
                        },
                        modifier = Modifier.heightIn(min = 42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CarColors.Cyan,
                            contentColor = CarColors.OnAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(imageVector = CarMindIcons.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("محادثة جديدة", style = Typography.labelMedium, maxLines = 1, softWrap = false)
                    }

                    OutlinedButton(
                        onClick = { showSessionsArchive = !showSessionsArchive },
                        modifier = Modifier.heightIn(min = 42.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (showSessionsArchive) CarColors.Cyan else CarColors.Border
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (showSessionsArchive) CarColors.Cyan else CarColors.TextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(imageVector = CarMindIcons.ChatBubble, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (showSessionsArchive) "العودة للمحادثة" else "الأرشيف (${CarBidi.formatInt(sessions.size)})",
                            style = Typography.labelMedium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    if (activeSession != null && messages.isNotEmpty() && !showSessionsArchive) {
                        OutlinedButton(
                            onClick = {
                                val text = AndroidShareHelper.formatAiChatTranscriptForShare(
                                    session = activeSession,
                                    messages = messages,
                                    vehicleName = activeVehicle.name
                                )
                                AndroidShareHelper.shareText(
                                    context = context,
                                    subject = activeSession.title,
                                    text = text
                                )
                            },
                            modifier = Modifier.heightIn(min = 42.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CarColors.Border),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CarColors.Cyan),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(imageVector = CarMindIcons.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("مشاركة", style = Typography.labelMedium, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Single unified LazyColumn inside remaining viewport space
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showSessionsArchive) {
                item(key = "chat_archive_hdr") {
                    Text(
                        text = "المحادثات المحفوظة (${CarBidi.formatInt(sessions.size)}) — أوفلاين",
                        style = Typography.titleMedium,
                        color = CarColors.TextPrimary
                    )
                }
                if (sessions.isEmpty()) {
                    item(key = "chat_archive_empty") {
                        Surface(
                            color = CarColors.Surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CarColors.BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "لا توجد محادثات سابقة لهذه السيارة بعد. ابدأ بكتابة سؤالك بالأسفل.",
                                style = Typography.bodyMedium,
                                color = CarColors.TextSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(items = sessions, key = { "sess_${it.id}" }) { session ->
                        ChatSessionArchiveCard(
                            session = session,
                            isActive = session.id == activeSession?.id,
                            onOpen = {
                                showSessionsArchive = false
                                onAction(CarMindAction.OpenAiChatSession(session.id))
                            },
                            onDelete = { onAction(CarMindAction.DeleteAiChatSession(session.id)) }
                        )
                    }
                }
            } else {
                item(key = "chat_context_banner") {
                    Surface(
                        color = CarColors.SurfaceElevated.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (chatState.isReportFollowUp) {
                                    "📌 محادثة متابعة محمّلة بسياق التقرير + قراءات ${activeVehicle.name}"
                                } else {
                                    "🤖 مرفق تلقائياً مع سؤالك: بيانات ${activeVehicle.name} + القراءات الحية + الأكواد الحالية"
                                },
                                style = Typography.labelMedium,
                                color = CarColors.Cyan
                            )
                            if (uiState.isConnected) {
                                Text(
                                    text = "حياً الآن: ${CarBidi.isolateLtr("${uiState.telemetry.rpm} RPM")} • " +
                                        "الحرارة ${CarBidi.isolateLtr("${uiState.telemetry.coolantTemp}°C")} • " +
                                        "LTFT ${CarBidi.isolateLtr("${CarBidi.formatSignedDecimal(uiState.telemetry.ltft, 1)}%")}",
                                    style = Typography.labelSmall,
                                    color = CarColors.TextSecondary
                                )
                            }
                        }
                    }
                }

                if (messages.isEmpty()) {
                    item(key = "chat_empty_intro") {
                        Surface(
                            color = CarColors.Surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CarColors.BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "اسأل مستشار CarMind AI مباشرة",
                                    style = Typography.titleSmall,
                                    color = CarColors.TextPrimary
                                )
                                Text(
                                    text = "يرد Gemini بناءً على واقع سيارتك الفعلي ومواصفات محركها، مع حفظ السجل كاملًا في جهازك أوفلاين.",
                                    style = Typography.bodyMedium,
                                    color = CarColors.TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(items = messages, key = { "msg_${it.id}" }) { msg ->
                        ChatMessageBubble(message = msg)
                    }
                }

                if (chatState.isSending) {
                    item(key = "chat_typing") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = CarColors.Cyan,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "CarMind AI يحلل سيارتك الآن...",
                                style = Typography.labelMedium,
                                color = CarColors.Cyan
                            )
                        }
                    }
                }

                chatState.errorArabic?.let { err ->
                    item(key = "chat_error") {
                        Surface(
                            color = CarColors.CrimsonContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CarColors.Crimson),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = err,
                                style = Typography.bodyMedium,
                                color = CarColors.Crimson,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (sessions.isNotEmpty() && activeSession == null) {
                    item(key = "recent_sessions_shortcut_hdr") {
                        Text(
                            text = "محادثاتك السابقة (${CarBidi.formatInt(sessions.size)})",
                            style = Typography.labelLarge,
                            color = CarColors.TextSecondary
                        )
                    }
                    items(items = sessions.take(5), key = { "recent_sess_${it.id}" }) { s ->
                        ChatSessionArchiveCard(
                            session = s,
                            isActive = false,
                            onOpen = {
                                showSessionsArchive = false
                                onAction(CarMindAction.OpenAiChatSession(s.id))
                            },
                            onDelete = { onAction(CarMindAction.DeleteAiChatSession(s.id)) }
                        )
                    }
                }
            }
        }

        // Quick-prompt clickable chips bar
        if (!showSessionsArchive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPrompts.forEach { prompt ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            if (!chatState.isSending) {
                                onAction(CarMindAction.SendAiChatMessage(prompt))
                            }
                        },
                        label = { Text(prompt, style = Typography.labelMedium, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CarColors.SurfaceElevated,
                            labelColor = CarColors.Cyan
                        ),
                        border = BorderStroke(1.dp, CarColors.Cyan.copy(alpha = 0.4f))
                    )
                }
            }

            // Bottom message input + Send button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text("اكتب سؤالك عن سيارتك...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = false,
                    maxLines = 3,
                    colors = carOutlinedFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val toSend = draftText.trim()
                        if (toSend.isNotEmpty() && !chatState.isSending) {
                            draftText = ""
                            onAction(CarMindAction.SendAiChatMessage(toSend))
                        }
                    },
                    enabled = draftText.isNotBlank() && !chatState.isSending,
                    modifier = Modifier.heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CarColors.Cyan,
                        contentColor = CarColors.OnAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(imageVector = CarMindIcons.SendArrow, contentDescription = "إرسال", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إرسال", style = Typography.labelLarge, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(message: AiChatMessage) {
    val isUser = message.role == AiChatRole.USER
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Surface(
            color = if (isUser) CarColors.CyanContainer else CarColors.Surface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.dp,
                if (isUser) CarColors.Cyan.copy(alpha = 0.55f) else CarColors.Border
            ),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUser) "أنت" else "CarMind AI",
                        style = Typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isUser) CarColors.Cyan else CarColors.Emerald
                    )
                    Text(
                        text = TripUiHelpers.formatTimestamp(message.timestampMs),
                        style = Typography.labelSmall,
                        color = CarColors.TextMuted
                    )
                }
                Text(
                    text = CarBidi.isolateTechnicalTokensInArabicText(message.text),
                    style = Typography.bodyLarge,
                    color = CarColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun ChatSessionArchiveCard(
    session: AiChatSession,
    isActive: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        onClick = onOpen,
        color = if (isActive) CarColors.CyanContainer.copy(alpha = 0.45f) else CarColors.Surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) CarColors.Cyan else CarColors.BorderSubtle
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = session.title,
                    style = Typography.titleSmall,
                    color = CarColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (session.lastMessagePreview.isNotBlank()) {
                    Text(
                        text = session.lastMessagePreview,
                        style = Typography.bodyMedium,
                        color = CarColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = TripUiHelpers.formatTimestamp(session.updatedAtMs),
                    style = Typography.labelSmall,
                    color = CarColors.TextMuted
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = CarMindIcons.Delete,
                    contentDescription = "حذف المحادثة",
                    tint = CarColors.Crimson
                )
            }
        }
    }
}
