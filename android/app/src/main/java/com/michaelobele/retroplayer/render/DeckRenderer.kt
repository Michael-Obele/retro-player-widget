package com.michaelobele.retroplayer.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.LruCache
import com.michaelobele.retroplayer.util.formatDuration
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** One deck finish. The Bench will edit these; the widget only reads them. */
data class DeckLook(
    val id: String = "chrome-c90",
    val shellTop: Int = 0xFF5B6168.toInt(),
    val shellBottom: Int = 0xFF14171A.toInt(),
    val label: Int = 0xFFEFE5CC.toInt(),
    val ink: Int = 0xFF2A2520.toInt(),
    val accent: Int = 0xFFE9A13B.toInt(),
    val wear: Float = 0.4f,
)

/** Everything the renderer needs for one frame. No Android widget or media types leak in. */
data class CassetteFrame(
    val title: String,
    val artist: String,
    val album: String = "",
    val artwork: Bitmap? = null,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val look: DeckLook = DeckLook(),
)

/**
 * Draws the cassette in layers: a cached shell, moving reels, a cached content overlay,
 * then the live progress bar. Same input, same pixels; wear is seeded, never random per frame.
 */
class DeckRenderer {

    private data class Layout(
        val w: Float,
        val h: Float,
        val body: RectF,
        val window: RectF,
        val label: RectF,
        val wide: Boolean,
        val unit: Float,
    )

    private val baseCache = LruCache<String, Bitmap>(8)
    private val overlayCache = LruCache<String, Bitmap>(8)

    fun render(frame: CassetteFrame, width: Int, height: Int, controlInsetPx: Int = 0): Bitmap {
        val w = width.coerceAtLeast(48)
        val h = height.coerceAtLeast(48)
        val inset = controlInsetPx.coerceIn(0, (h * 0.3f).toInt())
        val layout = layoutFor(w.toFloat(), h.toFloat(), inset.toFloat())
        val base = baseCache.getOrPut("${frame.look.id}:$w:$h:$inset") { drawBase(frame.look, layout) }
        val overlay = overlayCache.getOrPut(overlayKey(frame, w, h, inset)) { drawOverlay(frame, layout) }

        val out = base.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        drawMechanism(canvas, layout, frame)
        canvas.drawBitmap(overlay, 0f, 0f, null)
        drawProgress(canvas, layout, frame)
        drawFinish(canvas, layout)
        return out
    }

    // ---------------------------------------------------------------- layout

    private fun layoutFor(w: Float, h: Float, inset: Float): Layout {
        val unit = min(w, h)
        val pad = unit * 0.035f
        val body = RectF(pad, pad, w - pad, h - pad)
        val contentBottom = body.bottom - inset
        val wide = w / h >= 1.9f
        val window: RectF
        val label: RectF
        if (wide) {
            val labelW = body.width() * 0.36f
            val gap = body.width() * 0.02f
            window = RectF(
                body.left + body.width() * 0.035f,
                body.top + body.height() * 0.08f,
                body.right - labelW - gap - body.width() * 0.03f,
                contentBottom - body.height() * 0.07f,
            )
            label = RectF(
                window.right + gap,
                body.top + body.height() * 0.06f,
                body.right - body.width() * 0.035f,
                contentBottom - body.height() * 0.06f,
            )
        } else {
            val labelH = (contentBottom - body.top) * 0.30f
            val gap = body.height() * 0.03f
            window = RectF(
                body.left + body.width() * 0.05f,
                body.top + body.height() * 0.06f,
                body.right - body.width() * 0.05f,
                contentBottom - labelH - gap - body.height() * 0.02f,
            )
            label = RectF(
                body.left + body.width() * 0.05f,
                window.bottom + gap,
                body.right - body.width() * 0.05f,
                contentBottom - body.height() * 0.02f,
            )
        }
        return Layout(w, h, body, window, label, wide, unit)
    }

    // ---------------------------------------------------------------- layers

