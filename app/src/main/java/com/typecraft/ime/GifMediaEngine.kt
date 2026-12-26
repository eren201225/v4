package com.typecraft.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.AnimationDrawable
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 100% offline animated GIF89a encoder + PNG Sticker renderer + Wallpaper loader.
 * Zero heavy dependencies and works smoothly on 2 GB RAM phones.
 */
object GifMediaEngine {
    private var cachedWallpaper: Bitmap? = null
    private var cachedWallpaperKey: String = ""
    private val previewCache = mutableMapOf<String, List<Bitmap>>()

    // Fixed 256-color palette: 0..215 = 6x6x6 RGB cube, 216..255 = 40 grayscale shades
    private val paletteRgb: IntArray by lazy {
        val pal = IntArray(256 * 3)
        var idx = 0
        val levels = intArrayOf(0, 51, 102, 153, 204, 255)
        for (r in levels) {
            for (g in levels) {
                for (b in levels) {
                    pal[idx++] = r
                    pal[idx++] = g
                    pal[idx++] = b
                }
            }
        }
        for (i in 0 until 40) {
            val v = (i * 255) / 39
            pal[idx++] = v
            pal[idx++] = v
            pal[idx++] = v
        }
        pal
    }

    private fun quantizePixel(argb: Int): Int {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        val ri = (r * 5 + 127) / 255
        val gi = (g * 5 + 127) / 255
        val bi = (b * 5 + 127) / 255
        return ri * 36 + gi * 6 + bi
    }

    // Standard GIF89a multi-frame encoder using strict 9-bit clear-code resets (100% spec compliant!)
    private fun encodeAnimatedGif(frames: List<Bitmap>, delayCs: Int = 10): ByteArray {
        val w = frames.first().width
        val h = frames.first().height
        val out = ByteArrayOutputStream()

        // Header
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        // Logical screen descriptor
        writeShortLE(out, w)
        writeShortLE(out, h)
        out.write(0xF7) // Global Color Table flag=1, res=7, sort=0, size=7 (256 colors)
        out.write(0)    // BG color index
        out.write(0)    // Pixel aspect ratio
        // Global color table (768 bytes)
        for (v in paletteRgb) out.write(v)

        // Netscape 2.0 infinite loop application extension
        out.write(0x21)
        out.write(0xFF)
        out.write(11)
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(3)
        out.write(1)
        writeShortLE(out, 0) // loop forever
        out.write(0)

        val pixels = IntArray(w * h)
        for (bmp in frames) {
            // Graphics Control Extension
            out.write(0x21)
            out.write(0xF9)
            out.write(4)
            out.write(0x04) // disposal=1 (do not dispose), no transparency
            writeShortLE(out, delayCs)
            out.write(0)
            out.write(0)

            // Image Descriptor
            out.write(0x2C)
            writeShortLE(out, 0)
            writeShortLE(out, 0)
            writeShortLE(out, w)
            writeShortLE(out, h)
            out.write(0) // no local color table

            // LZW minimum code size = 8
            out.write(8)
            val lzw = BitBlockWriter(out)
            val clearCode = 256
            val eoiCode = 257
            lzw.writeCode9(clearCode)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            var sinceClear = 0
            for (i in pixels.indices) {
                lzw.writeCode9(quantizePixel(pixels[i]))
                sinceClear++
                // Reset before decoder dictionary hits 512 so codeSize stays strictly 9 bits
                if (sinceClear >= 235) {
                    lzw.writeCode9(clearCode)
                    sinceClear = 0
                }
            }
            lzw.writeCode9(eoiCode)
            lzw.finish()
            out.write(0) // block terminator
        }
        // GIF Trailer
        out.write(0x3B)
        return out.toByteArray()
    }

