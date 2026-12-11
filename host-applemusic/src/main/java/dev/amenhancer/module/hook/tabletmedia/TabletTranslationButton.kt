package dev.amenhancer.module.hook.tabletmedia

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import dev.amenhancer.module.host.OwnedHostProperty
import kotlin.math.roundToInt

/** Keeps the host's clickable popup anchor and restores its appearance when the tablet layout closes. */
internal class TabletTranslationButton(val view: ImageView, iconId: Int) : AutoCloseable {
    private val image = OwnedHostProperty({ view.drawable }, view::setImageDrawable)
    private val background = OwnedHostProperty({ view.background }, view::setBackground)
    private val scale = OwnedHostProperty({ view.scaleType }, view::setScaleType)
    private val tint = OwnedHostProperty({ view.imageTintList }, view::setImageTintList)
    private val selected = OwnedHostProperty({ view.isSelected }, view::setSelected)
    private val relative = view.isPaddingRelative
    private val padding = OwnedHostProperty({
        if (relative) Rect(view.paddingStart, view.paddingTop, view.paddingEnd, view.paddingBottom)
        else Rect(view.paddingLeft, view.paddingTop, view.paddingRight, view.paddingBottom)
    }, { p ->
        if (relative) view.setPaddingRelative(p.left, p.top, p.right, p.bottom)
        else view.setPadding(p.left, p.top, p.right, p.bottom)
    })
    private val dimensions = OwnedHostProperty({
        val params = view.layoutParams
        Triple(params, params.width, params.height)
    }, { (params, width, height) ->
        params.width = width
        params.height = height
        view.layoutParams = params
    })
    private val zOrder = OwnedHostProperty({ view.translationZ }, { view.translationZ = it })
    private val glyph = view.resources.getDrawable(iconId, view.context.theme).mutate()
    private var selectedGlyph: Drawable? = null
    private var iconSize = 0
    private var sourceBackground: Drawable? = null
    private var footerBackground: Drawable? = null

    fun show(lyrics: ImageView, active: Boolean) {
        val size = lyrics.drawable?.intrinsicWidth?.takeIf { it > 0 }
            ?: (28 * view.resources.displayMetrics.density).roundToInt()
        if (size != iconSize) {
            iconSize = size
            selectedGlyph = selectedIcon(size)
        }
        val icon = if (active) selectedGlyph else glyph
        if (view.drawable !== icon) image.set(icon)
        if (lyrics.background !== sourceBackground) {
            sourceBackground = lyrics.background
            footerBackground = lyrics.background?.constantState?.newDrawable(view.resources)?.mutate()
        }
        if (view.scaleType != ImageView.ScaleType.CENTER) scale.set(ImageView.ScaleType.CENTER)
        if (view.isSelected != active) selected.set(active)
        if (view.imageTintList != lyrics.imageTintList) tint.set(lyrics.imageTintList)
        if (view.translationZ < .01f) zOrder.set(.01f)
        if (view.background !== footerBackground || view.paddingLeft != 0 || view.paddingRight != 0 ||
            view.paddingTop != 0 || view.paddingBottom != 0) {
            padding.set(Rect())
            if (view.background !== footerBackground) background.set(footerBackground)
            if (view.paddingLeft != 0 || view.paddingRight != 0 || view.paddingTop != 0 || view.paddingBottom != 0)
                view.setPadding(0, 0, 0, 0)
        }
        val params = view.layoutParams
        if (params.width != lyrics.width || params.height != lyrics.height)
            dimensions.set(Triple(params, lyrics.width, lyrics.height))
    }

    private fun selectedIcon(size: Int): Drawable {
        val bitmap = Bitmap.createBitmap(view.resources.displayMetrics, size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val extent = size.toFloat()
        val radius = extent * 6 / 28
        canvas.drawRoundRect(0f, 0f, extent, extent, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        // Cut the native translation symbol out of the same 28-by-28 rounded tile as the lyrics selector.
        val cutout = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
        val layer = canvas.saveLayer(0f, 0f, extent, extent, cutout)
        val mask = glyph.constantState?.newDrawable(view.resources)?.mutate() ?: glyph
        val inset = (size * 2f / 28).roundToInt()
        mask.setBounds(inset, inset, size - inset, size - inset)
        mask.draw(canvas)
        canvas.restoreToCount(layer)
        return BitmapDrawable(view.resources, bitmap)
    }

    override fun close() {
        zOrder.close()
        dimensions.close()
        selected.close()
        scale.close()
        tint.close()
        background.close()
        padding.close()
        image.close()
    }
}