    private fun drawBase(look: DeckLook, l: Layout): Bitmap {
        val bitmap = Bitmap.createBitmap(l.w.toInt(), l.h.toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        drawShell(c, look, l)
        drawScrews(c, l)
        drawWindowWell(c, l)
        drawWear(c, look, l)
        drawEngraving(c, l)
        return bitmap
    }

    private fun drawOverlay(frame: CassetteFrame, l: Layout): Bitmap {
        val bitmap = Bitmap.createBitmap(l.w.toInt(), l.h.toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        drawGlass(c, l)
        drawLabel(c, l, frame)
        drawSticker(c, l, frame)
        return bitmap
    }

    private fun drawShell(c: Canvas, look: DeckLook, l: Layout) {
        val radius = l.unit * 0.10f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, l.body.top, 0f, l.body.bottom,
            look.shellTop, look.shellBottom, Shader.TileMode.CLAMP,
        )
        c.drawRoundRect(l.body, radius, radius, p)

        p.shader = LinearGradient(
            0f, l.body.top, 0f, l.body.top + l.body.height() * 0.30f,
            0x30FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP,
        )
        c.drawRoundRect(l.body, radius, radius, p)

        p.shader = LinearGradient(
            0f, l.body.bottom - l.body.height() * 0.30f, 0f, l.body.bottom,
            0x00000000, 0x70000000, Shader.TileMode.CLAMP,
        )
        c.drawRoundRect(l.body, radius, radius, p)

        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (l.unit * 0.005f).coerceAtLeast(1f)
            color = 0x4DFFFFFF
        }
        c.drawRoundRect(l.body, radius, radius, rim)
    }

