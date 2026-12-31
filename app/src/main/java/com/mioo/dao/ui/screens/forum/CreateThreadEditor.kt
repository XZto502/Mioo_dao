package com.mioo.dao.ui.screens.forum

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import com.mioo.dao.ui.theme.MiooMotion
import com.mioo.dao.ui.theme.isReducedMotionEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mioo.dao.data.local.DraftEntity
import com.mioo.dao.data.local.PostDraftContent
import com.mioo.dao.data.model.ForumGroup
import com.mioo.dao.data.model.filterSelectableTimelineForumGroups
import com.mioo.dao.ui.components.ComposerToolButtons
import com.mioo.dao.ui.components.DoodlePadSheet
import com.mioo.dao.ui.components.PostBoardPickerSheet
import com.mioo.dao.ui.components.filterPostDraftsForBoard
import com.mioo.dao.ui.components.handoffPanelToKeyboardOnTap
import com.mioo.dao.ui.components.isPostableBoardId
import com.mioo.dao.ui.components.resolvePostBoardDisplayName
import com.mioo.dao.ui.components.resolveDraftStorageTarget
import com.mioo.dao.ui.components.CookieSelector
import com.mioo.dao.ui.components.ConfirmSendCookieDialog
import com.mioo.dao.ui.components.DiceDialog
import com.mioo.dao.ui.theme.ImmersiveDialogEffect
import com.mioo.dao.ui.theme.findActivity
import com.mioo.dao.ui.theme.immersiveDialogProperties

