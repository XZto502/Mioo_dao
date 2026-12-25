package com.mioo.dao.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mioo.dao.ui.components.FumoHttpCatalog
import com.mioo.dao.ui.theme.readingBackground
import com.mioo.dao.ui.theme.readingCardBorder
import com.mioo.dao.ui.theme.readingCardColor
import com.mioo.dao.ui.theme.readingTextStyle
import com.mioo.dao.ui.theme.readingTopBarColor

enum class OpenSourceCreditCategory(val title: String) {
    EASTER_EGG_AND_ASSETS("彩蛋与创意资源"),
    CORE_LIBRARIES("核心开源库")
}

data class OpenSourceCreditItem(
    val name: String,
    val authorOrRepo: String,
    val license: String,
    val description: String,
    val url: String,
    val category: OpenSourceCreditCategory
)

val OPEN_SOURCE_CREDITS: List<OpenSourceCreditItem> = listOf(
    OpenSourceCreditItem(
        name = "HTTP Fumos",
        authorOrRepo = "smalllqiang/HTTP-Fumos",
        license = "MIT",
        description = "断网与 HTTP 报错彩蛋图片资源（灵感源自 HTTP Cats）",
        url = FumoHttpCatalog.HTTP_FUMOS_REPO_URL,
        category = OpenSourceCreditCategory.EASTER_EGG_AND_ASSETS
    ),
    OpenSourceCreditItem(
        name = "Jetpack Compose & AndroidX",
        authorOrRepo = "Google / AOSP",
        license = "Apache-2.0",
        description = "界面框架、Navigation、Room、DataStore、WorkManager 与 ProfileInstaller",
        url = "https://developer.android.com/jetpack",
        category = OpenSourceCreditCategory.CORE_LIBRARIES
    ),
    OpenSourceCreditItem(
        name = "Kotlin & Coroutines",
        authorOrRepo = "JetBrains",
        license = "Apache-2.0",
        description = "Kotlin 语言与协程异步框架",
        url = "https://github.com/JetBrains/kotlinx.coroutines",
        category = OpenSourceCreditCategory.CORE_LIBRARIES
    ),
    OpenSourceCreditItem(
        name = "Dagger Hilt",
        authorOrRepo = "google/dagger",
        license = "Apache-2.0",
        description = "依赖注入框架",
        url = "https://github.com/google/dagger",
        category = OpenSourceCreditCategory.CORE_LIBRARIES
    ),
    OpenSourceCreditItem(
        name = "OkHttp & DoH",
        authorOrRepo = "square/okhttp",
        license = "Apache-2.0",
        description = "HTTP 网络客户端与加密 DNS 解析",
        url = "https://github.com/square/okhttp",
        category = OpenSourceCreditCategory.CORE_LIBRARIES
    ),
    OpenSourceCreditItem(
        name = "Retrofit",
        authorOrRepo = "square/retrofit",
        license = "Apache-2.0",
        description = "类型安全 HTTP 接口封装",
        url = "https://github.com/square/retrofit",
        category = OpenSourceCreditCategory.CORE_LIBRARIES
    ),
    OpenSourceCreditItem(
        name = "Moshi",
        authorOrRepo = "square/moshi",
        license = "Apache-2.0",
        description = "JSON 解析与代码生成",
        url = "https://github.com/square/moshi",
        category = OpenSourceCreditCategory.CORE_LIBRARIES
    ),
    OpenSourceCreditItem(
        name = "Coil",
        authorOrRepo = "coil-kt/coil",
        license = "Apache-2.0",
        description = "Compose 图片与 GIF 加载缓存框架",
        url = "https://github.com/coil-kt/coil",
        category = OpenSourceCreditCategory.CORE_LIBRARIES
    ),
    OpenSourceCreditItem(
        name = "Glide GIF Decoder",
        authorOrRepo = "bumptech/glide",
        license = "BSD / Apache-2.0",
        description = "GIF 帧合成与上传压缩解码",
        url = "https://github.com/bumptech/glide",
        category = OpenSourceCreditCategory.CORE_LIBRARIES
    ),
    OpenSourceCreditItem(
        name = "ZXing Android Embedded",
        authorOrRepo = "journeyapps/zxing-android-embedded",
        license = "Apache-2.0",
        description = "饼干二维码扫描识别",
        url = "https://github.com/journeyapps/zxing-android-embedded",
        category = OpenSourceCreditCategory.CORE_LIBRARIES
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenSourceCreditsScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cardColor = readingCardColor()
    val cardBorder = readingCardBorder()
    val grouped = OpenSourceCreditCategory.entries.mapNotNull { category ->
        val items = OPEN_SOURCE_CREDITS.filter { it.category == category }
        if (items.isEmpty()) null else category to items
    }

    val isMiuix = com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX
    val miuixScrollBehavior = if (isMiuix) top.yukonga.miuix.kmp.basic.MiuixScrollBehavior() else null
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = readingBackground(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            com.mioo.dao.ui.designsystem.DaoLargeTopBar(
                title = "开源致谢",
                scrollBehavior = miuixScrollBehavior,
                onBackClick = onBackClick,
                materialContainerColor = readingTopBarColor(),
                largeMaterialTitle = true
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .then(
                    if (miuixScrollBehavior != null) Modifier.nestedScroll(miuixScrollBehavior.nestedScrollConnection)
                    else Modifier
                )
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            grouped.forEach { (category, items) ->
                item(key = "header_${category.name}") {
                    Text(
                        text = category.title,
                        style = readingTextStyle(13f, 18f, FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                item(key = "card_${category.name}") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = cardColor,
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        border = cardBorder
                    ) {
                        Column {
                            items.forEachIndexed { index, item ->
                                OpenSourceCreditRow(
                                    item = item,
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(item.url))
                                            )
                                        }
                                    }
                                )
                                if (index < items.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        thickness = 0.5.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item(key = "footer") {
                Text(
                    text = "以上项目均依据各自开源协议使用；后续新增彩蛋、图库或工具依赖也会统一收录在此页面。",
                    style = readingTextStyle(12f, 18f),
                    color = if (isMiuix) top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onSurfaceVariantSummary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun OpenSourceCreditRow(
    item: OpenSourceCreditItem,
    onClick: () -> Unit
) {
    val miuix = if (com.mioo.dao.ui.theme.LocalUiStyle.current == com.mioo.dao.data.model.UiStyle.MIUIX) {
        top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
    } else null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.name,
                    modifier = Modifier.weight(1f, fill = false),
                    style = readingTextStyle(15f, 22f, FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                ) {
                    Text(
                        text = item.license,
                        style = readingTextStyle(11f, 14f, FontWeight.Medium),
                        color = miuix?.onTertiaryContainer ?: MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.authorOrRepo,
                style = readingTextStyle(12f, 16f, FontWeight.Medium),
                color = miuix?.onSurfaceVariantSummary ?: MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = item.description,
                style = readingTextStyle(12.5f, 18f),
                color = miuix?.onSurfaceVariantSummary ?: MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "打开项目主页",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
    }
}
