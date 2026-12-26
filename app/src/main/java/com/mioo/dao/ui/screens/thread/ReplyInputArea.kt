package com.mioo.dao.ui.screens.thread

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.mioo.dao.ui.theme.graphicsPressScale
import com.mioo.dao.ui.theme.rememberPressScale
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import com.mioo.dao.ui.designsystem.HyperIcons
import com.mioo.dao.ui.designsystem.LocalLiquidGlassHazeState
import com.mioo.dao.ui.designsystem.liquidGlassSurface
import com.mioo.dao.ui.theme.MiuixCardShapes
import com.mioo.dao.ui.components.handoffPanelToKeyboardOnTap
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.mioo.dao.ui.components.ComposerToolButtons
import com.mioo.dao.ui.components.CookieSelector
import com.mioo.dao.ui.components.ConfirmSendCookieDialog
import com.mioo.dao.ui.components.DiceDialog
import com.mioo.dao.ui.components.compressImageUnder2MB
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.mioo.dao.ui.theme.readingComposerColor
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled

internal class ReplyEditorState {
    val text = mutableStateOf(TextFieldValue())
    val attachment = mutableStateOf<Uri?>(null)
    val showDoodlePad = mutableStateOf(false)
    val preparingAttachment = mutableStateOf(false)
    val undo = mutableStateListOf<TextFieldValue>()
    val redo = mutableStateListOf<TextFieldValue>()
    val isToolPanelOpen = mutableStateOf(false)

    fun clearHistory() {
        undo.clear()
        redo.clear()
    }
}

