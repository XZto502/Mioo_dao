package com.mioo.dao.ui.screens.usersystem

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mioo.dao.data.repository.SettingsRepository
import com.squareup.moshi.JsonReader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okio.Buffer
import javax.inject.Inject

sealed interface BatchSyncState {
    data object Idle : BatchSyncState
    data class Syncing(val completed: Int, val total: Int) : BatchSyncState
    data class Done(val added: Int, val skipped: Int, val failed: Int) : BatchSyncState
}

data class UserSystemBanner(
    val id: Long,
    val message: String,
    val isError: Boolean = false
)

data class UserSystemUiState(
    val importedCookiesCount: Int = 0,
    val importedCookieHashes: Set<String> = emptySet(),
    val importedCookieNames: List<String> = emptyList(),
    val activeCookieHash: String? = null,
    val detectedExportCookie: ExportedCookiePayload? = null,
    val cookieListExportUrls: List<String> = emptyList(),
    val hasScannedCookieList: Boolean = false,
    val batchSyncState: BatchSyncState = BatchSyncState.Idle,
    val isApplyingSwitchTo: Boolean = false,
    val banner: UserSystemBanner? = null
)

@HiltViewModel
class UserSystemViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserSystemUiState())
    val uiState: StateFlow<UserSystemUiState> = _uiState.asStateFlow()

    private var syncSessionId = 0
    private var bannerNonce = 0L

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                val list = settings.cookiesList
                val hashes = list.mapNotNull { extractCookieHashPure(it) }.toSet()
                val names = list.mapNotNull { extractCookieNamePure(it).takeIf { n -> n.isNotBlank() } }
                    .distinct()
                val activeHash = list.getOrNull(settings.selectedCookieIndex)
                    ?.let { extractCookieHashPure(it) }
                _uiState.update { state ->
                    state.copy(
                        importedCookiesCount = list.size,
                        importedCookieHashes = hashes,
                        importedCookieNames = names,
                        activeCookieHash = activeHash
                    )
                }
            }
        }
    }

    fun onPageNavigated() {
        syncSessionId += 1
        _uiState.update {
            it.copy(
                detectedExportCookie = null,
                cookieListExportUrls = emptyList(),
                hasScannedCookieList = false,
                batchSyncState = BatchSyncState.Idle
            )
        }
    }

    fun onExportQrDetected(qrSrc: String?) {
        val payload = decodeExportQrPayload(qrSrc) ?: return
        _uiState.update { it.copy(detectedExportCookie = payload) }
    }

    fun onCookieListScanned(exportUrlsJson: String) {
        val parsed = parseJsonStringArray(exportUrlsJson)
            .filter { classifyUserSystemUrl(it) == UserSystemUrlDecision.ALLOW_IN_WEBVIEW }
            .distinct()
        _uiState.update { it.copy(cookieListExportUrls = parsed, hasScannedCookieList = true) }
    }

    fun importDetectedCookie(selectAsActive: Boolean) {
        val payload = _uiState.value.detectedExportCookie ?: return
        viewModelScope.launch {
            val summary = settingsRepository.upsertImportedCookies(
                cookies = listOf(payload.rawJson),
                selectTargetHash = if (selectAsActive) payload.cookie else null
            )
            val displayName = payload.name.ifBlank { payload.cookie.take(8) }
            val message = when {
                summary.addedCount > 0 && selectAsActive -> "已导入并启用饼干：$displayName"
                summary.addedCount > 0 -> "已导入饼干：$displayName"
                selectAsActive -> "已设为当前发言饼干：$displayName"
                else -> "该饼干已在喵岛中：$displayName"
            }
            showBanner(message)
        }
    }

    fun selectDetectedCookieAsActive() {
        val payload = _uiState.value.detectedExportCookie ?: return
        viewModelScope.launch {
            val selected = settingsRepository.selectCookieByHash(payload.cookie)
            val displayName = payload.name.ifBlank { payload.cookie.take(8) }
            if (selected) {
                showBanner("已设为当前发言饼干：$displayName")
            } else {
                importDetectedCookie(selectAsActive = true)
            }
        }
    }

    fun markSwitchToLoading() {
        _uiState.update { it.copy(isApplyingSwitchTo = true) }
    }

    fun handleSwitchToExportResult(html: String, error: String) {
        _uiState.update { it.copy(isApplyingSwitchTo = false) }
        if (error.isNotBlank()) {
            showBanner("同步饼干失败：$error（可点「二维码」手动导入）", isError = true)
            return
        }
        val qrSrc = extractExportQrSrcFromHtml(html)
        val payload = decodeExportQrPayload(qrSrc)
        if (payload == null) {
            showBanner("未能从导出页解析饼干（可点「二维码」手动导入）", isError = true)
            return
        }
        viewModelScope.launch {
            settingsRepository.upsertImportedCookies(
                cookies = listOf(payload.rawJson),
                selectTargetHash = payload.cookie
            )
            val displayName = payload.name.ifBlank { payload.cookie.take(8) }
            showBanner("已同步并设为当前饼干：$displayName")
        }
    }

    fun beginBatchSync(): Pair<Int, List<String>>? {
        val state = _uiState.value
        if (state.batchSyncState is BatchSyncState.Syncing) return null
        val urls = state.cookieListExportUrls
        if (urls.isEmpty()) {
            showBanner("未在当前页面发现可同步的饼干", isError = true)
            return null
        }
        val sessionId = ++syncSessionId
        _uiState.update {
            it.copy(batchSyncState = BatchSyncState.Syncing(completed = 0, total = urls.size))
        }
        return sessionId to urls
    }

    fun onBatchSyncProgress(sessionId: Int, completed: Int, total: Int) {
        if (sessionId != syncSessionId) return
        _uiState.update {
            it.copy(batchSyncState = BatchSyncState.Syncing(completed = completed, total = total))
        }
    }

    fun onBatchSyncFinished(sessionId: Int, qrSrcsJson: String, failedCount: Int) {
        if (sessionId != syncSessionId) return
        val qrSrcs = parseJsonStringArray(qrSrcsJson)
        val payloads = qrSrcs.mapNotNull { decodeExportQrPayload(it) }
        val decodeFailed = (qrSrcs.size - payloads.size).coerceAtLeast(0)
        val totalFailed = failedCount + decodeFailed
        if (payloads.isEmpty()) {
            _uiState.update {
                it.copy(batchSyncState = BatchSyncState.Done(added = 0, skipped = 0, failed = totalFailed))
            }
            showBanner(
                if (totalFailed > 0) "同步失败（$totalFailed 项未能读取）" else "未发现可导入的饼干",
                isError = totalFailed > 0
            )
            return
        }
        viewModelScope.launch {
            val summary = settingsRepository.upsertImportedCookies(
                cookies = payloads.map { it.rawJson }
            )
            _uiState.update {
                it.copy(
                    batchSyncState = BatchSyncState.Done(
                        added = summary.addedCount,
                        skipped = summary.skippedCount,
                        failed = totalFailed
                    )
                )
            }
            val parts = buildList {
                if (summary.addedCount > 0) add("新增 ${summary.addedCount} 块")
                if (summary.skippedCount > 0) add("跳过重复 ${summary.skippedCount} 块")
                if (totalFailed > 0) add("失败 $totalFailed 块")
            }
            val msg = if (parts.isEmpty()) "饼干已是最新" else "同步完成：${parts.joinToString("，")}"
            showBanner(msg, isError = summary.addedCount == 0 && totalFailed > 0)
        }
    }

    fun showBanner(message: String, isError: Boolean = false) {
        val id = ++bannerNonce
        _uiState.update { it.copy(banner = UserSystemBanner(id = id, message = message, isError = isError)) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun encodeStringsToJson(items: List<String>): String = buildString {
        append('[')
        items.forEachIndexed { index, s ->
            if (index > 0) append(',')
            append(escapeJsString(s))
        }
        append(']')
    }

    private fun parseJsonStringArray(raw: String): List<String> {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("[")) return emptyList()
        val reader = JsonReader.of(Buffer().writeUtf8(trimmed))
        val out = mutableListOf<String>()
        return try {
            reader.beginArray()
            while (reader.hasNext()) {
                when (reader.peek()) {
                    JsonReader.Token.STRING -> out.add(reader.nextString())
                    else -> reader.skipValue()
                }
            }
            reader.endArray()
            out
        } catch (_: Exception) {
            emptyList()
        } finally {
            reader.close()
        }
    }
}
