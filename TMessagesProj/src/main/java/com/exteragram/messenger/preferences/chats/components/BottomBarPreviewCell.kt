package com.exteragram.messenger.preferences.chats.components

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.view.View
import androidx.annotation.Nullable
import androidx.core.graphics.ColorUtils
import com.exteragram.messenger.preferences.components.CustomPreferenceCell
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.AndroidUtilities.dpf2
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.CubicBezierInterpolator
import org.telegram.ui.Components.MotionBackgroundDrawable

@SuppressLint("ViewConstructor")
class BottomBarPreviewCell(context: Context) : View(context), CustomPreferenceCell {

    private val clipPath = Path()
    private val cardRect = RectF()
    private val leftPlusPillRect = RectF()
    private val inputPillRect = RectF()
    private val micPillRect = RectF()
    private val sendAsRect = RectF()

    private val fallbackBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val patternPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpf2(1.4f)
        strokeCap = Paint.Cap.ROUND
    }
    private val glassFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glassStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpf2(0.8f)
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpf2(1.85f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val sendAsPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hintTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = dpf2(15.5f)
    }

    private var iosInputProgress = if (com.exteragram.messenger.iosStyledInputField) 1f else 0f
    private var sendAsVisibleProgress = if (com.exteragram.messenger.hideSendAsPeer) 0f else 1f
    private var stateAnimator: ValueAnimator? = null

    fun updatePreviewState(animated: Boolean = true) {
        stateAnimator?.cancel()
        val startIos = iosInputProgress
        val startSendAs = sendAsVisibleProgress

        val targetIos = if (com.exteragram.messenger.iosStyledInputField) 1f else 0f
        val targetSendAs = if (com.exteragram.messenger.hideSendAsPeer) 0f else 1f

        if (!animated) {
            iosInputProgress = targetIos
            sendAsVisibleProgress = targetSendAs
            invalidate()
            return
        }

        stateAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240
            interpolator = CubicBezierInterpolator.EASE_OUT_QUINT
            addUpdateListener {
                val t = it.animatedValue as Float
                iosInputProgress = AndroidUtilities.lerp(startIos, targetIos, t)
                sendAsVisibleProgress = AndroidUtilities.lerp(startSendAs, targetSendAs, t)
                invalidate()
            }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(dp(84f), MeasureSpec.EXACTLY)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val hMargin = dpf2(16f)
        val vMargin = dpf2(6f)
        cardRect.set(hMargin, vMargin, width - hMargin, height - vMargin)
        val cardRadius = dpf2(18f)

        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(cardRect, cardRadius, cardRadius, Path.Direction.CW)
        canvas.clipPath(clipPath)

        drawWallpaperBackground(canvas, cardRect)

        val isDark = Theme.isCurrentThemeDark()
        val baseGlass = if (isDark) 0xFF1F242A.toInt() else 0xFFFFFFFF.toInt()
        glassFillPaint.color = ColorUtils.setAlphaComponent(baseGlass, if (isDark) 210 else 232)
        glassStrokePaint.color = ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), if (isDark) 36 else 185)

        val pillH = dpf2(44f)
        val pillR = pillH / 2f
        val pillTop = cardRect.centerY() - pillH / 2f
        val pillBottom = pillTop + pillH
        val sidePad = dpf2(12f)
        val gap = dpf2(8f)

        val iconColor = Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon)
        iconPaint.color = iconColor

        // 1. Right Mic Pill
        val micRight = cardRect.right - sidePad
        val micLeft = micRight - pillH
        micPillRect.set(micLeft, pillTop, micRight, pillBottom)
        drawGlassPill(canvas, micPillRect, pillR)
        drawMicGlyph(canvas, micPillRect.centerX(), micPillRect.centerY())

        // 2. Left "+" Pill (appears when iOS-styled message input field is ON)
        val plusSlotW = (pillH + gap) * iosInputProgress
        if (iosInputProgress > 0.01f) {
            val plusAlpha = (255 * iosInputProgress).toInt().coerceIn(0, 255)
            val curPlusSize = AndroidUtilities.lerp(pillH * 0.65f, pillH, iosInputProgress)
            val plusCx = cardRect.left + sidePad + curPlusSize / 2f
            val plusCy = cardRect.centerY()
            leftPlusPillRect.set(
                plusCx - curPlusSize / 2f,
                plusCy - curPlusSize / 2f,
                plusCx + curPlusSize / 2f,
                plusCy + curPlusSize / 2f
            )
            glassFillPaint.alpha = ((if (isDark) 210 else 232) * iosInputProgress).toInt()
            glassStrokePaint.alpha = ((if (isDark) 36 else 185) * iosInputProgress).toInt()
            drawGlassPill(canvas, leftPlusPillRect, curPlusSize / 2f)

            glassFillPaint.alpha = if (isDark) 210 else 232
            glassStrokePaint.alpha = if (isDark) 36 else 185

            iconPaint.alpha = plusAlpha
            val arm = dpf2(6.5f) * iosInputProgress
            canvas.drawLine(plusCx - arm, plusCy, plusCx + arm, plusCy, iconPaint)
            canvas.drawLine(plusCx, plusCy - arm, plusCx, plusCy + arm, iconPaint)
            iconPaint.alpha = 255
        }

        // 3. Center Input Field Pill
        val inputLeft = cardRect.left + sidePad + plusSlotW
        val inputRight = micLeft - gap
        inputPillRect.set(inputLeft, pillTop, inputRight, pillBottom)
        drawGlassPill(canvas, inputPillRect, pillR)

        // Optional Send-As peer avatar badge on left of input
        val sendAsOffset = dpf2(26f) * sendAsVisibleProgress
        if (sendAsVisibleProgress > 0.01f) {
            val r = dpf2(11f) * sendAsVisibleProgress
            val cx = inputPillRect.left + dpf2(18f)
            val cy = inputPillRect.centerY()
            sendAsRect.set(cx - r, cy - r, cx + r, cy + r)
            sendAsPaint.color = ColorUtils.setAlphaComponent(
                Theme.getColor(Theme.key_featuredStickers_addButton),
                (230 * sendAsVisibleProgress).toInt()
            )
            canvas.drawOval(sendAsRect, sendAsPaint)
        }

        // Left Emoji (when iOS OFF) vs Right Emoji (when iOS ON)
        val leftEmojiCx = inputPillRect.left + dpf2(21f) + sendAsOffset
        val rightEmojiCx = inputPillRect.right - dpf2(21f)
        val emojiCx = AndroidUtilities.lerp(leftEmojiCx, rightEmojiCx, iosInputProgress)
        drawEmojiGlyph(canvas, emojiCx, inputPillRect.centerY())

        // Right Paperclip (fades out when iOS ON because it moves to left "+" pill)
        if (iosInputProgress < 0.99f) {
            val clipAlpha = (255 * (1f - iosInputProgress)).toInt().coerceIn(0, 255)
            iconPaint.alpha = clipAlpha
            drawAttachGlyph(canvas, inputPillRect.right - dpf2(21f), inputPillRect.centerY())
            iconPaint.alpha = 255
        }

        // Placeholder "Message" text
        hintTextPaint.color = Theme.getColor(Theme.key_chat_messagePanelHint)
        val textLeft = AndroidUtilities.lerp(
            inputPillRect.left + dpf2(40f) + sendAsOffset,
            inputPillRect.left + dpf2(16f) + sendAsOffset,
            iosInputProgress
        )
        val textY = inputPillRect.centerY() - (hintTextPaint.descent() + hintTextPaint.ascent()) / 2f
        val msgLabel = LocaleController.getString(R.string.Message)
        canvas.drawText(msgLabel, textLeft, textY, hintTextPaint)

        canvas.restore()
    }

    private fun drawGlassPill(canvas: Canvas, rect: RectF, radius: Float) {
        canvas.drawRoundRect(rect, radius, radius, glassFillPaint)
        canvas.drawRoundRect(rect, radius, radius, glassStrokePaint)
    }

    private fun drawEmojiGlyph(canvas: Canvas, cx: Float, cy: Float) {
        val r = dpf2(8.5f)
        canvas.drawCircle(cx, cy, r, iconPaint)
        canvas.drawCircle(cx - dpf2(2.8f), cy - dpf2(2f), dpf2(0.8f), iconPaint)
        canvas.drawCircle(cx + dpf2(2.8f), cy - dpf2(2f), dpf2(0.8f), iconPaint)
        val smileRect = RectF(cx - dpf2(4f), cy - dpf2(3.5f), cx + dpf2(4f), cy + dpf2(4.2f))
        canvas.drawArc(smileRect, 20f, 140f, false, iconPaint)
    }

    private fun drawAttachGlyph(canvas: Canvas, cx: Float, cy: Float) {
        canvas.save()
        canvas.rotate(-45f, cx, cy)
        val rect = RectF(cx - dpf2(7f), cy - dpf2(3.5f), cx + dpf2(7f), cy + dpf2(3.5f))
        canvas.drawRoundRect(rect, dpf2(3.5f), dpf2(3.5f), iconPaint)
        canvas.restore()
    }

    private fun drawMicGlyph(canvas: Canvas, cx: Float, cy: Float) {
        val body = RectF(cx - dpf2(3.2f), cy - dpf2(7.5f), cx + dpf2(3.2f), cy + dpf2(1.5f))
        canvas.drawRoundRect(body, dpf2(3.2f), dpf2(3.2f), iconPaint)
        val arc = RectF(cx - dpf2(6.2f), cy - dpf2(4f), cx + dpf2(6.2f), cy + dpf2(4.8f))
        canvas.drawArc(arc, 0f, 180f, false, iconPaint)
        canvas.drawLine(cx, cy + dpf2(4.8f), cx, cy + dpf2(8.2f), iconPaint)
    }

    private fun drawWallpaperBackground(canvas: Canvas, bounds: RectF) {
        val cached: Drawable? = Theme.getCachedWallpaper()
        if (cached is MotionBackgroundDrawable || cached is BitmapDrawable || cached is ColorDrawable) {
            cached.setBounds(
                bounds.left.toInt(),
                bounds.top.toInt(),
                bounds.right.toInt(),
                bounds.bottom.toInt()
            )
            cached.draw(canvas)
            return
        }

        val isDark = Theme.isCurrentThemeDark()
        fallbackBgPaint.shader = LinearGradient(
            bounds.left, bounds.top, bounds.right, bounds.bottom,
            if (isDark) intArrayOf(0xFF1A2922.toInt(), 0xFF22362B.toInt(), 0xFF182620.toInt())
            else intArrayOf(0xFF9EC589.toInt(), 0xFFB8D49B.toInt(), 0xFF8FB97E.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(bounds, fallbackBgPaint)

        patternPaint.color = ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), if (isDark) 18 else 42)
        var x = bounds.left + dpf2(22f)
        var idx = 0
        while (x < bounds.right - dpf2(16f)) {
            val y = if (idx % 2 == 0) bounds.top + dpf2(18f) else bounds.bottom - dpf2(18f)
            canvas.drawCircle(x, y, dpf2(7f), patternPaint)
            x += dpf2(44f)
            idx++
        }
    }

    override fun isSameCell(@Nullable other: Any?): Boolean = this === other
}
