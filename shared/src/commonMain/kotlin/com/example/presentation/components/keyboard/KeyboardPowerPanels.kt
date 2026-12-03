package com.example.presentation.components.keyboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ime.engine.AutocorrectUndoRecord
import com.example.ime.engine.ClipboardEntry
import com.example.ime.engine.EmojiCategory
import com.example.ime.engine.EmojiItem
import com.example.ime.engine.EmojiKaomojiCatalog
import com.example.ime.engine.PredictionCandidate
import com.example.presentation.components.harmonyElasticPress
import com.example.presentation.localization.AppStrings
import com.example.presentation.platform.platformHasEmojiGlyph
import com.example.presentation.theme.LocalLiquidColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile

/**
 * 3-slot predictive & autocorrect strip with Backspace Undo indicator, private-mode badge,
 * and long-press personal word forgetting.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PredictionCandidatesStrip(
    candidates: List<PredictionCandidate>,
    undoRecord: AutocorrectUndoRecord?,
    isPrivateLearningDisabled: Boolean,
    strings: AppStrings,
    fnKeyBg: Color,
    borderColor: Color,
    onSelectCandidate: (PredictionCandidate) -> Unit,
    onForgetCandidate: (PredictionCandidate) -> Unit,
    onUndoAutocorrect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .height(32.dp)
            .testTag("keyboard_predictions_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (undoRecord != null) {
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .harmonyElasticPress(pressedScale = 0.95f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.accentCyan.copy(alpha = 0.18f))
                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                    .clickable { onUndoAutocorrect() }
                    .padding(horizontal = 12.dp)
                    .testTag("keyboard_undo_autocorrect_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = strings.keyboardUndoAutocorrectLabel,
                    tint = colors.accentCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = undoRecord.originalToken,
                    color = colors.accentCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        if (isPrivateLearningDisabled) {
            Row(
                modifier = Modifier
                    .height(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.primary.copy(alpha = 0.14f))
                    .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp)
                    .testTag("keyboard_private_mode_badge"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = strings.keyboardPrivateModeBadge,
                    tint = colors.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = strings.keyboardPrivateModeBadge,
                    color = colors.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        val displaySlots = candidates.take(3)
        if (displaySlots.isEmpty() && undoRecord == null && !isPrivateLearningDisabled) {
            Box(modifier = Modifier.weight(1f))
        } else {
            displaySlots.forEachIndexed { idx, cand ->
                val isPrimary = cand.isAutocorrectPrimary
                val pillBg by animateColorAsState(
                    targetValue = if (isPrimary) colors.primary.copy(alpha = 0.24f) else fnKeyBg,
                    animationSpec = spring(0.8f, Spring.StiffnessMediumLow),
                    label = "pred_bg_$idx"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .harmonyElasticPress(pressedScale = 0.95f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(pillBg)
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = { onSelectCandidate(cand) },
                            onLongClick = { if (cand.isPersonalWord) onForgetCandidate(cand) }
                        )
                        .padding(horizontal = 8.dp)
                        .testTag("keyboard_prediction_slot_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cand.word,
                        color = if (isPrimary) colors.primary else colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Smart Clipboard Manager drawer showing pinned items and recent clips with
 * live 60s expiry countdown on sensitive OTP / password strings.
 */
@Composable
fun KeyboardClipboardPanel(
    entries: List<ClipboardEntry>,
    strings: AppStrings,
    fnKeyBg: Color,
    borderColor: Color,
    onPasteEntry: (ClipboardEntry) -> Unit,
    onTogglePin: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearUnpinned: () -> Unit,
    onClosePanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(fnKeyBg)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(16.dp)
            .testTag("keyboard_clipboard_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.keyboardClipboardTitle,
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .height(32.dp)
                        .harmonyElasticPress(pressedScale = 0.95f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.primary.copy(alpha = 0.16f))
                        .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                        .clickable { onClearUnpinned() }
                        .padding(horizontal = 12.dp)
                        .testTag("keyboard_clipboard_clear_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.keyboardClipboardClearBtn,
                        color = colors.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onClosePanel,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.keyboardClipboardEmpty,
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(entries, key = { it.id }) { item ->
                    val ttlSec = item.remainingSeconds()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .harmonyElasticPress(pressedScale = 0.97f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = if (colors.isDark) 0.22f else 0.05f))
                            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                            .clickable { onPasteEntry(item) }
                            .padding(horizontal = 12.dp)
                            .testTag("keyboard_clipboard_item_${item.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = item.text,
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (ttlSec != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.accentPink.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${ttlSec}s",
                                    color = colors.accentPink,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(
                            onClick = { onTogglePin(item.id) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = strings.keyboardPinLabel,
                                tint = if (item.isPinned) colors.accentCyan else colors.textTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteEntry(item.id) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = strings.delete,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Precision Cursor & Text Editing Pad: D-pad arrows, selection mode, Select All, Copy, Cut, Paste.
 */
@Composable
fun KeyboardCursorEditPanel(
    isSelectMode: Boolean,
    strings: AppStrings,
    fnKeyBg: Color,
    keyBg: Color,
    borderColor: Color,
    onToggleSelectMode: () -> Unit,
    onMoveCursorHorizontal: (Int) -> Unit,
    onMoveCursorVertical: (Int) -> Unit,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onPaste: () -> Unit,
    onBackspace: () -> Unit,
    onClosePanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(fnKeyBg)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(16.dp)
            .testTag("keyboard_edit_pad_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.keyboardEditPadTitle,
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onClosePanel, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1.4f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EditPadButton(
                    icon = Icons.Default.ArrowUpward,
                    label = "",
                    bg = keyBg,
                    borderColor = borderColor,
                    tint = colors.textPrimary,
                    modifier = Modifier.fillMaxWidth(0.5f),
                    testTag = "edit_pad_up",
                    onClick = { onMoveCursorVertical(-1) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EditPadButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        label = "",
                        bg = keyBg,
                        borderColor = borderColor,
                        tint = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                        testTag = "edit_pad_left",
                        onClick = { onMoveCursorHorizontal(-1) }
                    )
                    EditPadButton(
                        icon = Icons.Default.CheckBox,
                        label = strings.keyboardSelectModeLabel,
                        bg = if (isSelectMode) colors.primary.copy(alpha = 0.25f) else keyBg,
                        borderColor = borderColor,
                        tint = if (isSelectMode) colors.primary else colors.textPrimary,
                        modifier = Modifier.weight(1.3f),
                        testTag = "edit_pad_select_toggle",
                        onClick = onToggleSelectMode
                    )
                    EditPadButton(
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        label = "",
                        bg = keyBg,
                        borderColor = borderColor,
                        tint = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                        testTag = "edit_pad_right",
                        onClick = { onMoveCursorHorizontal(1) }
                    )
                }
                EditPadButton(
                    icon = Icons.Default.ArrowDownward,
                    label = "",
                    bg = keyBg,
                    borderColor = borderColor,
                    tint = colors.textPrimary,
                    modifier = Modifier.fillMaxWidth(0.5f),
                    testTag = "edit_pad_down",
                    onClick = { onMoveCursorVertical(1) }
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditPadButton(
                        icon = Icons.Default.SelectAll,
                        label = strings.keyboardSelectAllLabel,
                        bg = keyBg,
                        borderColor = borderColor,
                        tint = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                        testTag = "edit_pad_select_all",
                        onClick = onSelectAll
                    )
                    EditPadButton(
                        icon = Icons.Default.ContentCopy,
                        label = strings.keyboardCopyLabel,
                        bg = keyBg,
                        borderColor = borderColor,
                        tint = colors.primary,
                        modifier = Modifier.weight(1f),
                        testTag = "edit_pad_copy",
                        onClick = onCopy
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EditPadButton(
                        icon = Icons.Default.ContentCut,
                        label = strings.keyboardCutLabel,
                        bg = keyBg,
                        borderColor = borderColor,
                        tint = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                        testTag = "edit_pad_cut",
                        onClick = onCut
                    )
                    EditPadButton(
                        icon = Icons.Default.ContentPaste,
                        label = strings.keyboardPasteLabel,
                        bg = keyBg,
                        borderColor = borderColor,
                        tint = colors.accentCyan,
                        modifier = Modifier.weight(1f),
                        testTag = "edit_pad_paste",
                        onClick = onPaste
                    )
                }
                EditPadButton(
                    icon = Icons.AutoMirrored.Filled.Backspace,
                    label = strings.keyboardBackspaceLabel,
                    bg = keyBg,
                    borderColor = borderColor,
                    tint = colors.accentPink,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "edit_pad_backspace",
                    onClick = onBackspace
                )
            }
        }
    }
}

@Composable
private fun EditPadButton(
    icon: ImageVector,
    label: String,
    bg: Color,
    borderColor: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .harmonyElasticPress(pressedScale = 0.95f)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(imageVector = icon, contentDescription = label.ifBlank { testTag }, tint = tint, modifier = Modifier.size(18.dp))
        if (label.isNotBlank()) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = tint,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Process-wide cache of renderable emoji glyphs computed once off the main thread.
 */
object EmojiCatalogCache {
    private val buildMutex = Mutex()
    @Volatile
    private var supportedByCategory: Map<EmojiCategory, List<EmojiItem>>? = null

    suspend fun getSupportedByCategory(): Map<EmojiCategory, List<EmojiItem>> {
        supportedByCategory?.let { return it }
        return buildMutex.withLock {
            supportedByCategory?.let { return it }
            withContext(Dispatchers.Default) {
                val rawMap = EmojiKaomojiCatalog.emojisByCategory
                val fontSupportsEmoji = platformHasEmojiGlyph("😊")
                val filteredMap = if (!fontSupportsEmoji) {
                    rawMap
                } else {
                    rawMap.mapValues { (_, items) ->
                        items.filter { item ->
                            val isKaomojiOrMultiText = item.glyph.length > 3 && item.glyph.any { it.code < 128 }
                            isKaomojiOrMultiText || platformHasEmojiGlyph(item.glyph)
                        }
                    }
                }
                supportedByCategory = filteredMap
                filteredMap
            }
        }
    }

    suspend fun getSupportedCatalog(): List<EmojiItem> =
        getSupportedByCategory().values.flatten().distinctBy { it.glyph }

    fun getCachedOrRawByCategory(): Map<EmojiCategory, List<EmojiItem>> =
        supportedByCategory ?: EmojiKaomojiCatalog.emojisByCategory
}

/**
 * Searchable matte-glass Emoji, Symbols & Kaomoji panel.
 */
@Composable
fun KeyboardEmojiPanel(
    strings: AppStrings,
    fnKeyBg: Color,
    keyBg: Color,
    borderColor: Color,
    recentEmojis: List<String> = emptyList(),
    onSelectEmoji: (String) -> Unit,
    onBackspace: () -> Unit,
    onClosePanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    var selectedCategory by remember { mutableStateOf(EmojiCategory.SMILEYS) }
    var searchQuery by remember { mutableStateOf("") }

    val supportedCatalog by produceState(initialValue = EmojiCatalogCache.getCachedOrRawByCategory()) {
        value = EmojiCatalogCache.getSupportedByCategory()
    }

    val renderableItems = remember(selectedCategory, searchQuery, supportedCatalog, recentEmojis) {
        filterCachedEmojiCatalog(supportedCatalog, selectedCategory, searchQuery, recentEmojis)
    }

    val columns = if (selectedCategory == EmojiCategory.KAOMOJI && searchQuery.isBlank()) 2 else 6
    val itemRows = remember(renderableItems, columns) {
        renderableItems.chunked(columns)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(fnKeyBg)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(12.dp)
            .testTag("keyboard_emoji_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = if (colors.isDark) 0.24f else 0.06f))
                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = strings.keyboardEmojiSearchHint,
                            color = colors.textTertiary,
                            fontSize = 12.sp
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.sp),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("keyboard_emoji_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textSecondary, modifier = Modifier.size(14.dp))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .height(40.dp)
                    .harmonyElasticPress(pressedScale = 0.95f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(keyBg)
                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                    .clickable { onBackspace() }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = strings.keyboardBackspaceLabel, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            }

            Box(
                modifier = Modifier
                    .height(40.dp)
                    .harmonyElasticPress(pressedScale = 0.95f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primary.copy(alpha = 0.24f))
                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                    .clickable { onClosePanel() }
                    .padding(horizontal = 12.dp)
                    .testTag("keyboard_emoji_abc_btn"),
                contentAlignment = Alignment.Center
            ) {
                Text("ABC", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(EmojiCategory.entries) { category ->
                val isSelected = selectedCategory == category && searchQuery.isBlank()
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .harmonyElasticPress(pressedScale = 0.95f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) colors.primary.copy(alpha = 0.24f) else keyBg)
                        .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                        .clickable {
                            searchQuery = ""
                            selectedCategory = category
                        }
                        .padding(horizontal = 10.dp)
                        .testTag("keyboard_emoji_cat_${category.name}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = category.iconGlyph,
                        color = colors.textPrimary,
                        fontSize = if (category == EmojiCategory.KAOMOJI) 11.sp else 16.sp
                    )
                }
            }
        }

        if (selectedCategory == EmojiCategory.RECENT && searchQuery.isBlank() && renderableItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .testTag("keyboard_emoji_recent_empty"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.keyboardRecentEmojisEmpty,
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .testTag("keyboard_emoji_rows"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(itemRows, key = { row -> row.joinToString("|") { it.glyph } }) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { item ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .harmonyElasticPress(pressedScale = 0.95f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(keyBg)
                                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                    .clickable { onSelectEmoji(item.glyph) }
                                    .testTag("keyboard_emoji_item_${item.glyph}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = item.glyph,
                                    color = colors.textPrimary,
                                    fontSize = if (item.glyph.length > 3) 12.sp else 22.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun filterCachedEmojiCatalog(
    catalogByCategory: Map<EmojiCategory, List<EmojiItem>>,
    category: EmojiCategory,
    query: String,
    recentEmojis: List<String> = emptyList()
): List<EmojiItem> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) {
        return if (category == EmojiCategory.RECENT) {
            recentEmojis.distinct().map { glyph -> EmojiItem(glyph, glyph) }
        } else {
            catalogByCategory[category].orEmpty()
        }
    }
    val allItems = buildList {
        recentEmojis.distinct().forEach { add(EmojiItem(it, it)) }
        addAll(catalogByCategory.values.flatten())
    }
    return allItems.filter { item ->
        item.glyph.contains(q) || item.keywords.contains(q)
    }.distinctBy { it.glyph }
}