private val CompactMiuixSheetShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ReplyInputArea(
    replyText: String,
    quotedPostNo: String?,
    cookies: List<String>,
    selectedCookieIndex: Int,
    confirmCookieBeforeSend: Boolean = false,
    cookieNotes: Map<String, String> = emptyMap(),
    isReplying: Boolean = false,
    replyError: String? = null,
    onCookieSelect: (Int) -> Unit,
    onReplyTextChange: (String) -> Unit,
    onCancelQuote: () -> Unit,
    onSend: (java.io.File?, String?) -> Unit,
    editorState: ReplyEditorState,
    fullScreen: Boolean = false,
    compactSheet: Boolean = false,
    dismissible: Boolean = false,
    autoFocus: Boolean = false,
    onOpen: () -> Unit = {},
    onClose: () -> Unit = {},
    threadId: String = "",
    title: String = "",
    name: String = "",
    onIdentityChange: (String, String) -> Unit = { _, _ -> },
    loadingDraft: Boolean = false,
    onBeginEditing: () -> Unit = {}
) {
    var cookieMenuExpanded by remember { mutableStateOf(false) }
    var showCookieConfirmation by remember { mutableStateOf(false) }
    val inputPanel = com.mioo.dao.ui.components.rememberComposerInputPanelState()
    val kaomojiMenuExpanded = inputPanel.expanded
    var showDiceDialog by remember { mutableStateOf(false) }
    var attachedImageUri by editorState.attachment
    var showName by remember { mutableStateOf(false) }
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) attachedImageUri = uri
    }
    val context = LocalContext.current
    val view = LocalView.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val imeTargetInsets = WindowInsets.imeAnimationTarget
    val inputFocusRequester = remember { FocusRequester() }
    var inputFocused by remember { mutableStateOf(false) }
    var didAutoFocus by remember(autoFocus) { mutableStateOf(false) }
    var wasReplying by remember { mutableStateOf(false) }
    var textFieldValue by editorState.text
    fun applyEdit(value: TextFieldValue) {
        if (value.text != textFieldValue.text) {
            editorState.undo.add(textFieldValue.copy(composition = null))
            if (editorState.undo.size > 100) editorState.undo.removeAt(0)
            editorState.redo.clear()
        }
        textFieldValue = value
        if (value.text != replyText) onReplyTextChange(value.text)
    }

    fun restoreEdit(undo: Boolean) {
        val source = if (undo) editorState.undo else editorState.redo
        val destination = if (undo) editorState.redo else editorState.undo
        if (source.isEmpty()) return
        destination.add(textFieldValue.copy(composition = null))
        textFieldValue = source.removeAt(source.lastIndex)
        onReplyTextChange(textFieldValue.text)
    }

    fun insertPair(open: String, close: String) {
        val value = textFieldValue
        val start = value.selection.min
        val end = value.selection.max
        val selected = if (close.isNotEmpty()) value.text.substring(start, end) else ""
        applyEdit(TextFieldValue(value.text.replaceRange(start, end, open + selected + close),
            TextRange(start + open.length + selected.length)))
    }

    val hideSystemIme = remember(view, context, keyboardController, focusManager) {
        {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)
                as? android.view.inputmethod.InputMethodManager
            val token = (context as? android.app.Activity)?.currentFocus?.windowToken
                ?: view.windowToken
                ?: (context as? android.app.Activity)?.window?.decorView?.windowToken
            if (token != null) {
                imm?.hideSoftInputFromWindow(token, 0)
            }
        }
    }

    fun insertAtCursor(snippet: String) {
        if (loadingDraft) return
        val text = textFieldValue.text
        val selection = textFieldValue.selection
        val start = selection.min.coerceIn(0, text.length)
        val end = selection.max.coerceIn(0, text.length)
        val prefix = if (start > 0 && !text[start - 1].isWhitespace()) " " else ""
        val insert = prefix + snippet
        val newText = text.substring(0, start) + insert + text.substring(end)
        val newCursor = start + insert.length
        applyEdit(TextFieldValue(text = newText, selection = TextRange(newCursor)))
    }

    fun closeToolPanels() {
        inputPanel.close()
    }

    fun openDoodlePad() {
        hideSystemIme()
        closeToolPanels()
        editorState.showDoodlePad.value = true
    }

    fun minimize() {
        hideSystemIme()
        closeToolPanels()
        onClose()
    }

    BackHandler(enabled = (fullScreen || dismissible) && !kaomojiMenuExpanded) { minimize() }
    val toolPanelOpen = kaomojiMenuExpanded
    com.mioo.dao.ui.navigation.BlockPageSwipeBack(enabled = fullScreen || dismissible || toolPanelOpen)
    BackHandler(enabled = toolPanelOpen) {
        closeToolPanels()
    }

    LaunchedEffect(kaomojiMenuExpanded, editorState) {
        editorState.isToolPanelOpen.value = kaomojiMenuExpanded
    }
    androidx.compose.runtime.DisposableEffect(editorState) {
        onDispose { editorState.isToolPanelOpen.value = false }
    }
    LaunchedEffect(replyText) {
        if (textFieldValue.text != replyText) {
            textFieldValue = textFieldValue.copy(
                composition = null,
                text = replyText,
                selection = TextRange(replyText.length)
            )
        }
    }

    LaunchedEffect(isReplying) {
        if (wasReplying && !isReplying && replyError == null) {
            attachedImageUri = null
            // 发送成功后收起输入法与颜文字面板
            hideSystemIme()
            inputPanel.close()
        }
        wasReplying = isReplying
    }

    // 注意：不要在 replyText 变空时清 attachedImageUri —— 用户"选图→输入→删光文字"
    // 的正常操作会把附件静默清掉。附件只在发送成功路径（isReplying 回落）清理。

    // Show error toast when replyError changes
    LaunchedEffect(replyError) {
        if (replyError != null) {
            android.widget.Toast.makeText(context, "回复失败: $replyError", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    val scope = rememberCoroutineScope()
    val preparingAttachment by editorState.preparingAttachment
    val canSend = (replyText.isNotBlank() || attachedImageUri != null) && !isReplying && !loadingDraft && !preparingAttachment
    fun submit(cookie: String?, index: Int? = null) {
        if (preparingAttachment || isReplying) return
        val uri = attachedImageUri
        if (uri == null) {
            index?.let(onCookieSelect)
            onSend(null, cookie)
            return
        }
        editorState.preparingAttachment.value = true
        scope.launch {
            try {
                val file = compressImageUnder2MB(context, uri)
                index?.let(onCookieSelect)
                onSend(file, cookie)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, "图片处理失败", android.widget.Toast.LENGTH_SHORT).show()
            } finally {
                editorState.preparingAttachment.value = false
            }
        }
    }

    fun send() {
        if (confirmCookieBeforeSend) {
            hideSystemIme()
            closeToolPanels()
            showCookieConfirmation = true
        } else {
            submit(null)
        }
    }

    val isMiuix = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val surfaceTheme = com.mioo.dao.ui.theme.LocalCustomSurfaceTheme.current
    val paper = when {
        surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.GREEN_ISLAND -> if (dark) Color(0xFF17231B) else Color(0xFFF4F9F4)
        surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.WEB_CLASSIC -> if (dark) Color(0xFF251D1A) else Color(0xFFF0E0D6)
        isMiuix -> top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surface
        dark -> Color(0xFF16181E)
        else -> Color.White
    }
    val page = when {
        surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.GREEN_ISLAND -> if (dark) Color(0xFF101913) else Color(0xFFE6EFE7)
        surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.WEB_CLASSIC -> if (dark) Color(0xFF1A1412) else Color(0xFFFFFFEE)
        isMiuix -> top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.background
        dark -> Color(0xFF0E1015)
        else -> Color(0xFFF0F1F4)
    }
    val compactDockBg = if (isMiuix && surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.NONE) {
        top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surface
    } else {
        readingComposerColor()
    }
    var layoutPhase by remember(fullScreen) { mutableIntStateOf(if (fullScreen) 0 else 3) }
    LaunchedEffect(fullScreen) {
        if (fullScreen) {
            androidx.compose.runtime.withFrameNanos { }
            layoutPhase = 1
            androidx.compose.runtime.withFrameNanos { }
            layoutPhase = 2
            androidx.compose.runtime.withFrameNanos { }
            layoutPhase = 3
        }
    }

    LaunchedEffect(autoFocus, fullScreen, loadingDraft, isReplying) {
        if (!autoFocus || fullScreen || didAutoFocus || loadingDraft || isReplying) {
            return@LaunchedEffect
        }
        androidx.compose.runtime.withFrameNanos { }
        if (inputFocused) {
            didAutoFocus = true
            if (com.mioo.dao.ui.components.shouldTriggerImeShowFallback(
                    inputFocused = true,
                    panelExpanded = inputPanel.expanded,
                    imeBottomPx = imeInsets.getBottom(density),
                    imeTargetBottomPx = imeTargetInsets.getBottom(density)
                )
            ) {
                com.mioo.dao.ui.components.showSystemIme(view, keyboardController)
            }
            return@LaunchedEffect
        }
        // OutlinedTextField's own TextInputSession binds the real EditorInfo before
        // requesting the IME; an immediate InsetsController.show(ime) races ahead with
        // a Dummy InputConnection and causes an overshoot-then-drop jump on Gboard.
        runCatching { inputFocusRequester.requestFocus() }
        if (!inputFocused) {
            androidx.compose.runtime.withFrameNanos { }
            runCatching { inputFocusRequester.requestFocus() }
        }
        if (!inputFocused) return@LaunchedEffect
        didAutoFocus = true
        // Wait for TextInputServiceAndroid's Choreographer pass to bind the real EditorInfo
        // via restartInput() before falling back to an explicit showSystemIme() if needed.
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        if (com.mioo.dao.ui.components.shouldTriggerImeShowFallback(
                inputFocused = inputFocused,
                panelExpanded = inputPanel.expanded,
                imeBottomPx = imeInsets.getBottom(density),
                imeTargetBottomPx = imeTargetInsets.getBottom(density)
            )
        ) {
            delay(80)
            if (com.mioo.dao.ui.components.shouldTriggerImeShowFallback(
                    inputFocused = inputFocused,
                    panelExpanded = inputPanel.expanded,
                    imeBottomPx = imeInsets.getBottom(density),
                    imeTargetBottomPx = imeTargetInsets.getBottom(density)
                )
            ) {
                com.mioo.dao.ui.components.showSystemIme(view, keyboardController)
            }
        }
    }

    // 实心底座贴屏幕物理底边，由内容下方的共享槽位把控件顶起来：
    // 无键盘无面板时槽位 = 导航条高度（与现在贴导航条一致）；
    // 键盘/面板谁高用谁，背景始终不透明地铺到屏幕底。
    val composerHaze = LocalLiquidGlassHazeState.current
    val glassEnabled = com.mioo.dao.ui.theme.LocalGlassEffectEnabled.current
    val isModalSheet = !fullScreen && compactSheet
    val compactShape = if (isModalSheet && isMiuix) {
        CompactMiuixSheetShape
    } else {
        androidx.compose.ui.graphics.RectangleShape
    }
    val compactLiquidModifier = if (!fullScreen && isMiuix && surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.NONE) {
        Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = compactShape,
                // Avoid live per-frame Haze blur & offscreen recapture on the sliding/IME-resizing half sheet.
                hazeState = if (isModalSheet) null else composerHaze,
                isDark = dark,
                blurRadius = 22.dp,
                shadowElevation = if (isModalSheet) 8.dp else 0.dp,
                borderWidth = if (isModalSheet) {
                    if (glassEnabled) 0.85.dp else 0.5.dp
                } else {
                    0.dp
                }
            )
    } else if (!fullScreen) {
        Modifier.fillMaxWidth().background(compactDockBg)
    } else {
        Modifier.fillMaxSize().background(page).clickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null, onClick = {}
        )
    }
    Box(modifier = compactLiquidModifier) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            if (!fullScreen && isMiuix && !isModalSheet) {
                top.yukonga.miuix.kmp.utils.HorizontalDivider(
                    thickness = if (glassEnabled) 0.75.dp else 0.5.dp,
                    color = if (glassEnabled) {
                        if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.85f)
                    } else {
                        top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.dividerLine
                    }
                )
            }
            if (fullScreen) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { minimize() }) { Icon(Icons.Default.Close, "收起写作台") }
                    Column(Modifier.weight(1f)) {
                        Text("回复串", fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurface)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                            Text("No.$threadId", Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 11.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    val fullscreenReducedMotion = isReducedMotionEnabled()
                    Button(onClick = { send() }, enabled = canSend, shape = CircleShape) {
                        Text("发送", maxLines = 1)
                        Spacer(Modifier.width(4.dp))
                        Crossfade(
                            targetState = isReplying,
                            animationSpec = MiooMotion.colorTween(fullscreenReducedMotion),
                            label = "fullscreenReplySendState"
                        ) { replying ->
                            if (replying) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            else Icon(Icons.Default.Send, null, Modifier.size(16.dp))
                        }
                    }
                }
            }
            if (layoutPhase == 0) {
                Spacer(Modifier.weight(1f))
            } else Box(
                modifier = if (fullScreen) {
                    Modifier.weight(1f).fillMaxWidth().padding(12.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(paper)
                } else {
                    Modifier.fillMaxWidth()
                }
            ) {
            val reducedMotion = isReducedMotionEnabled()
            Column(Modifier.fillMaxWidth().padding(horizontal = if (fullScreen) 0.dp else 12.dp, vertical = 8.dp)) {
                if (isModalSheet) {
                    Spacer(Modifier.height(4.dp))
                }
                if (fullScreen) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(title, { onIdentityChange(it, name) }, Modifier.weight(1f)
                            .handoffPanelToKeyboardOnTap(inputPanel) { com.mioo.dao.ui.components.showSystemIme(view, keyboardController) }
                            .onFocusChanged { if (it.isFocused) inputPanel.onEditorFocused() },
                            enabled = !isReplying && !loadingDraft, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { field ->
                                Box(Modifier.padding(vertical = 8.dp)) {
                                    if (title.isEmpty()) Text("标题（选填）", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    field()
                                }
                            })
                        Surface(onClick = { showName = !showName }, shape = CircleShape,
                            color = when {
                                surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.GREEN_ISLAND -> if (dark) Color(0xFF203025) else Color(0xFFE2EEE4)
                                surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.WEB_CLASSIC -> if (dark) Color(0xFF312622) else Color(0xFFE6D3C7)
                                dark -> Color(0xFF22252D)
                                else -> Color(0xFFF2F4F8)
                            },
                            modifier = Modifier.widthIn(max = 140.dp)) {
                            Text(name.ifBlank { "无名氏" }, Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp,
                                fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    AnimatedVisibility(
                        visible = showName,
                        enter = MiooMotion.softExpandEnter(reducedMotion),
                        exit = MiooMotion.softExpandExit(reducedMotion)
                    ) {
                        BasicTextField(name, { onIdentityChange(title, it) }, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                                .handoffPanelToKeyboardOnTap(inputPanel) { com.mioo.dao.ui.components.showSystemIme(view, keyboardController) }
                                .onFocusChanged { if (it.isFocused) inputPanel.onEditorFocused() },
                            enabled = !isReplying && !loadingDraft, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { field ->
                                Box {
                                    if (name.isEmpty()) Text("名称（选填）", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    field()
                                }
                            })
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
                var displayedQuotedPostNo by remember { mutableStateOf(quotedPostNo) }
                if (quotedPostNo != null) displayedQuotedPostNo = quotedPostNo
                AnimatedVisibility(
                    visible = quotedPostNo != null,
                    modifier = if (fullScreen) Modifier.padding(horizontal = 12.dp) else Modifier,
                    enter = MiooMotion.softExpandEnter(reducedMotion),
                    exit = MiooMotion.softExpandExit(reducedMotion)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .background(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedContent(
                            targetState = displayedQuotedPostNo.orEmpty(),
                            transitionSpec = {
                                if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                else fadeIn(tween(140)) togetherWith fadeOut(tween(100))
                            },
                            label = "quotedPostText"
                        ) { no ->
                            Text(
                                text = "正在引用: >>No.$no",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        IconButton(
                            onClick = onCancelQuote,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "取消引用",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                var displayedAttachedImageUri by remember { mutableStateOf(attachedImageUri) }
                if (attachedImageUri != null) displayedAttachedImageUri = attachedImageUri
                AnimatedVisibility(
                    visible = attachedImageUri != null,
                    modifier = if (fullScreen) Modifier.padding(horizontal = 12.dp) else Modifier,
                    enter = MiooMotion.softExpandEnter(reducedMotion),
                    exit = MiooMotion.softExpandExit(reducedMotion)
                ) {
                    displayedAttachedImageUri?.let { uri ->
                        com.mioo.dao.ui.components.LocalImagePreview(uri,
                            modifier = Modifier.padding(vertical = 6.dp),
                            attachment = true, attachmentBackground = if (fullScreen) paper else readingComposerColor(),
                            onClick = ::openDoodlePad,
                            onRemove = { attachedImageUri = null })
                    }
                }

                if (fullScreen) {
                    BasicTextField(textFieldValue, { applyEdit(it) },
                        Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp, vertical = 8.dp)
                            .handoffPanelToKeyboardOnTap(inputPanel) { com.mioo.dao.ui.components.showSystemIme(view, keyboardController) }
                            .onFocusChanged { if (it.isFocused) inputPanel.onEditorFocused() },
                        enabled = !isReplying && !loadingDraft,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 25.sp,
                            color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorationBox = { field ->
                            Box(Modifier.fillMaxSize()) {
                                if (textFieldValue.text.isEmpty()) Text("正文内容", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                field()
                            }
                        })
                    if (layoutPhase >= 2) {
                        com.mioo.dao.ui.components.QuickInputBar(
                            onInsert = { item ->
                                val offset = item.cursorOffsetFromEnd.coerceIn(0, item.content.length)
                                insertPair(item.content.dropLast(offset), item.content.takeLast(offset))
                            }, onUndo = { restoreEdit(true) }, onRedo = { restoreEdit(false) },
                            canUndo = editorState.undo.isNotEmpty(), canRedo = editorState.redo.isNotEmpty(), enabled = !isReplying && !loadingDraft
                        )
                    } else {
                        Spacer(Modifier.height(40.dp))
                    }
                } else OutlinedTextField(
                    value = textFieldValue,
                    onValueChange = { applyEdit(it) },
                    enabled = !isReplying && !loadingDraft,
                    trailingIcon = {
                        IconButton(onClick = { hideSystemIme(); closeToolPanels(); onOpen() }) {
                            Icon(
                                if (isMiuix) HyperIcons.ExpandFull else Icons.Outlined.OpenInFull,
                                "全屏创作",
                                Modifier.size(18.dp)
                            )
                        }
                    },
                    placeholder = { Text("回复...", style = MaterialTheme.typography.bodyMedium) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(inputFocusRequester)
                        .handoffPanelToKeyboardOnTap(inputPanel) { com.mioo.dao.ui.components.showSystemIme(view, keyboardController) }
                        .onFocusChanged { focusState ->
                            inputFocused = focusState.isFocused
                            if (focusState.isFocused) {
                                onBeginEditing()
                                inputPanel.onEditorFocused()
                            }
                        },
                    maxLines = 4,
                    shape = if (isMiuix) com.mioo.dao.ui.theme.MiuixCardShapes.radius16 else RoundedCornerShape(12.dp),
                    colors = if (isMiuix) {
                        OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onTertiaryContainer,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.secondaryContainer,
                            unfocusedContainerColor = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.secondaryContainer
                        )
                    } else {
                        OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        )
                    }
                )

            }
            }
            if (!fullScreen && layoutPhase < 2) {
                Spacer(Modifier.fillMaxWidth().navigationBarsPadding().height(56.dp))
            }
            if ((fullScreen && layoutPhase >= 3) || (!fullScreen && layoutPhase >= 2)) Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Cookie selector
                    CookieSelector(
                        cookies = cookies,
                        selectedIndex = selectedCookieIndex,
                        expanded = cookieMenuExpanded,
                        onExpandedChange = { cookieMenuExpanded = it },
                        onSelect = onCookieSelect
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    // 骰娘 · 颜文字 · 图片（同组）
                    ComposerToolButtons(
                        diceSelected = false,
                        kaomojiSelected = kaomojiMenuExpanded,
                        hasImage = attachedImageUri != null,
                        onDiceClick = { if (!loadingDraft) { onBeginEditing(); showDiceDialog = true } },
                        onDoodleClick = { if (!loadingDraft) { onBeginEditing(); openDoodlePad() } },
                        onKaomojiClick = {
                            if (!loadingDraft) onBeginEditing()
                            inputPanel.toggle(
                                onHideIme = {
                                    com.mioo.dao.ui.components.hideSystemImeKeepingFocus(
                                        view = view,
                                        keyboardController = keyboardController
                                    )
                                }
                            )
                        },
                        onImageClick = {
                            if (!loadingDraft) {
                                onBeginEditing()
                                closeToolPanels()
                                imagePickerLauncher.launch("image/*")
                            }
                        }
                    )

                    if (!fullScreen) {
                    Spacer(modifier = Modifier.width(4.dp))

                    // Send Button
                    val reducedMotion = isReducedMotionEnabled()
                    val isSendActive = canSend
                    if (isMiuix) {
                        val sendInteraction = remember { MutableInteractionSource() }
                        val sendPressScale = rememberPressScale(sendInteraction, MiooMotion.ScalePress, enabled = isSendActive)
                        val sendBg by animateColorAsState(
                            targetValue = if (isSendActive) {
                                top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.primary
                            } else {
                                top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.secondaryContainer
                            },
                            animationSpec = MiooMotion.colorTween(reducedMotion),
                            label = "replySendBg"
                        )
                        val sendTint by animateColorAsState(
                            targetValue = if (isSendActive) {
                                top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onPrimary
                            } else {
                                top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onSurfaceVariantActions
                            },
                            animationSpec = MiooMotion.colorTween(reducedMotion),
                            label = "replySendTint"
                        )
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .graphicsPressScale(sendPressScale)
                                .clip(CircleShape)
                                .background(sendBg)
                                .clickable(
                                    enabled = isSendActive,
                                    interactionSource = sendInteraction,
                                    indication = androidx.compose.foundation.LocalIndication.current
                                ) { send() },
                            contentAlignment = Alignment.Center
                        ) {
                            Crossfade(
                                targetState = isReplying,
                                animationSpec = MiooMotion.colorTween(reducedMotion),
                                label = "miuixCompactReplySendState"
                            ) { replying ->
                                if (replying) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = sendTint
                                    )
                                } else {
                                    Icon(
                                        imageVector = HyperIcons.SendPlane,
                                        contentDescription = "发送",
                                        modifier = Modifier.size(17.dp),
                                        tint = sendTint
                                    )
                                }
                            }
                        }
                    } else {
                    val sendIconColor by animateColorAsState(
                        targetValue = if (isSendActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        },
                        animationSpec = MiooMotion.colorTween(reducedMotion),
                        label = "md3ReplySendIconTint"
                    )

                    IconButton(
                        onClick = { send() },
                        enabled = isSendActive
                    ) {
                        Crossfade(
                            targetState = isReplying,
                            animationSpec = MiooMotion.colorTween(reducedMotion),
                            label = "md3CompactReplySendState"
                        ) { replying ->
                            if (replying) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Send,
                                    contentDescription = "发送",
                                    tint = sendIconColor
                                )
                            }
                        }
                    }
                    }
                    }
                }

            if (layoutPhase >= 3) {
                com.mioo.dao.ui.components.ComposerInputPanelSlot(inputPanel, onInsert = ::insertAtCursor)
            } else if (!fullScreen && layoutPhase == 2) {
                Spacer(Modifier.fillMaxWidth().navigationBarsPadding())
            }
        }
    }

    if (showDiceDialog) {
        DiceDialog(
            onDismiss = { showDiceDialog = false },
            onInsert = { expr ->
                insertAtCursor(expr)
                showDiceDialog = false
            }
        )
    }

    if (showCookieConfirmation) {
        ConfirmSendCookieDialog(cookies = cookies, notes = cookieNotes, selectedIndex = selectedCookieIndex,
            onDismiss = { showCookieConfirmation = false }, onConfirm = { index, cookie ->
                showCookieConfirmation = false
                submit(cookie, index)
            })
    }

}