    private fun drawScrews(c: Canvas, l: Layout) {
        val r = l.unit * 0.015f
        val inset = l.unit * 0.045f
        val slot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x77000000
            strokeWidth = r * 0.26f
            strokeCap = Paint.Cap.ROUND
        }
        for (x in floatArrayOf(l.body.left + inset, l.body.right - inset)) {
            for (y in floatArrayOf(l.body.top + inset, l.body.bottom - inset)) {
                val grad = RadialGradient(
                    x - r * 0.35f, y - r * 0.35f, r * 1.7f,
                    intArrayOf(0xFF979DA3.toInt(), 0xFF464B50.toInt(), 0xFF191C1F.toInt()),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
                )
                c.drawCircle(x, y, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = grad })
                c.save()
                c.rotate((x + y) % 90f, x, y)
                c.drawLine(x - r * 0.55f, y, x + r * 0.55f, y, slot)
                c.restore()
            }
        }
    }

    private fun drawWindowWell(c: Canvas, l: Layout) {
        val radius = min(l.window.width(), l.window.height()) * 0.14f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, l.window.top, 0f, l.window.bottom,
            0xFF15181B.toInt(), 0xFF070809.toInt(), Shader.TileMode.CLAMP,
        )
        c.drawRoundRect(l.window, radius, radius, p)
        p.shader = LinearGradient(
            0f, l.window.top, 0f, l.window.top + l.window.height() * 0.22f,
            0x99000000.toInt(), 0x00000000, Shader.TileMode.CLAMP,
        )
        c.drawRoundRect(l.window, radius, radius, p)
    }

    private fun drawWear(c: Canvas, look: DeckLook, l: Layout) {
        if (look.wear <= 0f) return
        val seed = (look.id.hashCode().toLong() shl 32) or (l.w.toLong() * 31 + l.h.toLong())
        val random = Random(seed)
        val clip = Path().apply {
            addRoundRect(l.body, l.unit * 0.10f, l.unit * 0.10f, Path.Direction.CW)
        }
        c.save()
        c.clipPath(clip)
        val scratch = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        repeat((36 * look.wear).toInt().coerceAtLeast(1)) {
            scratch.color = if (random.nextBoolean()) 0x16FFFFFF else 0x22000000
            scratch.strokeWidth = l.unit * (0.0008f + random.nextFloat() * 0.0018f)
            val x = l.body.left + random.nextFloat() * l.body.width()
            val y = l.body.top + random.nextFloat() * l.body.height()
            val len = l.unit * (0.01f + random.nextFloat() * 0.05f)
            val angle = random.nextFloat() * (PI.toFloat() * 2f)
            c.drawLine(x, y, x + cos(angle) * len, y + sin(angle) * len, scratch)
        }
        val speck = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat((18 * look.wear).toInt()) {
            speck.color = if (random.nextBoolean()) 0x1AFFFFFF else 0x26000000
            c.drawCircle(
                l.body.left + random.nextFloat() * l.body.width(),
                l.body.top + random.nextFloat() * l.body.height(),
                l.unit * (0.001f + random.nextFloat() * 0.0028f),
                speck,
            )
        }
        c.restore()
    }

    private fun drawEngraving(c: Canvas, l: Layout) {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x33FFFFFF
            textSize = l.unit * 0.026f
            letterSpacing = 0.28f
            typeface = Typeface.MONOSPACE
        }
        c.drawText("RETRO PLAYER", l.body.left + l.unit * 0.05f, l.body.bottom - l.unit * 0.032f, paint)
    }

    // ---------------------------------------------------------------- mechanism

    private fun drawMechanism(c: Canvas, l: Layout, frame: CassetteFrame) {
        val radius = min(l.window.width(), l.window.height()) * 0.14f
        c.save()
        c.clipPath(Path().apply { addRoundRect(l.window, radius, radius, Path.Direction.CW) })

        val back = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, l.window.top, 0f, l.window.bottom,
                0xFF1B1F22.toInt(), 0xFF0A0C0E.toInt(), Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(l.window, back)

        val cy = l.window.centerY() - l.window.height() * 0.04f
        val maxPack = min(l.window.height() * 0.34f, l.window.width() * 0.15f)
        val hub = maxPack * 0.46f
        val minPack = hub * 1.15f
        val progress = frame.progress.coerceIn(0f, 1f)
        val leftPack = CassetteGeometry.tapePackRadius(progress, minPack, maxPack, takeUp = false)
        val rightPack = CassetteGeometry.tapePackRadius(progress, minPack, maxPack, takeUp = true)
        val leftCx = l.window.centerX() - l.window.width() * 0.19f
        val rightCx = l.window.centerX() + l.window.width() * 0.19f

        drawTapePath(c, l, leftCx, rightCx, cy, leftPack, rightPack)
        drawReel(c, leftCx, cy, leftPack, hub, CassetteGeometry.reelAngleDegrees(frame.positionMs, leftPack, maxPack))
        drawReel(c, rightCx, cy, rightPack, hub, CassetteGeometry.reelAngleDegrees(frame.positionMs, rightPack, maxPack))

        c.restore()
    }

    private fun drawTapePath(c: Canvas, l: Layout, leftCx: Float, rightCx: Float, cy: Float, leftPack: Float, rightPack: Float) {
        val path = Path().apply {
            moveTo(leftCx, cy + leftPack * 0.88f)
            cubicTo(
                leftCx, l.window.bottom - l.window.height() * 0.08f,
                rightCx, l.window.bottom - l.window.height() * 0.08f,
                rightCx, cy + rightPack * 0.88f,
            )
        }
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = l.unit * 0.011f
            color = 0xFF1C1511.toInt()
        })
        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = l.unit * 0.003f
            color = 0x2E6B4A33
        })

        val roller = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD9D2C2.toInt() }
        val rollerHole = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF23211D.toInt() }
        val r = l.unit * 0.013f
        for (x in floatArrayOf(l.window.left + l.window.width() * 0.13f, l.window.right - l.window.width() * 0.13f)) {
            val y = l.window.bottom - l.window.height() * 0.11f
            c.drawCircle(x, y, r, roller)
            c.drawCircle(x, y, r * 0.35f, rollerHole)
        }

        val head = RectF(
            l.window.centerX() - l.window.width() * 0.09f,
            l.window.bottom - l.window.height() * 0.16f,
            l.window.centerX() + l.window.width() * 0.09f,
            l.window.bottom - l.window.height() * 0.06f,
        )
        c.drawRoundRect(head, l.unit * 0.008f, l.unit * 0.008f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 })
    }

    private fun drawReel(c: Canvas, cx: Float, cy: Float, packR: Float, hubR: Float, angleDeg: Float) {
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }
        c.drawCircle(cx, cy + packR * 0.05f, packR * 1.02f, shadow)

        val pack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - packR * 0.3f, cy - packR * 0.3f, packR * 1.5f,
                intArrayOf(0xFF4A3B2E.toInt(), 0xFF33281F.toInt(), 0xFF1D1712.toInt()),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
            )
        }
        c.drawCircle(cx, cy, packR, pack)

        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, packR * 0.012f)
        }
        var ringR = packR * 0.94f
        var light = true
        while (ringR > hubR * 1.05f) {
            ring.color = if (light) 0x14FFFFFF else 0x1A000000
            c.drawCircle(cx, cy, ringR, ring)
            ringR -= (packR - hubR) / 9f
            light = !light
        }

        c.drawCircle(cx, cy, hubR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD8D2C2.toInt() })
        c.drawCircle(cx, cy, hubR * 0.94f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, hubR * 0.04f)
            color = 0xFF9A9486.toInt()
        })

        c.save()
        c.rotate(angleDeg, cx, cy)
        val tooth = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB6AE9C.toInt() }
        repeat(6) {
            c.rotate(60f, cx, cy)
            val path = Path().apply {
                moveTo(cx + hubR * 0.26f, cy - hubR * 0.13f)
                lineTo(cx + hubR * 0.72f, cy - hubR * 0.24f)
                lineTo(cx + hubR * 0.72f, cy + hubR * 0.24f)
                lineTo(cx + hubR * 0.26f, cy + hubR * 0.13f)
                close()
            }
            c.drawPath(path, tooth)
        }
        c.restore()

        c.drawCircle(cx, cy, hubR * 0.30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF15161A.toInt() })
        c.drawCircle(cx, cy, hubR * 0.30f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, hubR * 0.05f)
            color = 0x66FFFFFF
        })
    }

    // ---------------------------------------------------------------- content

    private fun drawGlass(c: Canvas, l: Layout) {
        val radius = min(l.window.width(), l.window.height()) * 0.14f
        c.save()
        c.clipPath(Path().apply { addRoundRect(l.window, radius, radius, Path.Direction.CW) })
        val band = Path().apply {
            moveTo(l.window.left - l.window.width() * 0.1f, l.window.top + l.window.height() * 0.60f)
            lineTo(l.window.left + l.window.width() * 0.48f, l.window.top - l.window.height() * 0.1f)
            lineTo(l.window.left + l.window.width() * 0.72f, l.window.top - l.window.height() * 0.1f)
            lineTo(l.window.left + l.window.width() * 0.18f, l.window.top + l.window.height() * 0.78f)
            close()
        }
        c.drawPath(band, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, l.window.top, 0f, l.window.bottom,
                0x26FFFFFF, 0x05FFFFFF, Shader.TileMode.CLAMP,
            )
        })
        c.restore()
        c.drawRoundRect(l.window, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, l.unit * 0.004f)
            color = 0x40FFFFFF
        })
    }

    private fun drawLabel(c: Canvas, l: Layout, frame: CassetteFrame) {
        val look = frame.look
        val radius = min(l.label.width(), l.label.height()) * 0.05f
        val paper = Paint(Paint.ANTI_ALIAS_FLAG)
        paper.shader = LinearGradient(
            0f, l.label.top, 0f, l.label.bottom,
            shade(look.label, 1.05f), shade(look.label, 0.90f), Shader.TileMode.CLAMP,
        )
        c.drawRoundRect(l.label, radius, radius, paper)
        c.drawRoundRect(l.label, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, l.unit * 0.003f)
            color = 0x33000000
        })

        val pad = min(l.label.width(), l.label.height()) * 0.10f
        val content = RectF(
            l.label.left + pad, l.label.top + pad,
            l.label.right - pad, l.label.bottom - pad,
        )

        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = look.ink
            alpha = 150
            textSize = (content.height() * 0.09f).coerceAtLeast(7f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        c.drawText("SIDE A", content.left, content.top + headerPaint.textSize, headerPaint)
        c.drawText(
            "C-90",
            content.right - headerPaint.measureText("C-90"),
            content.top + headerPaint.textSize,
            headerPaint,
        )

        val barArea = content.height() * 0.16f
        val textTop = content.top + headerPaint.textSize * 1.5f
        val textBottom = content.bottom - barArea

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = look.ink
            textSize = (content.height() * 0.26f).coerceAtLeast(10f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titleHeight = drawFittedBlock(
            c, frame.title.ifBlank { "Untitled" }, titlePaint,
            content.width(), textBottom - textTop, content.left, textTop,
            maxLines = if (l.wide) 2 else 1,
        )

        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = look.ink
            alpha = 200
            textSize = (content.height() * 0.14f).coerceAtLeast(8f)
            typeface = Typeface.create("casual", Typeface.NORMAL)
        }
        drawFittedBlock(
            c, frame.artist.ifBlank { "Unknown artist" }, artistPaint,
            content.width(), textBottom - textTop - titleHeight - content.height() * 0.04f,
            content.left, textTop + titleHeight + content.height() * 0.04f,
            maxLines = 1,
        )

        val stamp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = look.ink
            alpha = 90
            textSize = (content.height() * 0.08f).coerceAtLeast(6f)
            typeface = Typeface.MONOSPACE
        }
        c.drawText("RETRO PLAYER", content.left, content.bottom, stamp)
        c.drawText(
            "STEREO",
            content.right - stamp.measureText("STEREO"),
            content.bottom,
            stamp,
        )
    }

    private fun drawFittedBlock(
        c: Canvas,
        text: String,
        paint: TextPaint,
        maxWidth: Float,
        maxHeight: Float,
        x: Float,
        y: Float,
        maxLines: Int,
    ): Float {
        if (maxWidth <= 1f || maxHeight <= 1f) return 0f
        var size = paint.textSize
        var layout = textLayout(text, paint, maxWidth, maxLines)
        while (layout.height > maxHeight && size > 7f) {
            size -= 1f
            paint.textSize = size
            layout = textLayout(text, paint, maxWidth, maxLines)
        }
        c.save()
        c.translate(x, y)
        layout.draw(c)
        c.restore()
        return layout.height.toFloat()
    }

    private fun textLayout(text: String, paint: TextPaint, maxWidth: Float, maxLines: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth.toInt().coerceAtLeast(1))
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .setLineSpacing(0f, 1f)
            .build()

    private fun drawSticker(c: Canvas, l: Layout, frame: CassetteFrame) {
        val size = min(l.window.height() * 0.42f, l.window.width() * 0.22f)
        if (size < 10f) return
        val cx = l.window.right - size * 0.62f
        val cy = l.window.top + size * 0.62f
        c.save()
        c.rotate(-7f, cx, cy)
        val rect = RectF(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2)
        c.drawRoundRect(
            RectF(rect.left + size * 0.05f, rect.top + size * 0.06f, rect.right + size * 0.05f, rect.bottom + size * 0.06f),
            size * 0.07f, size * 0.07f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 },
        )
        c.drawRoundRect(rect, size * 0.07f, size * 0.07f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF4EFE2.toInt()
        })
        val inner = RectF(
            rect.left + size * 0.06f, rect.top + size * 0.06f,
            rect.right - size * 0.06f, rect.bottom - size * 0.06f,
        )
        c.save()
        c.clipPath(Path().apply { addRoundRect(inner, size * 0.03f, size * 0.03f, Path.Direction.CW) })
        val art = frame.artwork
        if (art != null && !art.isRecycled) {
            val scale = max(inner.width() / art.width, inner.height() / art.height)
            val srcW = (inner.width() / scale).coerceAtMost(art.width.toFloat())
            val srcH = (inner.height() / scale).coerceAtMost(art.height.toFloat())
            val src = RectF((art.width - srcW) / 2f, (art.height - srcH) / 2f, (art.width + srcW) / 2f, (art.height + srcH) / 2f)
            c.drawBitmap(art, android.graphics.Rect(src.left.toInt(), src.top.toInt(), src.right.toInt(), src.bottom.toInt()), inner, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            drawPlaceholderArt(c, inner, frame)
        }
        c.restore()
        c.restore()
    }

    private fun drawPlaceholderArt(c: Canvas, rect: RectF, frame: CassetteFrame) {
        val hue = ((frame.title.hashCode() and 0x7FFFFFFF) % 360).toFloat()
        val top = Color.HSVToColor(floatArrayOf(hue, 0.52f, 0.72f))
        val bottom = Color.HSVToColor(floatArrayOf((hue + 40f) % 360f, 0.62f, 0.42f))
        c.drawRect(rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, top, bottom, Shader.TileMode.CLAMP)
        })
        val initial = frame.title.trimStart().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE6FFFFFF.toInt()
            textSize = rect.height() * 0.55f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText(initial, rect.centerX(), rect.centerY() + p.textSize * 0.36f, p)
    }

    // ---------------------------------------------------------------- live bits

    private fun drawProgress(c: Canvas, l: Layout, frame: CassetteFrame) {
        val pad = min(l.label.width(), l.label.height()) * 0.10f
        val left = l.label.left + pad
        val right = l.label.right - pad
        val barH = max(2f, l.unit * 0.010f)
        val y = l.label.bottom - pad - barH
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000 }
        c.drawRoundRect(RectF(left, y, right, y + barH), barH / 2, barH / 2, bg)

        val progress = frame.progress.coerceIn(0f, 1f)
        val fillRight = left + (right - left) * progress
        if (fillRight > left + barH) {
            c.drawRoundRect(RectF(left, y, fillRight, y + barH), barH / 2, barH / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = frame.look.accent
            })
        }
        c.drawCircle(fillRight, y + barH / 2, barH * 1.1f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = frame.look.accent
        })
        c.drawCircle(fillRight, y + barH / 2, barH * 0.45f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x66FFFFFF
        })

        val time = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = frame.look.ink
            alpha = 130
            textSize = (l.unit * 0.035f).coerceAtLeast(7f)
            typeface = Typeface.MONOSPACE
        }
        val text = "${formatDuration(frame.positionMs)} / ${formatDuration(frame.durationMs)}"
        c.drawText(text, left, y - time.textSize * 0.35f, time)
    }

    private fun drawFinish(c: Canvas, l: Layout) {
        val radius = l.unit * 0.10f
        c.drawRoundRect(l.body, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                l.w / 2f, l.h / 2f, max(l.w, l.h) * 0.72f,
                intArrayOf(0x00000000, 0x38000000), floatArrayOf(0.55f, 1f), Shader.TileMode.CLAMP,
            )
        })
        c.drawRoundRect(l.body, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, l.body.top, 0f, l.body.top + l.body.height() * 0.10f,
                0x1FFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP,
            )
        })
    }

    private fun overlayKey(frame: CassetteFrame, w: Int, h: Int, inset: Int): String =
        "${frame.look.id}:$w:$h:$inset:${frame.title}:${frame.artist}:${frame.album}:${frame.artwork?.let { System.identityHashCode(it) } ?: 0}"

    private fun shade(color: Int, factor: Float): Int {
        fun channel(value: Int) = (value * factor).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(color), channel(Color.red(color)), channel(Color.green(color)), channel(Color.blue(color)))
    }

    private fun <V> LruCache<String, V>.getOrPut(key: String, create: () -> V): V {
        get(key)?.let { return it }
        val value = create()
        put(key, value)
        return value
    }
}
