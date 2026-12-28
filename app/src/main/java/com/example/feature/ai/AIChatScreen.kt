package com.example.feature.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.entity.AiAssistantMode
import com.example.data.local.entity.AiMessageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AIChatScreen(
    viewModel: AIAssistantViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedLabel by remember { mutableStateOf<String?>(null) }
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }
    var showImageConsentDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            if (!uiState.settings.allowImageAttachments) {
                pendingImageUri = uri
                showImageConsentDialog = true
            } else {
                pendingImageUri = uri
            }
        }
    }

    LaunchedEffect(pendingImageUri, showImageConsentDialog) {
        val uri = pendingImageUri
        if (uri != null && !showImageConsentDialog && uiState.settings.allowImageAttachments) {
            val bmp = decodeScaledBitmap(context, uri)
            if (bmp != null) {
                attachedBitmap = bmp
                attachedLabel = "صورة مرفقة"
            }
            pendingImageUri = null
        }
    }

    LaunchedEffect(uiState.messages.size, uiState.isStreaming) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    val suggestionChips = if (uiState.activeMode == AiAssistantMode.SPECIALIST) {
        listOf(
            "أعطني ملخص حالة المخازن والغرف",
            "ما الأصناف المنخفضة حاليًا؟",
            "اقترح خطة ترتيب ومشروع جرد",
            "هل توجد طلبات صيانة مفتوحة؟"
        )
    } else {
        listOf(
            "لخّص فكرة عمل احترافية في 5 نقاط",
            "اكتب رسالة بريد رسمية بالعربية",
            "كيف أبدأ التخطيط المالي لمشروع صغير؟",
            "Explain inventory turnover simply"
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("ai_back_button")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (uiState.activeMode == AiAssistantMode.GENERAL) "أثَر AI العام" else "مساعد أثَر المتخصص",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = uiState.statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { viewModel.startNewConversation() }, modifier = Modifier.testTag("ai_new_chat")) {
                Icon(Icons.Outlined.AddComment, contentDescription = "محادثة جديدة")
            }
            IconButton(onClick = { showHistoryDialog = true }, modifier = Modifier.testTag("ai_history_button")) {
                Icon(Icons.Outlined.History, contentDescription = "سجل المحادثات")
            }
            IconButton(onClick = { showSettingsDialog = true }, modifier = Modifier.testTag("ai_settings_button")) {
                Icon(Icons.Outlined.Settings, contentDescription = "إعدادات الخصوصية")
            }
        }

        // Dual Mode Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = uiState.activeMode == AiAssistantMode.SPECIALIST,
                onClick = { viewModel.switchMode(AiAssistantMode.SPECIALIST) },
                label = { Text("المتخصص ببياناتك") },
                modifier = Modifier.testTag("ai_mode_specialist")
            )
            FilterChip(
                selected = uiState.activeMode == AiAssistantMode.GENERAL,
                onClick = { viewModel.switchMode(AiAssistantMode.GENERAL) },
                label = { Text("المساعد العام") },
                modifier = Modifier.testTag("ai_mode_general")
            )
        }

        // Chat List
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (uiState.messages.isEmpty() && !uiState.isStreaming) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (uiState.activeMode == AiAssistantMode.SPECIALIST)
                                    "مرحباً! أنا مساعد أثَر المتخصص"
                                else "مرحباً! أنا أثَر AI — مساعدك العام",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (uiState.activeMode == AiAssistantMode.SPECIALIST)
                                    "أقرأ بياناتك المحلية الفعلية من الغرف والمخازن والأصول والصيانة والمشاريع فقط، ولا أنفذ أي تعديل قبل موافقتك الصريحة."
                                else "متاح مجانًا عبر البوابة السحابية الآمنة بدون الحاجة لمفتاح API شخصي. اسألني أي سؤال بالعربية أو الإنجليزية.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                suggestionChips.forEach { chip ->
                                    AssistChip(
                                        onClick = { inputText = chip },
                                        label = { Text(chip, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(uiState.messages, key = { it.id }) { msg ->
                ChatMessageBubble(
                    message = msg,
                    onCopy = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("athar_ai", msg.content))
                    },
                    onApproveProposal = { viewModel.approveProposal(msg.id) },
                    onRejectProposal = { viewModel.rejectProposal(msg.id) },
                    onRetry = if (msg.isError && uiState.lastFailedPrompt != null) {
                        { viewModel.retryLastMessage() }
                    } else null
                )
            }

            if (uiState.isStreaming) {
                item(key = "streaming_bubble") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(0.92f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(
                                    text = if (uiState.streamingModel.isNotBlank()) "جاري التوليد (${uiState.streamingModel})..." else "جاري التفكير...",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            if (uiState.streamingBuffer.isNotBlank()) {
                                Text(uiState.streamingBuffer, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        // Attachment chip preview
        if (attachedLabel != null) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(attachedLabel.orEmpty(), style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = { attachedBitmap = null; attachedLabel = null }
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "إزالة المرفق", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.testTag("ai_attach_image")
            ) {
                Icon(Icons.Outlined.AttachFile, contentDescription = "إرفاق صورة")
            }
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("اكتب رسالتك بالعربية أو الإنجليزية...") },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(max = 120.dp)
                    .testTag("ai_prompt_input"),
                shape = RoundedCornerShape(18.dp)
            )
            if (uiState.isStreaming) {
                IconButton(onClick = viewModel::stopGeneration, modifier = Modifier.testTag("ai_stop_button")) {
                    Icon(Icons.Outlined.StopCircle, contentDescription = "إيقاف التوليد", tint = MaterialTheme.colorScheme.error)
                }
            } else {
                IconButton(
                    onClick = {
                        val txt = inputText.trim()
                        if (txt.isNotEmpty()) {
                            viewModel.sendMessage(txt, attachedBitmap, attachedLabel)
                            inputText = ""
                            attachedBitmap = null
                            attachedLabel = null
                        }
                    },
                    enabled = inputText.isNotBlank() && uiState.settings.aiEnabled,
                    modifier = Modifier.testTag("ai_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "إرسال", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    if (showImageConsentDialog) {
        AlertDialog(
            onDismissRequest = { showImageConsentDialog = false; pendingImageUri = null },
            title = { Text("موافقة الخصوصية لإرسال الصورة") },
            text = { Text("لن يتم إرسال أي صورة إلى خدمة الذكاء الاصطناعي إلا بموافقتك. هل تسمح بإرفاق الصور لتحليلها؟") },
            confirmButton = {
                Button(onClick = {
                    viewModel.setAllowImageAttachments(true)
                    showImageConsentDialog = false
                }) { Text("السماح وإرفاق الصورة") }
            },
            dismissButton = {
                TextButton(onClick = { showImageConsentDialog = false; pendingImageUri = null }) { Text("إلغاء") }
            }
        )
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("سجل المحادثات (${uiState.conversations.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (uiState.conversations.isEmpty()) {
                        Text("لا توجد محادثات محفوظة بعد.")
                    } else {
                        uiState.conversations.take(8).forEach { conv ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectConversation(conv)
                                        showHistoryDialog = false
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(conv.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (conv.mode == AiAssistantMode.GENERAL.name) "مساعد عام" else "متخصص",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف المحادثة")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.clearAllConversations(); showHistoryDialog = false }) { Text("مسح الكل") }
            },
            dismissButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("إغلاق") }
            }
        )
    }

    if (showSettingsDialog) {
        val s = uiState.settings
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("إعدادات الخصوصية والذكاء الاصطناعي") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingSwitchRow("تفعيل المساعد الذكي", s.aiEnabled, viewModel::setAiEnabled)
                    SettingSwitchRow("مشاركة ملخص البيانات المحلية", s.allowLocalDataContext, viewModel::setAllowLocalDataContext)
                    SettingSwitchRow("السماح بإرفاق الصور", s.allowImageAttachments, viewModel::setAllowImageAttachments)
                    Text(
                        text = "لا يطلب التطبيق أي مفتاح API شخصي. يتم الاتصال عبر بوابة Firebase AI Logic + App Check الآمنة. الحصة اليومية العادلة: ${s.dailyUsedCount}/${s.dailyQuotaLimit}.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showSettingsDialog = false }) { Text("تم") } }
        )
    }
}

@Composable
private fun ChatMessageBubble(
    message: AiMessageEntity,
    onCopy: () -> Unit,
    onApproveProposal: () -> Unit,
    onRejectProposal: () -> Unit,
    onRetry: (() -> Unit)?
) {
    val isUser = message.role == "USER"
    val proposal = remember(message.proposalJson) {
        message.proposalJson?.let { AIActionProposal.decode(it) }
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = when {
                message.isError -> MaterialTheme.colorScheme.errorContainer
                isUser -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surface
            },
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(
                modifier = Modifier
                    .border(
                        1.dp,
                        if (isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(18.dp)
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (message.hasAttachment && !message.attachmentLabel.isNullOrBlank()) {
                    Text("مرفق: ${message.attachmentLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
                Text(message.content, style = MaterialTheme.typography.bodyMedium)

                if (proposal != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("اقتراح تعديل يحتاج موافقتك: ${proposal.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("الحالة الحالية: ${proposal.currentValueSummary}", style = MaterialTheme.typography.bodySmall)
                            Text("المقترح: ${proposal.proposedValueSummary}", style = MaterialTheme.typography.bodySmall)
                            if (proposal.reason.isNotBlank()) {
                                Text("السبب: ${proposal.reason}", style = MaterialTheme.typography.labelSmall)
                            }
                            when (message.proposalStatus) {
                                "APPROVED" -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Text("تم التنفيذ بموافقتك", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                "REJECTED" -> Text("تم رفض الاقتراح", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = onApproveProposal, modifier = Modifier.testTag("ai_proposal_approve")) {
                                        Text("موافقة وتنفيذ")
                                    }
                                    OutlinedButton(onClick = onRejectProposal, modifier = Modifier.testTag("ai_proposal_reject")) {
                                        Text("رفض")
                                    }
                                }
                            }
                        }
                    }
                }

                if (!isUser) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = onCopy, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "نسخ الإجابة", modifier = Modifier.size(16.dp))
                        }
                        if (onRetry != null) {
                            FilledTonalButton(onClick = onRetry) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("إعادة المحاولة")
                            }
                        }
                        if (message.modelUsed.isNotBlank()) {
                            Text(message.modelUsed, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private suspend fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }
