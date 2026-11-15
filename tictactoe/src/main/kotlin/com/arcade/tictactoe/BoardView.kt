package com.arcade.tictactoe

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.min

class BoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface Listener {
        fun onCellTapped(cell: Int)
    }

    var listener: Listener? = null
    var inputEnabled: Boolean = true

    private var state: GameState = GameRules.initialState(Player.X)

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF2B4C73.toInt()
        strokeCap = Paint.Cap.ROUND
    }
    private val xPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF14B8A6.toInt()
        strokeCap = Paint.Cap.ROUND
    }
    private val oPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFF59E0B.toInt()
        strokeCap = Paint.Cap.ROUND
    }
    private val winPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF22C55E.toInt()
        strokeCap = Paint.Cap.ROUND
    }
    private val dashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF9CA3AF.toInt()
    }

    private data class Anim(var scale: Float = 1f, var alpha: Float = 1f, var progress: Float = 1f)

    private val cellAnims = Array(9) { Anim() }
    private val vanishAnims = mutableMapOf<Int, Anim>()
    private var winProgress = 1f
    private var winPulse = 1f
    private var winAnimator: ValueAnimator? = null
    private var pulseAnimator: ValueAnimator? = null
    private val runningAnimators = mutableListOf<ValueAnimator>()

    fun setState(newState: GameState, animate: Boolean = false, placed: Int? = null, vanished: Int? = null, win: Boolean = false) {
        state = newState
        if (animate) {
            placed?.let { animatePlacement(it) }
            vanished?.let { animateVanish(it, newState.cells[it]) }
            if (win) animateWin()
        } else {
            placed?.let { cellAnims[it] = Anim(1f, 1f, 1f) }
            vanished?.let { vanishAnims.remove(it) }
            if (!win) {
                winProgress = 1f
                winPulse = 1f
            }
        }
        invalidate()
    }

    fun clearTransientAnimations() {
        runningAnimators.forEach { it.cancel() }
        runningAnimators.clear()
        winAnimator?.cancel()
        pulseAnimator?.cancel()
        vanishAnims.clear()
        for (i in 0..8) cellAnims[i] = Anim()
        winProgress = 1f
        winPulse = 1f
        invalidate()
    }

    private fun animatePlacement(cell: Int) {
        val anim = cellAnims[cell]
        anim.scale = 0.4f
        anim.alpha = 0f
        val va = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 180
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val v = it.animatedValue as Float
                anim.scale = 0.4f + 0.6f * v
                anim.alpha = v
                invalidate()
            }
            onEndRemove()
        }
        runningAnimators.add(va)
        va.start()
    }

    private fun animateVanish(cell: Int, previousOwner: Player?) {
        // previousOwner not needed; draw faded snapshot before it was removed would require extra state.
        // Cosmetic only: quick shrink/fade pulse on the cell area is handled by placement updates; vanishAnims used if needed.
        val anim = Anim(1f, 1f, 1f)
        vanishAnims[cell] = anim
        val va = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 180
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val v = it.animatedValue as Float
                anim.scale = 0.5f + 0.5f * v
                anim.alpha = v
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    vanishAnims.remove(cell)
                    invalidate()
                }
            })
            onEndRemove()
        }
        runningAnimators.add(va)
        va.start()
    }

    private fun animateWin() {
        winProgress = 0f
        winPulse = 1f
        winAnimator?.cancel()
        pulseAnimator?.cancel()
        val wa = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220
            addUpdateListener {
                winProgress = it.animatedValue as Float
                invalidate()
            }
            onEndRemove()
        }
        winAnimator = wa
        runningAnimators.add(wa)
        wa.start()
        val pa = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 120
            duration = 220
            addUpdateListener {
                val v = it.animatedValue as Float
                winPulse = 1f + 0.08f * kotlin.math.sin(v * Math.PI.toFloat())
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    winPulse = 1f
                    invalidate()
                }
            })
            onEndRemove()
        }
        pulseAnimator = pa
        runningAnimators.add(pa)
        pa.start()
    }

    private fun ValueAnimator.onEndRemove() {
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                runningAnimators.remove(this@onEndRemove)
            }
            override fun onAnimationCancel(animation: Animator) {
                runningAnimators.remove(this@onEndRemove)
            }
        })
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        val maxPx = (360 * resources.displayMetrics.density).toInt()
        val size = min(min(if (w == 0) maxPx else w, if (h == 0) maxPx else h), maxPx)
        val finalSize = if (size <= 0) maxPx else size
        setMeasuredDimension(finalSize, finalSize)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = width.toFloat()
        val pad = s * 0.06f
        val boardSize = s - 2 * pad
        val cell = boardSize / 3f
        val stroke = cell * 0.08f
        gridPaint.strokeWidth = stroke * 0.35f
        dashPaint.strokeWidth = stroke * 0.35f
        dashPaint.pathEffect = DashPathEffect(floatArrayOf(cell * 0.12f, cell * 0.08f), 0f)
        xPaint.strokeWidth = stroke
        oPaint.strokeWidth = stroke
        winPaint.strokeWidth = stroke * 1.15f

        // grid
        val gap = cell * 0.18f
        for (i in 1..2) {
            val x = pad + cell * i
            canvas.drawLine(x, pad + gap, x, pad + boardSize - gap, gridPaint)
            val y = pad + cell * i
            canvas.drawLine(pad + gap, y, pad + boardSize - gap, y, gridPaint)
        }

        val fadingX = GameRules.oldestMark(state, Player.X)
        val fadingO = GameRules.oldestMark(state, Player.O)
        val winLine = (state.result as? GameResult.Won)?.line

        // marks
        for (i in 0..8) {
            val owner = state.cells[i] ?: continue
            val row = i / 3
            val col = i % 3
            val cx = pad + col * cell + cell / 2f
            val cy = pad + row * cell + cell / 2f
            val isFading = (owner == Player.X && i == fadingX) || (owner == Player.O && i == fadingO)
            val inWin = winLine?.contains(i) == true
            val anim = cellAnims[i]
            val baseAlpha = if (isFading) 0.4f else 1f
            drawMark(canvas, owner, cx, cy, cell, baseAlpha * anim.alpha, anim.scale * if (inWin) winPulse else 1f, inWin && winProgress >= 1f)
            if (isFading) {
                val r = cell * 0.36f
                dashPaint.alpha = (255 * 0.5f).toInt()
                canvas.drawCircle(cx, cy, r, dashPaint)
            }
        }

        // vanishing cosmetic
        for ((_, a) in vanishAnims) {
            // nothing persistent to draw without owner; kept for timing/extensibility
        }

        // win line
        if (winLine != null && winLine.size == 3) {
            val c0 = cellCenter(winLine[0], pad, cell)
            val c2 = cellCenter(winLine[2], pad, cell)
            val ex = c0.first + (c2.first - c0.first) * winProgress
            val ey = c0.second + (c2.second - c0.second) * winProgress
            canvas.drawLine(c0.first, c0.second, ex, ey, winPaint)
        }
    }

    private fun drawMark(canvas: Canvas, player: Player, cx: Float, cy: Float, cell: Float, alphaF: Float, scale: Float, forceWin: Boolean) {
        val paint = when {
            forceWin -> winPaint
            player == Player.X -> xPaint
            else -> oPaint
        }
        val prev = paint.alpha
        paint.alpha = (255 * alphaF.coerceIn(0f, 1f)).toInt()
        val r = cell * 0.28f * scale
        if (player == Player.X) {
            canvas.drawLine(cx - r, cy - r, cx + r, cy + r, paint)
            canvas.drawLine(cx - r, cy + r, cx + r, cy - r, paint)
        } else {
            canvas.drawCircle(cx, cy, r, paint)
        }
        paint.alpha = prev
    }

    private fun cellCenter(index: Int, pad: Float, cell: Float): Pair<Float, Float> {
        val row = index / 3
        val col = index % 3
        return Pair(pad + col * cell + cell / 2f, pad + row * cell + cell / 2f)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!inputEnabled) return super.onTouchEvent(event)
        if (event.action == MotionEvent.ACTION_UP) {
            val s = width.toFloat()
            val pad = s * 0.06f
            val boardSize = s - 2 * pad
            val cell = boardSize / 3f
            val x = event.x - pad
            val y = event.y - pad
            if (x >= 0 && y >= 0 && x < boardSize && y < boardSize) {
                val col = (x / cell).toInt().coerceIn(0, 2)
                val row = (y / cell).toInt().coerceIn(0, 2)
                performClick()
                listener?.onCellTapped(row * 3 + col)
                return true
            }
        }
        if (event.action == MotionEvent.ACTION_DOWN) return true
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    fun hapticTap() {
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun hapticWin() {
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}
