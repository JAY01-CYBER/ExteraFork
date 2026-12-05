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
import org.telegram.messenger.ImageLocation
import org.telegram.messenger.ImageReceiver
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.messenger.UserConfig
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.AvatarDrawable
import org.telegram.ui.Components.CubicBezierInterpolator
import org.telegram.ui.Components.MotionBackgroundDrawable

@SuppressLint("ViewConstructor")
class ChatHeaderPreviewCell(context: Context) : View(context), CustomPreferenceCell {

    private val clipPath = Path()
    private val cardRect = RectF()
    private val leftPillRect = RectF()
    private val centerPillRect = RectF()
    private val rightPillRect = RectF()
    private val badgeRect = RectF()
    private val backArrowPath = Path()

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
    private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dpf2(2.1f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val badgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = AndroidUtilities.bold()
        textSize = dpf2(12f)
        textAlign = Paint.Align.CENTER
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val titleTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = AndroidUtilities.bold()
        textSize = dpf2(15.5f)
    }
    private val statusTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = dpf2(12.5f)
    }

    private val avatarReceiver = ImageReceiver(this)
    private val avatarDrawable = AvatarDrawable()
    private var previewUserName = "Jay"

    private var adaptiveProgress = if (com.exteragram.messenger.adaptiveBubbleWidth) 1f else 0f
    private var centerTitleProgress = if (com.exteragram.messenger.centerTitle) 1f else 0f
    private var counterProgress = if (com.exteragram.messenger.showUnreadChatsCounter) 1f else 0f
    private var iosCounterProgress = if (com.exteragram.messenger.iosStyledCounter) 1f else 0f
    private var stateAnimator: ValueAnimator? = null

    init {
        avatarReceiver.setRoundRadius(dp(19f))
        loadCurrentUserAvatar()
    }

    private fun loadCurrentUserAvatar() {
        val user = UserConfig.getInstance(UserConfig.selectedAccount).getCurrentUser()
        if (user != null) {
            if (!user.first_name.isNullOrBlank()) {
                previewUserName = user.first_name
            }
            avatarDrawable.setInfo(user)
            avatarReceiver.setImage(
                ImageLocation.getForUser(user, ImageLocation.TYPE_SMALL),
                "50_50",
                avatarDrawable,
                null,
                user,
                0
            )
        } else {
            avatarDrawable.setInfo(0, "J", "C")
            avatarReceiver.setImageBitmap(avatarDrawable)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        avatarReceiver.onAttachedToWindow()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        avatarReceiver.onDetachedFromWindow()
    }

    fun updatePreviewState(animated: Boolean = true) {
        stateAnimator?.cancel()
        val startAdaptive = adaptiveProgress
        val startCenter = centerTitleProgress
        val startCounter = counterProgress
        val startIos = iosCounterProgress

        val targetAdaptive = if (com.exteragram.messenger.adaptiveBubbleWidth) 1f else 0f
        val targetCenter = if (com.exteragram.messenger.centerTitle) 1f else 0f
        val targetCounter = if (com.exteragram.messenger.showUnreadChatsCounter) 1f else 0f
        val targetIos = if (com.exteragram.messenger.iosStyledCounter) 1f else 0f

        if (!animated) {
            adaptiveProgress = targetAdaptive
            centerTitleProgress = targetCenter
            counterProgress = targetCounter
            iosCounterProgress = targetIos
            invalidate()
            return
        }

        stateAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240
            interpolator = CubicBezierInterpolator.EASE_OUT_QUINT
            addUpdateListener {
                val t = it.animatedValue as Float
                adaptiveProgress = AndroidUtilities.lerp(startAdaptive, targetAdaptive, t)
                centerTitleProgress = AndroidUtilities.lerp(startCenter, targetCenter, t)
                counterProgress = AndroidUtilities.lerp(startCounter, targetCounter, t)
                iosCounterProgress = AndroidUtilities.lerp(startIos, targetIos, t)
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
        glassFillPaint.color = ColorUtils.setAlphaComponent(baseGlass, if (isDark) 205 else 225)
        glassStrokePaint.color = ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), if (isDark) 36 else 180)

        val pillH = dpf2(44f)
        val pillR = pillH / 2f
        val pillTop = cardRect.centerY() - pillH / 2f
        val pillBottom = pillTop + pillH
        val sidePad = dpf2(12f)

        // 1. Left Back Pill (< [10])
        val iosExtraW = dpf2(32f) * counterProgress * iosCounterProgress
        val leftPillW = pillH + iosExtraW
        val leftPillX = cardRect.left + sidePad
        leftPillRect.set(leftPillX, pillTop, leftPillX + leftPillW, pillBottom)
        drawGlassPill(canvas, leftPillRect, pillR)

        val iconColor = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText)
        arrowPaint.color = iconColor
        val arrowCx = leftPillRect.left + pillH / 2f - dpf2(2f) * counterProgress * iosCounterProgress
        val arrowCy = leftPillRect.centerY()
        val arrowHalfH = dpf2(6.5f)
        val arrowW = dpf2(6.5f)
        backArrowPath.reset()
        backArrowPath.moveTo(arrowCx + arrowW / 2f, arrowCy - arrowHalfH)
        backArrowPath.lineTo(arrowCx - arrowW / 2f, arrowCy)
        backArrowPath.lineTo(arrowCx + arrowW / 2f, arrowCy + arrowHalfH)
        canvas.drawPath(backArrowPath, arrowPaint)

        // Unread counter badge
        if (counterProgress > 0.01f) {
            if (iosCounterProgress > 0.01f) {
                val alpha = (255 * counterProgress * iosCounterProgress).toInt().coerceIn(0, 255)
                val badgeW = dpf2(28f)
                val badgeH = dpf2(20f)
                val badgeRight = leftPillRect.right - dpf2(9f)
                val badgeLeft = badgeRight - badgeW
                badgeRect.set(badgeLeft, arrowCy - badgeH / 2f, badgeRight, arrowCy + badgeH / 2f)

                badgeFillPaint.color = ColorUtils.setAlphaComponent(
                    if (isDark) 0xFFE5EAF0.toInt() else 0xFF1C242B.toInt(),
                    alpha
                )
                canvas.drawRoundRect(badgeRect, badgeH / 2f, badgeH / 2f, badgeFillPaint)

                badgeTextPaint.color = ColorUtils.setAlphaComponent(
                    if (isDark) 0xFF14181D.toInt() else 0xFFFFFFFF.toInt(),
                    alpha
                )
                val textY = badgeRect.centerY() - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f
                canvas.drawText("10", badgeRect.centerX(), textY, badgeTextPaint)
            }
            if (iosCounterProgress < 0.99f) {
                val alpha = (255 * counterProgress * (1f - iosCounterProgress)).toInt().coerceIn(0, 255)
                val badgeW = dpf2(24f)
                val badgeH = dpf2(18f)
                val cx = leftPillRect.left + pillH - dpf2(6f)
                val cy = leftPillRect.top + dpf2(8f)
                badgeRect.set(cx - badgeW / 2f, cy - badgeH / 2f, cx + badgeW / 2f, cy + badgeH / 2f)
                badgeFillPaint.color = ColorUtils.setAlphaComponent(Theme.getColor(Theme.key_chats_unreadCounter), alpha)
                canvas.drawRoundRect(badgeRect, badgeH / 2f, badgeH / 2f, badgeFillPaint)
                badgeTextPaint.color = ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), alpha)
                val textY = badgeRect.centerY() - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2f
                canvas.drawText("10", badgeRect.centerX(), textY, badgeTextPaint)
            }
        }

        // 2. Right Menu Pill
        val rightPillRight = cardRect.right - sidePad
        val rightPillLeft = rightPillRight - pillH
        rightPillRect.set(rightPillLeft, pillTop, rightPillRight, pillBottom)
        drawGlassPill(canvas, rightPillRect, pillR)
        dotPaint.color = iconColor
        val menuCx = rightPillRect.centerX()
        val menuCy = rightPillRect.centerY()
        canvas.drawCircle(menuCx, menuCy - dpf2(5f), dpf2(1.7f), dotPaint)
        canvas.drawCircle(menuCx, menuCy, dpf2(1.7f), dotPaint)
        canvas.drawCircle(menuCx, menuCy + dpf2(5f), dpf2(1.7f), dotPaint)

        // 3. Center Avatar + Name/Status Pill
        val gap = dpf2(10f)
        val fullAvailLeft = leftPillRect.right + gap
        val fullAvailRight = rightPillLeft - gap
        val fullW = (fullAvailRight - fullAvailLeft).coerceAtLeast(dpf2(110f))

        val statusLabel = LocaleController.getString(R.string.Online)
        val titleW = titleTextPaint.measureText(previewUserName)
        val statusW = statusTextPaint.measureText(statusLabel)
        val maxTextW = maxOf(titleW, statusW)
        val avatarPad = dpf2(3f)
        val avatarSize = pillH - avatarPad * 2f
        val adaptiveW = (avatarPad + avatarSize + dpf2(10f) + maxTextW + dpf2(16f)).coerceIn(dpf2(116f), fullW)
        val centerW = AndroidUtilities.lerp(fullW, adaptiveW, adaptiveProgress)
        val centerX = (fullAvailLeft + fullAvailRight) / 2f
        centerPillRect.set(centerX - centerW / 2f, pillTop, centerX + centerW / 2f, pillBottom)
        drawGlassPill(canvas, centerPillRect, pillR)

        avatarReceiver.setImageCoords(
            centerPillRect.left + avatarPad,
            pillTop + avatarPad,
            avatarSize,
            avatarSize
        )
        avatarReceiver.draw(canvas)

        titleTextPaint.color = iconColor
        statusTextPaint.color = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText)

        val textAreaLeft = centerPillRect.left + avatarPad + avatarSize + dpf2(9f)
        val textAreaRight = centerPillRect.right - dpf2(12f)
        val centeredTitleX = ((textAreaLeft + textAreaRight - titleW) / 2f).coerceAtLeast(textAreaLeft)
        val centeredStatusX = ((textAreaLeft + textAreaRight - statusW) / 2f).coerceAtLeast(textAreaLeft)

        val titleX = AndroidUtilities.lerp(textAreaLeft, centeredTitleX, centerTitleProgress)
        val statusX = AndroidUtilities.lerp(textAreaLeft, centeredStatusX, centerTitleProgress)

        canvas.drawText(previewUserName, titleX, centerPillRect.top + dpf2(20.5f), titleTextPaint)
        canvas.drawText(statusLabel, statusX, centerPillRect.top + dpf2(35.5f), statusTextPaint)

        canvas.restore()
    }

    private fun drawGlassPill(canvas: Canvas, rect: RectF, radius: Float) {
        canvas.drawRoundRect(rect, radius, radius, glassFillPaint)
        canvas.drawRoundRect(rect, radius, radius, glassStrokePaint)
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