/** Page-root overlay: one Activity window owns editing, keyboard and system insets. */
@Composable
fun CreateThreadEditor(
    cookies: List<String>,
    selectedCookieIndex: Int,
    confirmCookieBeforeSend: Boolean,
    cookieNotes: Map<String, String>,
    initialBoardId: String,
    initialBoardName: String,
    forumGroups: List<ForumGroup> = emptyList(),
    pinnedForums: List<String> = emptyList(),
    onRetryLoadForums: () -> Unit = {},
    initialContent: String = "",
    initialTitle: String = "",
    initialName: String = "",
    drafts: List<DraftEntity> = emptyList(),
    onRecoverySnapshot: (DraftEntity?) -> Unit,
    onSelectDraft: (DraftEntity) -> Unit,
    onSaveDraft: ((String, String, String, String, String, (Boolean) -> Unit) -> Unit)?,
    onCookieSelect: (Int) -> Unit,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, Uri?, String?) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val reducedMotion = isReducedMotionEnabled()
    val scope = rememberCoroutineScope()
    // Follow the app theme, including an explicit light/dark override in settings.
    val isDark = scheme.background.luminance() < 0.5f
    val surfaceTheme = com.mioo.dao.ui.theme.LocalCustomSurfaceTheme.current
    val isMiuix = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    val miuixColors = if (isMiuix) top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme else null
    val isMiuixDefault = isMiuix && surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.NONE
    val pageBg = when {
        isMiuixDefault -> scheme.background
        surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.GREEN_ISLAND -> if (isDark) Color(0xFF101913) else Color(0xFFE6EFE7)
        surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.WEB_CLASSIC -> if (isDark) Color(0xFF1A1412) else Color(0xFFFFFFEE)
        isDark -> Color(0xFF0E1015)
        else -> Color(0xFFF0F2F6)
    }
    val paperColor = when {
        isMiuixDefault -> scheme.surface
        surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.GREEN_ISLAND -> if (isDark) Color(0xFF17231B) else Color(0xFFF4F9F4)
        surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.WEB_CLASSIC -> if (isDark) Color(0xFF251D1A) else Color(0xFFF0E0D6)
        isDark -> Color(0xFF16181E)
        else -> Color.White
    }
    val capsuleColor = when {
        isMiuixDefault -> scheme.surface
        surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.GREEN_ISLAND -> if (isDark) Color(0xFF17231B) else Color(0xFFF4F9F4)
        surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.WEB_CLASSIC -> if (isDark) Color(0xFF251D1A) else Color(0xFFF0E0D6)
        isDark -> Color(0xFF181A20)
        else -> Color.White
    }
    val context = LocalContext.current
    val view = LocalView.current
    val window = context.findActivity()?.window
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current

    DisposableEffect(window, view, isDark) {
        val controller = window?.let { WindowInsetsControllerCompat(it, view) }
        val oldStatus = controller?.isAppearanceLightStatusBars
        val oldNavigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = !isDark
        controller?.isAppearanceLightNavigationBars = !isDark
        onDispose {
            val restoredStatus = com.mioo.dao.ui.theme.activeLightStatusBarsOverride ?: oldStatus
            if (restoredStatus != null) controller?.isAppearanceLightStatusBars = restoredStatus
            if (oldNavigation != null) controller?.isAppearanceLightNavigationBars = oldNavigation
        }
    }

    var title by remember { mutableStateOf(initialTitle) }
    var name by remember { mutableStateOf(initialName) }
    var body by remember { mutableStateOf(TextFieldValue(initialContent, TextRange(initialContent.length))) }
    val quickUndo = remember { mutableStateListOf<TextFieldValue>() }
    val quickRedo = remember { mutableStateListOf<TextFieldValue>() }
    fun updateBody(value: TextFieldValue) {
        if (value.text != body.text) {
            quickUndo.add(body.copy(composition = null))
            if (quickUndo.size > 100) quickUndo.removeAt(0)
            quickRedo.clear()
        }
        body = value
    }
    var savedFields by remember { mutableStateOf(PostDraftContent(initialTitle, initialName, initialContent)) }
    var image by remember { mutableStateOf<Uri?>(null) }
    var showDoodlePad by remember { mutableStateOf(false) }
    fun openDoodlePad() {
        keyboard?.hide()
        focus.clearFocus(force = true)
        showDoodlePad = true
    }
    var nameExpanded by remember { mutableStateOf(false) }
    var cookiesExpanded by remember { mutableStateOf(false) }
    var showCookieConfirmation by remember { mutableStateOf(false) }
    val inputPanel = com.mioo.dao.ui.components.rememberComposerInputPanelState()
    val kaomojiExpanded = inputPanel.expanded
    var diceOpen by remember { mutableStateOf(false) }
    var draftsOpen by remember { mutableStateOf(false) }
    var boardPickerOpen by remember { mutableStateOf(false) }
    val selectableGroups = remember(forumGroups) { filterSelectableTimelineForumGroups(forumGroups) }
    val sanitizedInitialBoardId = remember(initialBoardId) {
        initialBoardId.trim().takeIf(::isPostableBoardId).orEmpty()
    }
    var selectedBoardId by remember { mutableStateOf(sanitizedInitialBoardId) }
    var selectedBoardName by remember {
        mutableStateOf(if (sanitizedInitialBoardId.isNotEmpty()) initialBoardName.trim() else "")
    }
    var savedBoardId by remember { mutableStateOf(sanitizedInitialBoardId) }
    val hasValidTargetBoard = isPostableBoardId(selectedBoardId)
    val displayedBoardName = remember(selectedBoardId, selectedBoardName, selectableGroups) {
        resolvePostBoardDisplayName(selectedBoardId, selectedBoardName, selectableGroups)
    }
    val visibleDrafts = remember(drafts, selectedBoardId) {
        filterPostDraftsForBoard(drafts, selectedBoardId)
    }
    var confirmLeave by remember { mutableStateOf(false) }
    var draftToOpen by remember { mutableStateOf<DraftEntity?>(null) }
    var saving by remember { mutableStateOf(false) }
    val nameFocus = remember { FocusRequester() }
    val fields = PostDraftContent(title, name, body.text)
    val textChanged = fields != savedFields || (savedFields.hasContent && selectedBoardId != savedBoardId)
    val dirty = textChanged || image != null
    val busy = saving || isSubmitting
    if (onSaveDraft != null) {
        val snapshot = remember(textChanged, fields, selectedBoardId, displayedBoardName) {
            if (textChanged && fields.hasContent) {
                val board = resolveDraftStorageTarget(selectedBoardId, displayedBoardName)
                fields.toDraft(board.id, board.name)
            } else null
        }
        LaunchedEffect(snapshot) {
            if (snapshot != null) delay(400)
            onRecoverySnapshot(snapshot)
        }
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val latestSnapshot by rememberUpdatedState(snapshot)
        DisposableEffect(lifecycle) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) onRecoverySnapshot(latestSnapshot)
            }
            lifecycle.addObserver(observer)
            onDispose { lifecycle.removeObserver(observer) }
        }
    }
    fun openBoardPicker() {
        if (busy) return
        keyboard?.hide()
        focus.clearFocus(force = true)
        inputPanel.close()
        draftsOpen = false
        if (selectableGroups.isEmpty()) onRetryLoadForums()
        boardPickerOpen = true
    }
    val canSend = !busy && (body.text.isNotBlank() || image != null)
    val sendActiveBg = miuixColors?.primary ?: scheme.primary
    val sendActiveFg = miuixColors?.onPrimary ?: scheme.onPrimary
    val sendDisabledBg = miuixColors?.secondaryContainer ?: scheme.surfaceVariant
    val sendDisabledFg = miuixColors?.onSurfaceVariantSummary ?: scheme.onSurfaceVariant.copy(alpha = 0.45f)
    val sendColor by animateColorAsState(if (canSend) sendActiveBg else sendDisabledBg, label = "postSendColor")
    val sendTextColor by animateColorAsState(if (canSend) sendActiveFg else sendDisabledFg, label = "postSendTextColor")
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) image = uri
    }

    LaunchedEffect(nameExpanded) {
        if (nameExpanded) {
            nameFocus.requestFocus()
            keyboard?.show()
        }
    }

    fun finishAction() {
        confirmLeave = false
        keyboard?.hide()
        focus.clearFocus(force = true)
        val selected = draftToOpen
        draftToOpen = null
        if (selected == null) onDismiss() else onSelectDraft(selected)
    }
    fun save(leave: Boolean) {
        val saveDraft = onSaveDraft ?: return
        if (busy || !fields.hasContent) return
        val snapshot = fields
        val snapshotBoardId = selectedBoardId
        val snapshotBoardName = displayedBoardName
        saving = true
        saveDraft(snapshotBoardId, snapshotBoardName, snapshot.title, snapshot.name, snapshot.content) { success ->
            saving = false
            if (success) {
                savedFields = snapshot
                savedBoardId = snapshotBoardId
                if (leave) finishAction()
            }
        }
    }
    fun requestClose() {
        if (busy) return
        when {
            boardPickerOpen -> boardPickerOpen = false
            draftsOpen -> draftsOpen = false
            kaomojiExpanded -> inputPanel.close()
            dirty -> confirmLeave = true
            else -> onDismiss()
        }
    }
    fun insert(text: String) {
        if (busy) return
        val start = body.selection.min.coerceIn(0, body.text.length)
        val end = body.selection.max.coerceIn(start, body.text.length)
        val prefix = if (start > 0 && !body.text[start - 1].isWhitespace()) " " else ""
        val inserted = prefix + text
        updateBody(TextFieldValue(body.text.replaceRange(start, end, inserted), TextRange(start + inserted.length)))
    }
    BackHandler(enabled = !confirmLeave && !diceOpen && !showDoodlePad && !boardPickerOpen) { requestClose() }

    // Background precedes all insets: both system-bar regions stay completely opaque.
    CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
    Box(Modifier.fillMaxSize().zIndex(100f)) {
    Box(
        Modifier.fillMaxSize().background(pageBg)
            .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { requestClose() }, enabled = !busy, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "关闭")
                }
                Column(Modifier.weight(1f).padding(start = 2.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("发表新串", fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    val animDuration = if (reducedMotion) 0 else 180
                    val pillBg by animateColorAsState(
                        targetValue = if (hasValidTargetBoard && !boardPickerOpen) scheme.primary.copy(alpha = 0.12f) else scheme.primaryContainer,
                        animationSpec = MiooMotion.tweenOut(animDuration),
                        label = "boardPillBg"
                    )
                    val pillContent by animateColorAsState(
                        targetValue = if (hasValidTargetBoard && !boardPickerOpen) scheme.primary else scheme.onPrimaryContainer,
                        animationSpec = MiooMotion.tweenOut(animDuration),
                        label = "boardPillContent"
                    )
                    val arrowRotation by animateFloatAsState(
                        targetValue = if (boardPickerOpen) 180f else 0f,
                        animationSpec = MiooMotion.tweenOut(animDuration),
                        label = "boardPillArrow"
                    )
                    Box(
                        modifier = Modifier
                            .heightIn(min = 24.dp)
                            .clip(CircleShape)
                            .background(pillBg)
                            .clickable(enabled = !busy, role = Role.DropdownList, onClick = ::openBoardPicker)
                            .padding(start = 9.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (hasValidTargetBoard) displayedBoardName else "选择板块",
                                color = pillContent,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Default.ExpandMore,
                                contentDescription = "切换发布板块",
                                tint = pillContent,
                                modifier = Modifier.size(14.dp).rotate(arrowRotation)
                            )
                        }
                    }
                }
                IconButton(onClick = {
                    keyboard?.hide()
                    focus.clearFocus(force = true)
                    inputPanel.close()
                    draftsOpen = true
                }, enabled = !busy, modifier = Modifier.size(40.dp)) {
                    Box {
                        Icon(Icons.Outlined.Description, contentDescription = "选择草稿")
                        androidx.compose.animation.AnimatedVisibility(
                            visible = visibleDrafts.isNotEmpty(),
                            enter = MiooMotion.softEnter(reducedMotion),
                            exit = MiooMotion.softExit(reducedMotion),
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(scheme.error))
                        }
                    }
                }
                if (onSaveDraft != null) IconButton(onClick = { save(false) }, enabled = fields.hasContent && !busy, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Outlined.Save, contentDescription = "保存草稿")
                }
                Button(
                    onClick = {
                        keyboard?.hide()
                        focus.clearFocus(force = true)
                        if (!hasValidTargetBoard) {
                            Toast.makeText(context, "请先选择发布板块", Toast.LENGTH_SHORT).show()
                            openBoardPicker()
                        } else if (confirmCookieBeforeSend) {
                            showCookieConfirmation = true
                        } else {
                            onSubmit(selectedBoardId, displayedBoardName, title, name.ifBlank { "无名氏" }, body.text, image, null)
                        }
                    },
                    enabled = canSend, shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = sendColor, contentColor = sendTextColor,
                        disabledContainerColor = sendColor, disabledContentColor = sendTextColor)
                ) {
                    Crossfade(
                        targetState = isSubmitting,
                        animationSpec = MiooMotion.colorTween(reducedMotion),
                        label = "postSendIcon"
                    ) { submitting ->
                        if (submitting) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    AnimatedContent(
                        targetState = isSubmitting,
                        transitionSpec = { MiooMotion.topBarSwapTransition(reducedMotion) },
                        label = "postSendLabel"
                    ) { submitting ->
                        Text(if (submitting) "发送中" else "发送", fontSize = 13.sp)
                    }
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(20.dp), color = paperColor
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BasicTextField(
                            value = title, onValueChange = { title = it }, singleLine = true,
                            enabled = !busy,
                            modifier = Modifier.weight(1f)
                                .handoffPanelToKeyboardOnTap(inputPanel) { com.mioo.dao.ui.components.showSystemIme(view, keyboard) }
                                .onFocusChanged { if (it.isFocused) inputPanel.onEditorFocused() },
                            textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface),
                            cursorBrush = SolidColor(scheme.primary),
                            decorationBox = { input -> Box {
                                if (title.isEmpty()) Text("标题（选填）", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = miuixColors?.onSurfaceVariantSummary ?: scheme.onSurfaceVariant.copy(alpha = 0.45f))
                                input()
                            } }
                        )
                        Surface(
                            onClick = {
                                if (nameExpanded) { focus.clearFocus(); keyboard?.hide() }
                                nameExpanded = !nameExpanded
                            }, shape = CircleShape,
                            color = when {
                                isMiuixDefault -> miuixColors?.secondaryContainer ?: scheme.surfaceVariant
                                surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.GREEN_ISLAND -> if (isDark) Color(0xFF203025) else Color(0xFFE2EEE4)
                                surfaceTheme == com.mioo.dao.ui.theme.CustomSurfaceTheme.WEB_CLASSIC -> if (isDark) Color(0xFF312622) else Color(0xFFE6D3C7)
                                isDark -> Color(0xFF22252D)
                                else -> Color(0xFFF2F4F8)
                            }, modifier = Modifier.widthIn(max = 140.dp)
                        ) {
                            Text(name.ifBlank { "无名氏" }, Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                fontSize = 12.sp, fontWeight = FontWeight.Medium, color = miuixColors?.onSurfaceVariantSummary ?: scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    AnimatedVisibility(
                        visible = nameExpanded,
                        enter = MiooMotion.softExpandEnter(reducedMotion),
                        exit = MiooMotion.softExpandExit(reducedMotion)
                    ) {
                        BasicTextField(
                            value = name, onValueChange = { name = it }, singleLine = true,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                                .focusRequester(nameFocus)
                                .handoffPanelToKeyboardOnTap(inputPanel) { com.mioo.dao.ui.components.showSystemIme(view, keyboard) }
                                .onFocusChanged { if (it.isFocused) inputPanel.onEditorFocused() },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface), cursorBrush = SolidColor(scheme.primary),
                            decorationBox = { input -> Box {
                                if (name.isEmpty()) Text("名称（选填，默认无名氏）", style = MaterialTheme.typography.bodyMedium, color = miuixColors?.onSurfaceVariantSummary ?: scheme.onSurfaceVariant.copy(alpha = 0.45f))
                                input()
                            } }
                        )
                    }
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = miuixColors?.dividerLine ?: scheme.outlineVariant.copy(alpha = 0.3f))
                    BasicTextField(
                        value = body, onValueChange = { updateBody(it) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().weight(1f).padding(16.dp)
                            .handoffPanelToKeyboardOnTap(inputPanel) { com.mioo.dao.ui.components.showSystemIme(view, keyboard) }
                            .onFocusChanged { if (it.isFocused) inputPanel.onEditorFocused() },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp, lineHeight = 24.sp, color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        decorationBox = { input -> Box(Modifier.fillMaxSize()) {
                            if (body.text.isEmpty()) Text("正文内容…", fontSize = 15.5.sp, lineHeight = 24.sp, color = miuixColors?.onSurfaceVariantSummary ?: scheme.onSurfaceVariant.copy(alpha = 0.42f))
                            input()
                        } }
                    )
                    var displayedImage by remember { mutableStateOf(image) }
                    if (image != null) displayedImage = image
                    AnimatedVisibility(
                        visible = image != null,
                        enter = MiooMotion.softExpandEnter(reducedMotion),
                        exit = MiooMotion.softExpandExit(reducedMotion)
                    ) {
                        displayedImage?.let { uri ->
                            com.mioo.dao.ui.components.LocalImagePreview(uri,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                attachment = true, onClick = { if (!busy) openDoodlePad() },
                                onRemove = { if (!busy) image = null })
                        }
                    }
                    com.mioo.dao.ui.components.QuickInputBar(
                        onInsert = { item ->
                            if (busy) return@QuickInputBar
                            val start = body.selection.min
                            val end = body.selection.max
                            val offset = item.cursorOffsetFromEnd.coerceIn(0, item.content.length)
                            val prefix = item.content.dropLast(offset)
                            val suffix = item.content.takeLast(offset)
                            val selected = if (offset > 0) body.text.substring(start, end) else ""
                            updateBody(TextFieldValue(body.text.replaceRange(start, end, prefix + selected + suffix),
                                TextRange(start + prefix.length + selected.length)))
                        },
                        onUndo = { if (!busy && quickUndo.isNotEmpty()) { quickRedo.add(body); body = quickUndo.removeAt(quickUndo.lastIndex) } },
                        onRedo = { if (!busy && quickRedo.isNotEmpty()) { quickUndo.add(body); body = quickRedo.removeAt(quickRedo.lastIndex) } },
                        canUndo = !busy && quickUndo.isNotEmpty(), canRedo = !busy && quickRedo.isNotEmpty()
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (cookies.isNotEmpty()) CookieSelector(cookies, selectedCookieIndex, cookiesExpanded,
                    { cookiesExpanded = it }, onCookieSelect, containerColor = capsuleColor)
                Spacer(Modifier.weight(1f))
                ComposerToolButtons(
                    diceSelected = diceOpen, kaomojiSelected = kaomojiExpanded, hasImage = image != null,
                    onDiceClick = { if (!busy) diceOpen = true },
                    onKaomojiClick = {
                        if (busy) return@ComposerToolButtons
                        inputPanel.toggle(
                            onHideIme = {
                                com.mioo.dao.ui.components.hideSystemImeKeepingFocus(
                                    view = view,
                                    keyboardController = keyboard
                                )
                            }
                        )
                    },
                    onImageClick = { if (!busy) { inputPanel.close(); imagePicker.launch("image/*") } },
                    onDoodleClick = {
                        if (busy) return@ComposerToolButtons
                        inputPanel.close()
                        openDoodlePad()
                    },
                    containerColor = capsuleColor
                )
            }
            com.mioo.dao.ui.components.ComposerInputPanelSlot(inputPanel, onInsert = ::insert)
        }
        AnimatedVisibility(visible = draftsOpen,
            enter = fadeIn(tween(if (reducedMotion) 0 else 200)),
            exit = fadeOut(tween(if (reducedMotion) 0 else 180))) {
            PostDraftPicker(visibleDrafts, reducedMotion = reducedMotion, showingAllBoards = !hasValidTargetBoard, onDismiss = { draftsOpen = false }, onSelect = { draft ->
                draftsOpen = false
                scope.launch {
                    if (!reducedMotion) delay(180)
                    if (dirty) { draftToOpen = draft; confirmLeave = true } else onSelectDraft(draft)
                }
            })
        }
    }
        if (boardPickerOpen) {
            PostBoardPickerSheet(
                selectedBoardId = selectedBoardId,
                forumGroups = forumGroups,
                pinnedForums = pinnedForums,
                onRetryLoadForums = onRetryLoadForums,
                onSelect = { forum ->
                    selectedBoardId = forum.id
                    selectedBoardName = forum.name
                    boardPickerOpen = false
                },
                onDismiss = { boardPickerOpen = false }
            )
        }
        if (showDoodlePad) DoodlePadSheet(
            baseImageUri = image,
            onDismiss = { showDoodlePad = false },
            onExport = { image = it }
        )
    }
    }
    if (showCookieConfirmation) {
        ConfirmSendCookieDialog(cookies = cookies, notes = cookieNotes, selectedIndex = selectedCookieIndex,
            onDismiss = { showCookieConfirmation = false }, onConfirm = { index, cookie ->
                showCookieConfirmation = false
                onCookieSelect(index)
                if (hasValidTargetBoard) {
                    onSubmit(selectedBoardId, displayedBoardName, title, name.ifBlank { "无名氏" }, body.text, image, cookie)
                } else {
                    Toast.makeText(context, "请先选择发布板块", Toast.LENGTH_SHORT).show()
                    openBoardPicker()
                }
            })
    }
    if (diceOpen) DiceDialog(onDismiss = { diceOpen = false }, onInsert = { insert(it); diceOpen = false })
    if (confirmLeave) {
        val leaveTitle = if (onSaveDraft != null) "是否保存草稿？" else "放弃本次编辑？"
        val leaveMessage = buildString {
            append(if (onSaveDraft != null) "保存后可从草稿箱继续编辑。" else "草稿箱已关闭。")
            append("放弃将清空本次修改，已保存的草稿不受影响。")
            if (image != null) append("\n图片不会存入草稿，继续编辑时需重新选择。")
        }
        if (com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX) {
            com.mioo.dao.ui.designsystem.DaoSuperDialogHost(
                title = leaveTitle,
                summary = leaveMessage,
                onDismiss = { if (!saving) { confirmLeave = false; draftToOpen = null } }
            ) { _, dismissThen ->
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    com.mioo.dao.ui.designsystem.DaoActionButton(
                        text = "放弃",
                        onClick = { if (!saving) dismissThen { finishAction() } },
                        enabled = !saving,
                        modifier = Modifier.weight(1f)
                    )
                    if (onSaveDraft != null) {
                        com.mioo.dao.ui.designsystem.DaoActionButton(
                            text = if (saving) "保存中…" else "保存草稿",
                            onClick = { save(true) },
                            primary = true,
                            enabled = fields.hasContent && !saving,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            com.mioo.dao.ui.designsystem.DaoAnimatedAlertDialog(
                onDismissRequest = { if (!saving) { confirmLeave = false; draftToOpen = null } },
                lightStatusAppearance = !isDark,
                icon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                title = { Text(leaveTitle) },
                text = { Text(leaveMessage) },
                confirmButton = { _ ->
                    if (onSaveDraft != null) FilledTonalButton(onClick = { save(true) }, enabled = fields.hasContent && !saving) { Text(if (saving) "保存中…" else "保存草稿") }
                },
                dismissButton = { dismiss ->
                    FilledTonalButton(
                        onClick = { if (!saving) dismiss { finishAction() } },
                        enabled = !saving,
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = scheme.surfaceVariant, contentColor = scheme.onSurfaceVariant)
                    ) { Text("放弃") }
                }
            )
        }
    }
}
