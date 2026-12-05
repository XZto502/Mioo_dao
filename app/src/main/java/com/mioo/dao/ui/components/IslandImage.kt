package com.mioo.dao.ui.components

/**
 * X岛接口只返回图片文件名。地址固定拼到 image.nmb.best。
 */
object IslandImage {
    const val HOST = "https://image.nmb.best"

    /** 原图。已经是 http(s) 的岛图会改到固定域名的 /image/。 */
    fun url(filename: String?): String? {
        if (filename.isNullOrBlank()) return null
        if (filename.startsWith("//")) return "https:${filename.trim()}"
        if (filename.startsWith("http://") || filename.startsWith("https://")) return fullSize(filename)
        return "$HOST/image/${filename.trimStart('/')}"
    }

    /** 点击看大图。非岛图原样返回。 */
    fun fullSize(url: String): String {
        val name = filename(url) ?: return url
        return "$HOST/image/$name"
    }

    /**
     * 列表先请求缩略图。失败时调用方再加载 [fullSize]。
     * 非岛图原样返回。
     */
    fun listUrl(url: String): String {
        val name = filename(url) ?: return url
        return "$HOST/thumb/$name"
    }

    internal data class ListImageSources(
        val primary: String,
        val fallback: String?,
        val prefetch: String?,
    )

    /**
     * X岛的 GIF 缩略图本身像素较少。只在实际展示时加载清晰版，
     * 原图失败仍能看缩略图；不提前下载动图原图。
     */
    internal fun listSources(url: String): ListImageSources {
        islandGifName(url)?.let { name ->
            return ListImageSources(
                primary = "$HOST/image/$name",
                fallback = "$HOST/thumb/$name",
                prefetch = null,
            )
        }
        val thumb = listUrl(url)
        val full = fullSize(url)
        return ListImageSources(primary = thumb, fallback = full.takeIf { it != thumb }, prefetch = thumb)
    }

    private fun islandGifName(url: String): String? {
        if (!url.substringBefore('?').substringBefore('#').endsWith(".gif", ignoreCase = true)) return null
        // Match the actual CDN authority, not a similar hostname or a URL in the query.
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return null
        if (!uri.host.equals("image.nmb.best", ignoreCase = true) || uri.userInfo != null || uri.port != -1) return null
        if (uri.scheme != null && !uri.scheme.equals("http", true) && !uri.scheme.equals("https", true)) return null
        val path = uri.rawPath ?: return null
        if (!path.startsWith("/image/") && !path.startsWith("/thumb/")) return null
        return filename(path)
    }

    private fun filename(url: String): String? {
        val marker = when {
            "/image/" in url -> "/image/"
            "/thumb/" in url -> "/thumb/"
            else -> return null
        }
        val name = url.substringAfter(marker).substringBefore('?').substringBefore('#')
        // 岛图带日期子目录（如 2022-06-28/62ba647ab18dc.jpg），名字里允许 '/'；
        // 只拒绝会导致转换丢路径或越界的形态。
        if (name.isBlank() || name.startsWith('/') || ' ' in name || ".." in name) return null
        return name
    }
}
