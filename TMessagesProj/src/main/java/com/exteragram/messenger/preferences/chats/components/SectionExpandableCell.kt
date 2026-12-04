package com.exteragram.messenger.preferences.chats.components

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.Nullable
import com.exteragram.messenger.preferences.components.CustomPreferenceCell
import org.telegram.messenger.AndroidUtilities.dp
import org.telegram.messenger.LocaleController
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Components.CubicBezierInterpolator
import org.telegram.ui.Components.LayoutHelper

@SuppressLint("ViewConstructor")
class SectionExpandableCell(
    context: Context,
    private var titleText: CharSequence,
    expanded: Boolean = true
) : FrameLayout(context), CustomPreferenceCell {

    private val titleView: TextView
    private val slidersIconView: View
    private val chevronView: View
    private var expandProgress: Float = if (expanded) 1f else 0f
    private var isExpandedState: Boolean = expanded
    private var needDivider: Boolean = false
    private var animator: ValueAnimator? = null

    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = dp(1.75f).toFloat()
    }
    private val chevronPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = dp(1.75f).toFloat()
    }
    private val chevronPath = Path()

    init {
        setWillNotDraw(false)
        setBackground(Theme.getSelectorDrawable(false))

        slidersIconView = object : View(context) {
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val color = Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon)
                iconPaint.color = color
                val cx = width / 2f
                val cy = height / 2f
                val halfW = dp(9f).toFloat()
                val dy = dp(4f).toFloat()
                val r = dp(2.3f).toFloat()

                val topY = cy - dy
                val topKnobX = cx - dp(2.5f)
                canvas.drawLine(cx - halfW, topY, topKnobX - r, topY, iconPaint)
                canvas.drawLine(topKnobX + r, topY, cx + halfW, topY, iconPaint)
                canvas.drawCircle(topKnobX, topY, r, iconPaint)

                val botY = cy + dy
                val botKnobX = cx + dp(2.5f)
                canvas.drawLine(cx - halfW, botY, botKnobX - r, botY, iconPaint)
                canvas.drawLine(botKnobX + r, botY, cx + halfW, botY, iconPaint)
                canvas.drawCircle(botKnobX, botY, r, iconPaint)
            }
        }
        addView(
            slidersIconView,
            LayoutHelper.createFrame(
                24, 24f,
                (if (LocaleController.isRTL) Gravity.RIGHT else Gravity.LEFT) or Gravity.CENTER_VERTICAL,
                20f, 0f, 20f, 0f
            )
        )

        titleView = TextView(context).apply {
            setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText))
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f)
            setLines(1)
            setMaxLines(1)
            setSingleLine(true)
            gravity = (if (LocaleController.isRTL) Gravity.RIGHT else Gravity.LEFT) or Gravity.CENTER_VERTICAL
            text = titleText
        }
        addView(
            titleView,
            LayoutHelper.createFrame(
                LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT.toFloat(),
                (if (LocaleController.isRTL) Gravity.RIGHT else Gravity.LEFT) or Gravity.CENTER_VERTICAL,
                if (LocaleController.isRTL) 48f else 64f, 0f,
                if (LocaleController.isRTL) 64f else 48f, 0f
            )
        )

        chevronView = object : View(context) {
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                chevronPaint.color = Theme.getColor(Theme.key_windowBackgroundWhiteGrayIcon)
                val cx = width / 2f
                val cy = height / 2f
                val halfW = dp(4.5f).toFloat()
                val halfH = dp(2.4f).toFloat()

                canvas.save()
                canvas.rotate(180f * expandProgress, cx, cy)
                chevronPath.reset()
                chevronPath.moveTo(cx - halfW, cy - halfH)
                chevronPath.lineTo(cx, cy + halfH)
                chevronPath.lineTo(cx + halfW, cy - halfH)
                canvas.drawPath(chevronPath, chevronPaint)
                canvas.restore()
            }
        }
        addView(
            chevronView,
            LayoutHelper.createFrame(
                24, 24f,
                (if (LocaleController.isRTL) Gravity.LEFT else Gravity.RIGHT) or Gravity.CENTER_VERTICAL,
                16f, 0f, 16f, 0f
            )
        )
    }

    fun setState(title: CharSequence, expanded: Boolean, divider: Boolean, animated: Boolean) {
        titleText = title
        titleView.text = title
        needDivider = divider
        if (isExpandedState != expanded) {
            isExpandedState = expanded
            animator?.cancel()
            val target = if (expanded) 1f else 0f
            if (animated) {
                animator = ValueAnimator.ofFloat(expandProgress, target).apply {
                    duration = 220
                    interpolator = CubicBezierInterpolator.EASE_OUT_QUINT
                    addUpdateListener {
                        expandProgress = it.animatedValue as Float
                        chevronView.invalidate()
                    }
                    start()
                }
            } else {
                expandProgress = target
                chevronView.invalidate()
            }
        }
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(dp(50f), MeasureSpec.EXACTLY)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (needDivider) {
            val left = if (LocaleController.isRTL) 0f else dp(64f).toFloat()
            val right = if (LocaleController.isRTL) (measuredWidth - dp(64f)).toFloat() else measuredWidth.toFloat()
            canvas.drawLine(left, (measuredHeight - 1).toFloat(), right, (measuredHeight - 1).toFloat(), Theme.dividerPaint)
        }
    }

    override fun isSameCell(@Nullable other: Any?): Boolean = this === other
}
