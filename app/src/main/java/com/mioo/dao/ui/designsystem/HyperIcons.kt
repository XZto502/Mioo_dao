package com.mioo.dao.ui.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal fun regularHexagonVertices(
    cx: Float,
    cy: Float,
    radius: Float
): List<Pair<Float, Float>> = List(6) { index ->
    val angleRad = index * (PI / 3.0)
    val x = cx + (radius * cos(angleRad)).toFloat()
    val y = cy + (radius * sin(angleRad)).toFloat()
    x to y
}

/**
 * Bespoke HyperOS 4.0 / Miuix vector icon library featuring organic squircle
 * geometry, warm rounded stroke caps/joins, and 2.5D layered two-tone depth so
 * Miuix mode carries a distinct visual identity from Material 3.
 *
 * All icons are lazily initialized on first UI read to keep JVM unit tests fast.
 */
object HyperIcons {

    private val Ink = SolidColor(Color.Black)

    private inline fun hyperIcon(
        name: String,
        build: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(build).build()

    private fun ImageVector.Builder.strokePath(
        width: Float = 1.9f,
        alpha: Float = 1f,
        block: PathBuilder.() -> Unit
    ) {
        path(
            fill = null,
            stroke = Ink,
            strokeAlpha = alpha,
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }

    private fun ImageVector.Builder.fillPath(
        alpha: Float = 1f,
        fillType: PathFillType = PathFillType.NonZero,
        block: PathBuilder.() -> Unit
    ) {
        path(
            fill = Ink,
            fillAlpha = alpha,
            pathFillType = fillType,
            pathBuilder = block
        )
    }

    private fun PathBuilder.roundedRect(l: Float, t: Float, r: Float, b: Float, rad: Float) {
        val k = rad.coerceAtMost(minOf(r - l, b - t) / 2f)
        moveTo(l + k, t)
        lineTo(r - k, t)
        quadTo(r, t, r, t + k)
        lineTo(r, b - k)
        quadTo(r, b, r - k, b)
        lineTo(l + k, b)
        quadTo(l, b, l, b - k)
        lineTo(l, t + k)
        quadTo(l, t, l + k, t)
        close()
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx + r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx - r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx + r, cy)
        close()
    }

    private fun PathBuilder.roundedRegularHexagon(
        cx: Float,
        cy: Float,
        radius: Float,
        cornerInset: Float
    ) {
        if (radius <= 0f) return
        val vertices = regularHexagonVertices(cx, cy, radius)
        val inset = cornerInset.coerceIn(0f, radius * 0.5f)
        for (i in vertices.indices) {
            val (vx, vy) = vertices[i]
            val (prevX, prevY) = vertices[(i + vertices.size - 1) % vertices.size]
            val (nextX, nextY) = vertices[(i + 1) % vertices.size]

            val dxIn = prevX - vx
            val dyIn = prevY - vy
            val lenIn = hypot(dxIn, dyIn)

            val dxOut = nextX - vx
            val dyOut = nextY - vy
            val lenOut = hypot(dxOut, dyOut)

            if (lenIn <= 0f || lenOut <= 0f) return

            val cornerStartX = vx + dxIn * (inset / lenIn)
            val cornerStartY = vy + dyIn * (inset / lenIn)
            val nextStartX = vx + dxOut * (inset / lenOut)
            val nextStartY = vy + dyOut * (inset / lenOut)

            if (i == 0) {
                moveTo(cornerStartX, cornerStartY)
            } else {
                lineTo(cornerStartX, cornerStartY)
            }
            quadTo(vx, vy, nextStartX, nextStartY)
        }
        close()
    }

    // -------------------------------------------------------------------------
    // Bottom Navigation Bar — Dual-State (2.5D Layered Active + Organic Outline)
    // -------------------------------------------------------------------------

    /** 板块 (Active): HyperOS 4-squircle discovery grid with luminous 2.5D top-right orb. */
    val ForumActive: ImageVector by lazy {
        hyperIcon("HyperForumActive") {
            // 2.5D translucent top-right orbital tile
            fillPath(alpha = 0.36f) { circle(17.1f, 6.9f, 3.85f) }
            fillPath(alpha = 1f) {
                roundedRect(3.2f, 3.2f, 10.6f, 10.6f, 2.8f)
                roundedRect(3.2f, 13.4f, 10.6f, 20.8f, 2.8f)
                roundedRect(13.4f, 13.4f, 20.8f, 20.8f, 2.8f)
                circle(17.1f, 6.9f, 2.0f)
            }
        }
    }

    /** 板块 (Inactive): Organic rounded squircle grid with circular discovery orb. */
    val ForumOutline: ImageVector by lazy {
        hyperIcon("HyperForumOutline") {
            strokePath(width = 1.85f) {
                roundedRect(3.5f, 3.5f, 10.4f, 10.4f, 2.5f)
                roundedRect(3.5f, 13.6f, 10.4f, 20.5f, 2.5f)
                roundedRect(13.6f, 13.6f, 20.5f, 20.5f, 2.5f)
                circle(17.05f, 6.95f, 3.45f)
            }
        }
    }

    /** 收藏 (Active): Plump HyperOS ribbon bookmark with 2.5D back layer + inner bar. */
    val BookmarkActive: ImageVector by lazy {
        hyperIcon("HyperBookmarkActive") {
            // Subtle 2.5D offset shadow ribbon
            fillPath(alpha = 0.28f) {
                moveTo(7.5f, 2.6f)
                lineTo(17.5f, 2.6f)
                quadTo(20.2f, 2.6f, 20.2f, 5.3f)
                lineTo(20.2f, 19.2f)
                quadTo(20.2f, 20.3f, 19.2f, 19.7f)
                lineTo(13.2f, 16.4f)
                quadTo(12.5f, 16.0f, 11.8f, 16.4f)
                lineTo(7.5f, 18.8f)
                close()
            }
            // Main plump ribbon with smooth negative-space highlight pill
            fillPath(alpha = 1f, fillType = PathFillType.EvenOdd) {
                moveTo(8.2f, 3.6f)
                lineTo(15.8f, 3.6f)
                quadTo(18.6f, 3.6f, 18.6f, 6.4f)
                lineTo(18.6f, 19.9f)
                quadTo(18.6f, 21.1f, 17.5f, 20.4f)
                lineTo(12.7f, 17.4f)
                quadTo(12.0f, 16.95f, 11.3f, 17.4f)
                lineTo(6.5f, 20.4f)
                quadTo(5.4f, 21.1f, 5.4f, 19.9f)
                lineTo(5.4f, 6.4f)
                quadTo(5.4f, 3.6f, 8.2f, 3.6f)
                close()
                // Crisp horizontal capsule cutout
                roundedRect(9.2f, 8.3f, 14.8f, 9.9f, 0.8f)
            }
        }
    }

    /** 收藏 (Inactive): Smooth HyperOS curved ribbon bookmark outline. */
    val BookmarkOutline: ImageVector by lazy {
        hyperIcon("HyperBookmarkOutline") {
            strokePath(width = 1.85f) {
                moveTo(8.2f, 3.6f)
                lineTo(15.8f, 3.6f)
                quadTo(18.5f, 3.6f, 18.5f, 6.3f)
                lineTo(18.5f, 19.7f)
                quadTo(18.5f, 20.8f, 17.5f, 20.2f)
                lineTo(12.6f, 17.2f)
                quadTo(12.0f, 16.85f, 11.4f, 17.2f)
                lineTo(6.5f, 20.2f)
                quadTo(5.5f, 20.8f, 5.5f, 19.7f)
                lineTo(5.5f, 6.3f)
                quadTo(5.5f, 3.6f, 8.2f, 3.6f)
                close()
            }
        }
    }

    /** 历史 (Active): 2.5D translucent dial orb with crisp rounded sweep hands. */
    val HistoryActive: ImageVector by lazy {
        hyperIcon("HyperHistoryActive") {
            fillPath(alpha = 0.25f) { circle(12f, 12f, 8.7f) }
            strokePath(width = 2.0f) {
                circle(12f, 12f, 8.5f)
                moveTo(12f, 7.6f)
                lineTo(12f, 12.1f)
                lineTo(15.4f, 14.0f)
            }
            fillPath(alpha = 1f) { circle(12f, 12.1f, 1.35f) }
        }
    }

    /** 历史 (Inactive): Continuous rounded rewind-clock ring with smooth hands. */
    val HistoryOutline: ImageVector by lazy {
        hyperIcon("HyperHistoryOutline") {
            strokePath(width = 1.85f) {
                moveTo(4.0f, 9.6f)
                arcTo(8.4f, 8.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 4.7f, 16.1f)
                moveTo(3.7f, 6.1f)
                lineTo(3.9f, 9.9f)
                lineTo(7.6f, 9.5f)
                moveTo(12f, 7.7f)
                lineTo(12f, 12.1f)
                lineTo(15.3f, 13.9f)
            }
        }
    }

    /** 更多 (Active): HyperOS 4.0 2.5D squircle hub with crisp 4-orb constellation. */
    val MoreActive: ImageVector by lazy {
        hyperIcon("HyperMoreActive") {
            fillPath(alpha = 0.26f) { roundedRect(3.2f, 3.2f, 20.8f, 20.8f, 6.0f) }
            strokePath(width = 1.95f) { roundedRect(3.4f, 3.4f, 20.6f, 20.6f, 5.8f) }
            fillPath(alpha = 1f) {
                circle(9.0f, 9.0f, 1.75f)
                circle(15.0f, 9.0f, 1.75f)
                circle(9.0f, 15.0f, 1.75f)
                circle(15.0f, 15.0f, 1.75f)
            }
        }
    }

    /** 更多 (Inactive): Organic HyperOS squircle hub outline with 4 rounded dots. */
    val MoreOutline: ImageVector by lazy {
        hyperIcon("HyperMoreOutline") {
            strokePath(width = 1.85f) { roundedRect(3.5f, 3.5f, 20.5f, 20.5f, 5.6f) }
            fillPath(alpha = 1f) {
                circle(9.1f, 9.1f, 1.45f)
                circle(14.9f, 9.1f, 1.45f)
                circle(9.1f, 14.9f, 1.45f)
                circle(14.9f, 14.9f, 1.45f)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Top Bar, Cards, Composer & Action Icons (Full-Opacity HyperOS Geometry)
    // -------------------------------------------------------------------------

    val Refresh: ImageVector by lazy {
        hyperIcon("HyperRefresh") {
            strokePath(width = 1.95f) {
                moveTo(19.6f, 12.2f)
                arcTo(7.6f, 7.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 17.6f, 6.9f)
                moveTo(18.6f, 3.6f)
                lineTo(18.5f, 7.6f)
                lineTo(14.5f, 7.5f)
            }
        }
    }

    val Search: ImageVector by lazy {
        hyperIcon("HyperSearch") {
            strokePath(width = 1.95f) {
                circle(10.6f, 10.6f, 6.7f)
                moveTo(15.8f, 15.8f)
                lineTo(20.1f, 20.1f)
            }
        }
    }

    /** HyperOS horizontal dual-slider filter (replaces rigid M3 funnel). */
    val Filter: ImageVector by lazy {
        hyperIcon("HyperFilter") {
            strokePath(width = 1.9f) {
                moveTo(4.0f, 7.8f)
                lineTo(12.2f, 7.8f)
                moveTo(17.8f, 7.8f)
                lineTo(20.0f, 7.8f)
                circle(15.0f, 7.8f, 2.5f)
                moveTo(4.0f, 16.2f)
                lineTo(6.5f, 16.2f)
                moveTo(12.1f, 16.2f)
                lineTo(20.0f, 16.2f)
                circle(9.3f, 16.2f, 2.5f)
            }
        }
    }

    val Add: ImageVector by lazy {
        hyperIcon("HyperAdd") {
            strokePath(width = 2.3f) {
                moveTo(12f, 5.2f)
                lineTo(12f, 18.8f)
                moveTo(5.2f, 12f)
                lineTo(18.8f, 12f)
            }
        }
    }

    /** HyperOS rounded compose pad with curved stylus. */
    val ComposePen: ImageVector by lazy {
        hyperIcon("HyperComposePen") {
            strokePath(width = 1.9f) {
                moveTo(11.6f, 4.4f)
                lineTo(7.4f, 4.4f)
                quadTo(4.4f, 4.4f, 4.4f, 7.4f)
                lineTo(4.4f, 16.6f)
                quadTo(4.4f, 19.6f, 7.4f, 19.6f)
                lineTo(16.6f, 19.6f)
                quadTo(19.6f, 19.6f, 19.6f, 16.6f)
                lineTo(19.6f, 12.4f)
                moveTo(17.9f, 4.3f)
                lineTo(19.7f, 6.1f)
                quadTo(20.4f, 6.8f, 19.7f, 7.5f)
                lineTo(12.5f, 14.7f)
                lineTo(9.3f, 15.4f)
                lineTo(10.0f, 12.2f)
                lineTo(16.5f, 4.3f)
                quadTo(17.2f, 3.6f, 17.9f, 4.3f)
                close()
            }
        }
    }

    /** Plump organic speech bubble for reply counts. */
    val CommentBubble: ImageVector by lazy {
        hyperIcon("HyperCommentBubble") {
            fillPath(alpha = 0.22f) {
                moveTo(12f, 3.8f)
                quadTo(20.2f, 3.8f, 20.2f, 11.4f)
                quadTo(20.2f, 18.8f, 12f, 18.8f)
                quadTo(9.7f, 18.8f, 7.9f, 18.2f)
                lineTo(4.5f, 19.8f)
                lineTo(5.6f, 16.5f)
                quadTo(3.8f, 14.4f, 3.8f, 11.4f)
                quadTo(3.8f, 3.8f, 12f, 3.8f)
                close()
            }
            strokePath(width = 1.9f) {
                moveTo(12f, 4.0f)
                quadTo(20.0f, 4.0f, 20.0f, 11.4f)
                quadTo(20.0f, 18.6f, 12f, 18.6f)
                quadTo(9.7f, 18.6f, 8.0f, 18.0f)
                lineTo(4.6f, 19.6f)
                lineTo(5.7f, 16.3f)
                quadTo(4.0f, 14.3f, 4.0f, 11.4f)
                quadTo(4.0f, 4.0f, 12f, 4.0f)
                close()
                moveTo(8.8f, 10.4f)
                lineTo(15.2f, 10.4f)
                moveTo(8.8f, 13.6f)
                lineTo(13.0f, 13.6f)
            }
        }
    }

    val Share: ImageVector by lazy {
        hyperIcon("HyperShare") {
            strokePath(width = 1.9f) {
                moveTo(12f, 14.5f)
                lineTo(12f, 4.2f)
                moveTo(8.5f, 7.6f)
                lineTo(12f, 4.0f)
                lineTo(15.5f, 7.6f)
                moveTo(5.2f, 12.2f)
                lineTo(5.2f, 16.6f)
                quadTo(5.2f, 19.6f, 8.2f, 19.6f)
                lineTo(15.8f, 19.6f)
                quadTo(18.8f, 19.6f, 18.8f, 16.6f)
                lineTo(18.8f, 12.2f)
            }
        }
    }

    val Photo: ImageVector by lazy {
        hyperIcon("HyperPhoto") {
            strokePath(width = 1.85f) {
                roundedRect(3.6f, 4.4f, 20.4f, 19.6f, 3.6f)
                moveTo(4.4f, 16.4f)
                lineTo(8.8f, 12.2f)
                quadTo(10.0f, 11.1f, 11.2f, 12.2f)
                lineTo(14.5f, 15.3f)
                moveTo(13.2f, 14.0f)
                lineTo(15.2f, 12.2f)
                quadTo(16.2f, 11.3f, 17.2f, 12.2f)
                lineTo(19.8f, 14.8f)
            }
            fillPath(alpha = 1f) { circle(15.6f, 8.6f, 1.35f) }
        }
    }

    val Download: ImageVector by lazy {
        hyperIcon("HyperDownload") {
            strokePath(width = 1.9f) {
                moveTo(12f, 4.2f)
                lineTo(12f, 14.6f)
                moveTo(8.4f, 11.2f)
                lineTo(12f, 14.8f)
                lineTo(15.6f, 11.2f)
                moveTo(5.0f, 15.5f)
                lineTo(5.0f, 17.0f)
                quadTo(5.0f, 19.6f, 7.6f, 19.6f)
                lineTo(16.4f, 19.6f)
                quadTo(19.0f, 19.6f, 19.0f, 17.0f)
                lineTo(19.0f, 15.5f)
            }
        }
    }

    val DownloadDone: ImageVector by lazy {
        hyperIcon("HyperDownloadDone") {
            fillPath(alpha = 0.22f) { roundedRect(3.6f, 3.6f, 20.4f, 20.4f, 5.6f) }
            strokePath(width = 1.95f) {
                roundedRect(3.8f, 3.8f, 20.2f, 20.2f, 5.4f)
                moveTo(8.4f, 12.2f)
                lineTo(10.9f, 14.7f)
                lineTo(15.9f, 9.6f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        hyperIcon("HyperTrash") {
            strokePath(width = 1.85f) {
                moveTo(4.6f, 7.0f)
                lineTo(19.4f, 7.0f)
                moveTo(9.2f, 4.2f)
                lineTo(14.8f, 4.2f)
                moveTo(6.4f, 7.0f)
                lineTo(7.3f, 17.6f)
                quadTo(7.5f, 19.8f, 9.7f, 19.8f)
                lineTo(14.3f, 19.8f)
                quadTo(16.5f, 19.8f, 16.7f, 17.6f)
                lineTo(17.6f, 7.0f)
                moveTo(10.2f, 10.6f)
                lineTo(10.5f, 16.2f)
                moveTo(13.8f, 10.6f)
                lineTo(13.5f, 16.2f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        hyperIcon("HyperCopy") {
            fillPath(alpha = 0.22f) { roundedRect(8.4f, 8.2f, 19.6f, 20.2f, 3.2f) }
            strokePath(width = 1.85f) {
                roundedRect(8.4f, 8.2f, 19.6f, 20.2f, 3.2f)
                moveTo(6.2f, 15.8f)
                lineTo(5.8f, 15.8f)
                quadTo(4.4f, 15.8f, 4.4f, 14.4f)
                lineTo(4.4f, 6.2f)
                quadTo(4.4f, 3.8f, 6.8f, 3.8f)
                lineTo(13.6f, 3.8f)
                quadTo(15.6f, 3.8f, 15.6f, 5.8f)
            }
        }
    }

    val Quote: ImageVector by lazy {
        hyperIcon("HyperQuote") {
            strokePath(width = 1.95f) {
                moveTo(9.2f, 6.5f)
                lineTo(4.4f, 11.2f)
                lineTo(9.2f, 15.9f)
                moveTo(4.8f, 11.2f)
                lineTo(14.2f, 11.2f)
                quadTo(19.4f, 11.2f, 19.4f, 16.4f)
                lineTo(19.4f, 18.2f)
            }
        }
    }

    val Block: ImageVector by lazy {
        hyperIcon("HyperBlock") {
            strokePath(width = 1.9f) {
                circle(12f, 12f, 8.2f)
                moveTo(6.5f, 6.5f)
                lineTo(17.5f, 17.5f)
            }
        }
    }

    val BlockUser: ImageVector by lazy {
        hyperIcon("HyperBlockUser") {
            strokePath(width = 1.85f) {
                circle(10.0f, 8.0f, 3.4f)
                moveTo(4.2f, 19.2f)
                quadTo(4.6f, 14.4f, 10.0f, 14.4f)
                quadTo(12.2f, 14.4f, 13.7f, 15.2f)
                moveTo(15.4f, 14.4f)
                lineTo(20.0f, 19.0f)
                moveTo(20.0f, 14.4f)
                lineTo(15.4f, 19.0f)
            }
        }
    }

    val HideBoard: ImageVector by lazy {
        hyperIcon("HyperHideBoard") {
            strokePath(width = 1.85f) {
                moveTo(3.8f, 12f)
                quadTo(7.4f, 6.4f, 12f, 6.4f)
                quadTo(16.6f, 6.4f, 20.2f, 12f)
                quadTo(16.6f, 17.6f, 12f, 17.6f)
                quadTo(7.4f, 17.6f, 3.8f, 12f)
                close()
                moveTo(5.0f, 5.0f)
                lineTo(19.0f, 19.0f)
            }
        }
    }

    val FlagReport: ImageVector by lazy {
        hyperIcon("HyperFlagReport") {
            strokePath(width = 1.9f) {
                moveTo(6.2f, 20.0f)
                lineTo(6.2f, 4.6f)
                quadTo(9.8f, 3.6f, 12.4f, 5.2f)
                quadTo(15.2f, 6.8f, 18.4f, 5.4f)
                lineTo(18.4f, 13.4f)
                quadTo(15.2f, 14.8f, 12.4f, 13.2f)
                quadTo(9.8f, 11.6f, 6.2f, 12.8f)
            }
        }
    }

    val StarFilled: ImageVector by lazy {
        hyperIcon("HyperStarFilled") {
            fillPath(alpha = 1f) {
                moveTo(12.0f, 3.4f)
                quadTo(12.7f, 3.4f, 13.1f, 4.2f)
                lineTo(14.9f, 8.0f)
                lineTo(19.1f, 8.6f)
                quadTo(20.1f, 8.7f, 19.4f, 9.6f)
                lineTo(16.3f, 12.6f)
                lineTo(17.1f, 16.8f)
                quadTo(17.3f, 17.8f, 16.3f, 17.3f)
                lineTo(12.0f, 15.1f)
                lineTo(7.7f, 17.3f)
                quadTo(6.7f, 17.8f, 6.9f, 16.8f)
                lineTo(7.7f, 12.6f)
                lineTo(4.6f, 9.6f)
                quadTo(3.9f, 8.7f, 4.9f, 8.6f)
                lineTo(9.1f, 8.0f)
                lineTo(10.9f, 4.2f)
                quadTo(11.3f, 3.4f, 12.0f, 3.4f)
                close()
            }
        }
    }

    val BellOn: ImageVector by lazy {
        hyperIcon("HyperBellOn") {
            fillPath(alpha = 0.24f) {
                moveTo(12f, 4.2f)
                quadTo(17.4f, 4.2f, 17.4f, 10.4f)
                lineTo(17.4f, 14.6f)
                lineTo(19.2f, 16.6f)
                lineTo(4.8f, 16.6f)
                lineTo(6.6f, 14.6f)
                lineTo(6.6f, 10.4f)
                quadTo(6.6f, 4.2f, 12f, 4.2f)
                close()
            }
            strokePath(width = 1.85f) {
                moveTo(12f, 4.2f)
                quadTo(17.4f, 4.2f, 17.4f, 10.4f)
                lineTo(17.4f, 14.4f)
                lineTo(19.1f, 16.5f)
                lineTo(4.9f, 16.5f)
                lineTo(6.6f, 14.4f)
                lineTo(6.6f, 10.4f)
                quadTo(6.6f, 4.2f, 12f, 4.2f)
                close()
                moveTo(9.8f, 19.2f)
                quadTo(12f, 20.8f, 14.2f, 19.2f)
            }
        }
    }

    val BellOff: ImageVector by lazy {
        hyperIcon("HyperBellOff") {
            strokePath(width = 1.85f) {
                moveTo(12f, 4.2f)
                quadTo(17.4f, 4.2f, 17.4f, 10.4f)
                lineTo(17.4f, 13.8f)
                moveTo(6.6f, 10.4f)
                lineTo(6.6f, 14.4f)
                lineTo(4.9f, 16.5f)
                lineTo(16.0f, 16.5f)
                moveTo(9.8f, 19.2f)
                quadTo(12f, 20.8f, 14.2f, 19.2f)
                moveTo(4.6f, 4.6f)
                lineTo(19.4f, 19.4f)
            }
        }
    }

    val SendPlane: ImageVector by lazy {
        hyperIcon("HyperSendPlane") {
            fillPath(alpha = 1f) {
                moveTo(4.2f, 5.4f)
                quadTo(3.7f, 4.3f, 4.9f, 4.8f)
                lineTo(20.1f, 11.2f)
                quadTo(21.1f, 11.6f, 21.1f, 12.0f)
                quadTo(21.1f, 12.4f, 20.1f, 12.8f)
                lineTo(4.9f, 19.2f)
                quadTo(3.7f, 19.7f, 4.2f, 18.6f)
                lineTo(6.6f, 13.1f)
                lineTo(13.6f, 12.0f)
                lineTo(6.6f, 10.9f)
                close()
            }
        }
    }

    val ExpandFull: ImageVector by lazy {
        hyperIcon("HyperExpandFull") {
            strokePath(width = 1.9f) {
                moveTo(14.5f, 4.8f)
                lineTo(19.2f, 4.8f)
                lineTo(19.2f, 9.5f)
                moveTo(19.0f, 5.0f)
                lineTo(13.8f, 10.2f)
                moveTo(9.5f, 19.2f)
                lineTo(4.8f, 19.2f)
                lineTo(4.8f, 14.5f)
                moveTo(5.0f, 19.0f)
                lineTo(10.2f, 13.8f)
            }
        }
    }

    // -------------------------------------------------------------------------
    // More & Settings Hub 2.5D Layered Icons
    // -------------------------------------------------------------------------

    val SettingsGear: ImageVector by lazy {
        hyperIcon("HyperSettingsGear") {
            fillPath(alpha = 0.24f) {
                roundedRegularHexagon(cx = 12f, cy = 12f, radius = 8.4f, cornerInset = 1.65f)
            }
            strokePath(width = 1.9f) {
                roundedRegularHexagon(cx = 12f, cy = 12f, radius = 8.4f, cornerInset = 1.65f)
                circle(12f, 12f, 3.1f)
            }
        }
    }

    val DraftDoc: ImageVector by lazy {
        hyperIcon("HyperDraftDoc") {
            fillPath(alpha = 0.24f) { roundedRect(4.8f, 3.6f, 19.2f, 20.4f, 3.6f) }
            strokePath(width = 1.85f) {
                roundedRect(4.8f, 3.6f, 19.2f, 20.4f, 3.6f)
                moveTo(8.4f, 9.0f)
                lineTo(15.6f, 9.0f)
                moveTo(8.4f, 12.8f)
                lineTo(15.6f, 12.8f)
                moveTo(8.4f, 16.4f)
                lineTo(12.6f, 16.4f)
            }
        }
    }

    val GuideSpark: ImageVector by lazy {
        hyperIcon("HyperGuideSpark") {
            fillPath(alpha = 0.26f) {
                moveTo(11.4f, 3.4f)
                quadTo(12.2f, 10.4f, 19.2f, 11.2f)
                quadTo(12.2f, 12.0f, 11.4f, 19.0f)
                quadTo(10.6f, 12.0f, 3.6f, 11.2f)
                quadTo(10.6f, 10.4f, 11.4f, 3.4f)
                close()
            }
            strokePath(width = 1.85f) {
                moveTo(11.4f, 3.8f)
                quadTo(12.2f, 10.4f, 18.8f, 11.2f)
                quadTo(12.2f, 12.0f, 11.4f, 18.6f)
                quadTo(10.6f, 12.0f, 4.0f, 11.2f)
                quadTo(10.6f, 10.4f, 11.4f, 3.8f)
                close()
            }
            fillPath(alpha = 1f) { circle(18.2f, 18.0f, 1.45f) }
        }
    }

    val InfoCircle: ImageVector by lazy {
        hyperIcon("HyperInfoCircle") {
            fillPath(alpha = 0.22f) { circle(12f, 12f, 8.6f) }
            strokePath(width = 1.9f) {
                circle(12f, 12f, 8.5f)
                moveTo(12f, 11.2f)
                lineTo(12f, 16.2f)
            }
            fillPath(alpha = 1f) { circle(12f, 8.1f, 1.15f) }
        }
    }

    val Cookie: ImageVector by lazy {
        hyperIcon("HyperCookie") {
            fillPath(alpha = 0.24f) { circle(12f, 12f, 8.4f) }
            strokePath(width = 1.9f) {
                moveTo(20.2f, 12.2f)
                arcTo(8.2f, 8.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 12.8f, 3.8f)
                quadTo(13.6f, 6.8f, 16.4f, 7.6f)
                quadTo(17.2f, 10.4f, 20.2f, 12.2f)
                close()
            }
            fillPath(alpha = 1f) {
                circle(9.2f, 9.6f, 1.2f)
                circle(14.0f, 14.4f, 1.25f)
                circle(9.4f, 15.0f, 1.05f)
            }
        }
    }

    val Palette: ImageVector by lazy {
        hyperIcon("HyperPalette") {
            fillPath(alpha = 0.24f) { circle(12f, 12f, 8.4f) }
            strokePath(width = 1.9f) {
                moveTo(12f, 3.6f)
                arcTo(8.4f, 8.4f, 0f, isMoreThanHalf = true, isPositiveArc = false, 20.4f, 12f)
                quadTo(20.4f, 14.6f, 17.8f, 14.6f)
                lineTo(15.8f, 14.6f)
                quadTo(14.0f, 14.6f, 14.0f, 16.4f)
                quadTo(14.0f, 17.4f, 14.8f, 18.2f)
                quadTo(15.4f, 19.8f, 13.0f, 20.3f)
            }
            fillPath(alpha = 1f) {
                circle(8.4f, 10.2f, 1.2f)
                circle(11.6f, 7.6f, 1.2f)
                circle(15.4f, 9.4f, 1.2f)
                circle(8.8f, 14.6f, 1.2f)
            }
        }
    }

    val ReadingBook: ImageVector by lazy {
        hyperIcon("HyperReadingBook") {
            fillPath(alpha = 0.24f) {
                moveTo(3.8f, 6.2f)
                quadTo(8.0f, 4.6f, 12.0f, 6.6f)
                quadTo(16.0f, 4.6f, 20.2f, 6.2f)
                lineTo(20.2f, 18.2f)
                quadTo(16.0f, 16.8f, 12.0f, 18.8f)
                quadTo(8.0f, 16.8f, 3.8f, 18.2f)
                close()
            }
            strokePath(width = 1.85f) {
                moveTo(3.8f, 6.4f)
                quadTo(8.0f, 4.8f, 12.0f, 6.8f)
                quadTo(16.0f, 4.8f, 20.2f, 6.4f)
                lineTo(20.2f, 18.0f)
                quadTo(16.0f, 16.6f, 12.0f, 18.6f)
                quadTo(8.0f, 16.6f, 3.8f, 18.0f)
                close()
                moveTo(12.0f, 6.8f)
                lineTo(12.0f, 18.6f)
            }
        }
    }

    val ShieldBlock: ImageVector by lazy {
        hyperIcon("HyperShieldBlock") {
            fillPath(alpha = 0.24f) {
                moveTo(12f, 3.6f)
                lineTo(18.8f, 6.4f)
                quadTo(19.6f, 6.7f, 19.6f, 7.6f)
                lineTo(19.6f, 12.2f)
                quadTo(19.6f, 17.6f, 12f, 20.6f)
                quadTo(4.4f, 17.6f, 4.4f, 12.2f)
                lineTo(4.4f, 7.6f)
                quadTo(4.4f, 6.7f, 5.2f, 6.4f)
                close()
            }
            strokePath(width = 1.85f) {
                moveTo(12f, 3.8f)
                lineTo(18.6f, 6.4f)
                quadTo(19.4f, 6.7f, 19.4f, 7.6f)
                lineTo(19.4f, 12.1f)
                quadTo(19.4f, 17.4f, 12f, 20.4f)
                quadTo(4.6f, 17.4f, 4.6f, 12.1f)
                lineTo(4.6f, 7.6f)
                quadTo(4.6f, 6.7f, 5.4f, 6.4f)
                close()
                moveTo(9.2f, 12f)
                lineTo(14.8f, 12f)
            }
        }
    }

    val WifiSignal: ImageVector by lazy {
        hyperIcon("HyperWifiSignal") {
            strokePath(width = 1.95f) {
                moveTo(3.8f, 9.6f)
                quadTo(12f, 2.8f, 20.2f, 9.6f)
                moveTo(6.8f, 13.0f)
                quadTo(12f, 8.6f, 17.2f, 13.0f)
                moveTo(9.8f, 16.2f)
                quadTo(12f, 14.3f, 14.2f, 16.2f)
            }
            fillPath(alpha = 1f) { circle(12f, 19.0f, 1.45f) }
        }
    }

    val StorageBox: ImageVector by lazy {
        hyperIcon("HyperStorageBox") {
            fillPath(alpha = 0.24f) { roundedRect(4.0f, 12.6f, 20.0f, 19.6f, 3.0f) }
            strokePath(width = 1.85f) {
                roundedRect(4.2f, 4.4f, 19.8f, 11.2f, 3.0f)
                roundedRect(4.2f, 12.8f, 19.8f, 19.6f, 3.0f)
            }
            fillPath(alpha = 1f) {
                circle(8.0f, 7.8f, 1.15f)
                circle(8.0f, 16.2f, 1.15f)
            }
        }
    }

    val SystemTune: ImageVector by lazy {
        hyperIcon("HyperSystemTune") {
            fillPath(alpha = 0.24f) { roundedRect(3.6f, 4.4f, 20.4f, 11.0f, 3.3f) }
            strokePath(width = 1.85f) {
                roundedRect(3.8f, 4.6f, 20.2f, 10.8f, 3.1f)
                roundedRect(3.8f, 13.2f, 20.2f, 19.4f, 3.1f)
            }
            fillPath(alpha = 1f) {
                circle(16.6f, 7.7f, 1.75f)
                circle(7.4f, 16.3f, 1.75f)
            }
        }
    }
}