    private fun writeShortLE(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF)
        out.write((v ushr 8) and 0xFF)
    }

    private class BitBlockWriter(private val out: ByteArrayOutputStream) {
        private val block = ByteArray(255)
        private var blockLen = 0
        private var bitBuf = 0
        private var bitCount = 0

        fun writeCode9(code: Int) {
            bitBuf = bitBuf or ((code and 0x1FF) shl bitCount)
            bitCount += 9
            while (bitCount >= 8) {
                block[blockLen++] = (bitBuf and 0xFF).toByte()
                bitBuf = bitBuf ushr 8
                bitCount -= 8
                if (blockLen == 255) flush()
            }
        }

        private fun flush() {
            if (blockLen > 0) {
                out.write(blockLen)
                out.write(block, 0, blockLen)
                blockLen = 0
            }
        }

        fun finish() {
            if (bitCount > 0) {
                block[blockLen++] = (bitBuf and 0xFF).toByte()
                bitBuf = 0
                bitCount = 0
            }
            flush()
        }
    }

    fun getGifFrames(gif: GifReaction, w: Int = 128, h: Int = 92): List<Bitmap> {
        val key = "${gif.id}_${w}x${h}"
        previewCache[key]?.let { return it }
        // Cap RAM usage cleanly for 2 GB RAM Android phones
        if (previewCache.size >= 16) {
            val firstKey = previewCache.keys.firstOrNull()
            if (firstKey != null) previewCache.remove(firstKey)
        }

        val frameCount = 8
        val list = mutableListOf<Bitmap>()
        val c1 = Color.parseColor(gif.bgHex)
        val c2 = Color.parseColor(gif.bg2Hex)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = h * 0.48f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = h * 0.16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 0f, 2f, Color.argb(140, 0, 0, 0))
        }
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(95, 255, 255, 255)
        }

        for (i in 0 until frameCount) {
            val phase = (i.toFloat() / frameCount) * (2.0 * PI)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val cv = Canvas(bmp)

            val shift = (sin(phase) * w * 0.18).toFloat()
            bgPaint.shader = LinearGradient(
                shift, 0f, w + shift, h.toFloat(),
                c1, c2, Shader.TileMode.CLAMP
            )
            cv.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 14f, 14f, bgPaint)

            val rad = (h * 0.28f) + (sin(phase) * 8f).toFloat()
            ringPaint.alpha = (65 + (cos(phase) * 45).toInt()).coerceIn(20, 125)
            cv.drawCircle(w / 2f, h * 0.42f, rad, ringPaint)

            for (s in 0 until 7) {
                val sx = ((w * 0.12f) + (s * w * 0.13f) + sin(phase + s) * 6f).toFloat()
                val sy = ((h * 0.16f) + ((s % 3) * h * 0.26f) + cos(phase + s * 1.4) * 6f).toFloat()
                sparklePaint.alpha = (110 + (sin(phase + s * 2.0) * 115).toInt()).coerceIn(30, 245)
                cv.drawCircle(sx, sy, 2.5f + (s % 2), sparklePaint)
            }

            cv.save()
            val cx = w / 2f
            val cy = h * 0.45f
            when (gif.anim) {
                "bounce" -> cv.translate(0f, (-sin(phase).let { if (it < 0) -it else it } * h * 0.14).toFloat())
                "shake" -> cv.rotate((sin(phase * 2.0) * 15.0).toFloat(), cx, cy)
                "pulse" -> {
                    val sc = 1f + (sin(phase) * 0.20).toFloat()
                    cv.scale(sc, sc, cx, cy)
                }
                "zoom" -> {
                    val sc = 0.85f + ((sin(phase) + 1.0) * 0.19).toFloat()
                    cv.scale(sc, sc, cx, cy)
                }
                "spin" -> cv.rotate((i.toFloat() / frameCount) * 360f, cx, cy)
                "wave" -> {
                    cv.translate((sin(phase) * w * 0.08).toFloat(), 0f)
                    cv.rotate((cos(phase) * 12.0).toFloat(), cx, cy)
                }
                else -> cv.translate(0f, (sin(phase) * h * 0.09).toFloat())
            }
            val ey = cy - (emojiPaint.descent() + emojiPaint.ascent()) / 2f
            cv.drawText(gif.emoji, cx, ey, emojiPaint)
            cv.restore()

            val ly = h * 0.87f
            cv.drawText(gif.label, w / 2f, ly, labelPaint)
            list.add(bmp)
        }
        previewCache[key] = list
        return list
    }

    fun buildAnimationDrawable(context: Context, gif: GifReaction): AnimationDrawable {
        val anim = AnimationDrawable().apply { isOneShot = false }
        val frames = getGifFrames(gif, 128, 92)
        frames.forEach { bmp ->
            anim.addFrame(BitmapDrawable(context.resources, bmp), 105)
        }
        return anim
    }

    fun getOrCreateGifUri(context: Context, gif: GifReaction): Uri? {
        return try {
            val dir = File(context.cacheDir, "gifs").apply { mkdirs() }
            val outFile = File(dir, "mk_v2_${gif.id}.gif")
            if (!outFile.exists() || outFile.length() < 1000L) {
                val bytes = encodeAnimatedGif(getGifFrames(gif, 128, 92), 10)
                FileOutputStream(outFile).use { it.write(bytes) }
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        } catch (_: Exception) {
            null
        }
    }

    fun renderStickerBitmap(sticker: StickerItem, size: Int = 220): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val c1 = Color.parseColor(sticker.bgHex)
        val c2 = Color.parseColor(sticker.bg2Hex)

        // Outer die-cut white border
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        cv.drawRoundRect(RectF(8f, 8f, size - 8f, size - 8f), 42f, 42f, whitePaint)

        // Gradient badge
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), c1, c2, Shader.TileMode.CLAMP)
        }
        cv.drawRoundRect(RectF(18f, 18f, size - 18f, size - 18f), 34f, 34f, badgePaint)

        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = size * 0.44f
        }
        val ey = size * 0.46f - (emojiPaint.descent() + emojiPaint.ascent()) / 2f
        cv.drawText(sticker.emoji, size / 2f, ey, emojiPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = size * 0.13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 0f, 2f, Color.argb(150, 0, 0, 0))
        }
        cv.drawText(sticker.title, size / 2f, size * 0.80f, labelPaint)
        return bmp
    }

    fun getOrCreateStickerUri(context: Context, sticker: StickerItem): Uri? {
        return try {
            val dir = File(context.cacheDir, "stickers").apply { mkdirs() }
            val outFile = File(dir, "mk_st_${sticker.id}.png")
            if (!outFile.exists() || outFile.length() < 500L) {
                val bmp = renderStickerBitmap(sticker, 220)
                FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 92, it) }
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        } catch (_: Exception) {
            null
        }
    }

    // Wallpaper helpers
    fun wallpaperFile(context: Context): File = File(context.filesDir, "keyboard_bg.jpg")

    fun saveWallpaperFromUri(context: Context, uri: Uri): Boolean {
        return try {
            val stream = context.contentResolver.openInputStream(uri) ?: return false
            val decoded = BitmapFactory.decodeStream(stream) ?: return false
            stream.close()
            // Downscale for snappy rendering on 2 GB RAM phones
            val maxDim = 960f
            val scale = minOf(maxDim / decoded.width, maxDim / decoded.height, 1f)
            val nw = (decoded.width * scale).roundToInt().coerceAtLeast(1)
            val nh = (decoded.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = if (scale < 1f) Bitmap.createScaledBitmap(decoded, nw, nh, true) else decoded
            FileOutputStream(wallpaperFile(context)).use {
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, it)
            }
            if (scaled !== decoded) decoded.recycle()
            clearWallpaperCache()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun clearWallpaper(context: Context) {
        val f = wallpaperFile(context)
        if (f.exists()) f.delete()
        clearWallpaperCache()
    }

    fun clearWallpaperCache() {
        cachedWallpaper = null
        cachedWallpaperKey = ""
    }

    private fun fastBlur(src: Bitmap, radius: Int): Bitmap {
        if (radius <= 0) return src
        val factor = (1f + radius * 0.45f).coerceAtLeast(1.2f)
        val sw = (src.width / factor).roundToInt().coerceAtLeast(16)
        val sh = (src.height / factor).roundToInt().coerceAtLeast(16)
        val small = Bitmap.createScaledBitmap(src, sw, sh, true)
        return Bitmap.createScaledBitmap(small, src.width, src.height, true)
    }

    fun getWallpaperBitmap(context: Context, config: ThemeConfig, w: Int, h: Int): Bitmap? {
        if (w <= 0 || h <= 0) return null
        val key = "${config.hasCustomWallpaper}_${config.wallpaperPresetId}_${config.wallpaperBlurRadius}_${config.wallpaperVersion}_${w}x${h}"
        if (cachedWallpaperKey == key && cachedWallpaper != null) return cachedWallpaper

        var base: Bitmap? = null
        if (config.hasCustomWallpaper) {
            val f = wallpaperFile(context)
            if (f.exists()) {
                try {
                    base = BitmapFactory.decodeFile(f.absolutePath)
                } catch (_: Exception) {}
            }
        }
        if (base == null && config.wallpaperPresetId != "none") {
            val wp = ThemeConfig.WALLPAPER_PRESETS.firstOrNull { it.id == config.wallpaperPresetId }
            if (wp != null) {
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val cv = Canvas(bmp)
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                p.shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(Color.parseColor(wp.startHex), Color.parseColor(wp.endHex), Color.parseColor(wp.startHex)),
                    floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
                )
                cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
                // Subtle decorative accent glow orbs
                p.shader = null
                p.color = Color.parseColor(wp.accentHex)
                p.alpha = 50
                cv.drawCircle(w * 0.18f, h * 0.25f, h * 0.55f, p)
                cv.drawCircle(w * 0.85f, h * 0.80f, h * 0.45f, p)
                base = bmp
            }
        }
        val finalBmp = if (base != null && config.wallpaperBlurRadius > 0) {
            fastBlur(base, config.wallpaperBlurRadius)
        } else {
            base
        }
        cachedWallpaper = finalBmp
        cachedWallpaperKey = key
        return finalBmp
    }
}
