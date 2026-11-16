package com.teba.tapaline

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.DashPathEffect
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class BoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface Listener {
        fun onPointTapped(point: Int)
    }

    var listener: Listener? = null
    var inputEnabled: Boolean = true

    private var state: GameState = GameEngine.initialState()
    private val highlightedDestinations: MutableSet<Int> = mutableSetOf()
    var selectedPoint: Int = -1
        private set

    // Paints
    private val slatePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#24150D")
    }

    private val boardGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#E78A19")
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val boardLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#FFC75B")
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isDither = true
    }

    private val boardHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#FFF1C2")
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val pointRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#FFD16A")
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 2f
    }

    private val pointRingGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#E78A19")
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 4f
    }

    private val p1PiecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#087DE0")
        isDither = true
    }

    private val p1PieceGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#38C9FF")
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3f
    }

    private val p2PiecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FF6A0A")
        isDither = true
    }

    private val p2PieceGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#FFB13B")
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3f
    }

    private val pieceRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#FFF1C2")
        strokeCap = Paint.Cap.ROUND
    }

    private val pieceBackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#A84C0D")
    }

    private val centerHubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FFF1C2")
    }

    private val selectedGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#FBBF24") // gold
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 4f
    }

    private val destinationPulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#FBBF24")
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3f
    }

    private val winLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#22C55E")
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val winLineGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#22C55E")
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 8f
    }

    private val shakePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#EF4444")
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3f
    }

    // Animation state
    private data class PieceAnim(
        var scale: Float = 1f,
        var alpha: Float = 1f,
        var lift: Float = 0f,
        var bounce: Float = 0f
    )

    private val pieceAnims = Array(9) { PieceAnim() }
    private var winProgress: Float = 1f
    private var winPulse: Float = 1f
    private var shakeProgress: Float = 0f
    private var shakePoint: Int = -1

    private val runningAnimators = mutableListOf<ValueAnimator>()
    private var winAnimator: ValueAnimator? = null
    private var pulseAnimator: ValueAnimator? = null
    private var accessibilityFocusedPoint = -1
    private var hoveredPoint = -1
    private val accessibilityManager by lazy {
        context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
    }
    private val pointAccessibilityProvider = object : AccessibilityNodeProvider() {
        override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? {
            if (virtualViewId !in 0..8) return null
            return AccessibilityNodeInfo.obtain().apply {
                setSource(this@BoardView, virtualViewId)
                setParent(this@BoardView)
                packageName = context.packageName
                className = "android.widget.Button"
                contentDescription = getPointContentDescription(virtualViewId)
                isEnabled = inputEnabled && state.result is GameResult.Ongoing
                isFocusable = true
                isClickable = isEnabled
                isAccessibilityFocused = accessibilityFocusedPoint == virtualViewId
                addAction(AccessibilityNodeInfo.ACTION_CLICK)
                if (isAccessibilityFocused) addAction(AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS)
                else addAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
                setBoundsInParent(pointBounds(virtualViewId))
            }
        }

        override fun performAction(virtualViewId: Int, action: Int, arguments: android.os.Bundle?): Boolean {
            if (virtualViewId !in 0..8) return false
            return when (action) {
                AccessibilityNodeInfo.ACTION_CLICK -> {
                    if (!inputEnabled || state.result !is GameResult.Ongoing) return false
                    handleTap(virtualViewId)
                    sendVirtualAccessibilityEvent(virtualViewId, AccessibilityEvent.TYPE_VIEW_CLICKED)
                    true
                }
                AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS -> {
                    accessibilityFocusedPoint = virtualViewId
                    sendVirtualAccessibilityEvent(virtualViewId, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED)
                    true
                }
                AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS -> {
                    if (accessibilityFocusedPoint == virtualViewId) {
                        accessibilityFocusedPoint = -1
                        sendVirtualAccessibilityEvent(virtualViewId, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED)
                    }
                    true
                }
                else -> false
            }
        }
    }

    // Geometry
    private var pointCenters: Array<Pair<Float, Float>> = Array(9) { Pair(0f, 0f) }
    private var boardRect: RectF = RectF()
    private var pointRadius: Float = 0f
    private var pieceRadius: Float = 0f
    private var ringRadius: Float = 0f
    private var grainDots = FloatArray(0)
    private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#4A2916")
    }
    private val woodGrainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#70421E")
        alpha = 55
        strokeWidth = 1.2f
        strokeCap = Paint.Cap.ROUND
    }
    private val woodGrainPath = Path()

    // Touch target expansion
    private val touchSlop: Float = 48f // min 48dp

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val density = resources.displayMetrics.density
        val maxWidth = (1440 * density).toInt()
        val maxHeight = (900 * density).toInt()
        val width = measuredLimit(widthMeasureSpec, maxWidth)
        val height = measuredLimit(heightMeasureSpec, maxHeight)
        if (width > height * 1.15f) {
            setMeasuredDimension(width, height)
        } else {
            val size = min(width, height)
            setMeasuredDimension(size, size)
        }
    }

    private fun measuredLimit(spec: Int, maximum: Int): Int = when (MeasureSpec.getMode(spec)) {
        MeasureSpec.UNSPECIFIED -> maximum
        else -> min(MeasureSpec.getSize(spec), maximum)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        calculateGeometry()
        buildGrainDots(w, h)
    }

    private fun calculateGeometry() {
        val padX = width * 0.04f
        val density = resources.displayMetrics.density
        val padY = max(height * 0.08f, 24f * density)
        val bottomPad = max(height * 0.06f, 18f * density)
        boardRect.set(padX, padY, width - padX, height - bottomPad)

        val cellWidth = boardRect.width() / 3f
        val cellHeight = boardRect.height() / 3f
        val cellSize = min(cellWidth, cellHeight)
        pointRadius = cellSize * 0.025f
        pieceRadius = cellSize * 0.165f
        ringRadius = pieceRadius * 1.4f

        // Point positions (0-8 left to right, top to bottom)
        for (i in 0..8) {
            val row = i / 3
            val col = i % 3
            val cx = boardRect.left + col * cellWidth + cellWidth / 2f
            val cy = boardRect.top + row * cellHeight + cellHeight / 2f
            pointCenters[i] = Pair(cx, cy)
        }
    }

    fun setState(newState: GameState, animate: Boolean = false, placed: Int? = null, movedFrom: Int? = null, movedTo: Int? = null, win: Boolean = false) {
        state = newState
        if (animate) {
            placed?.let { animatePlacement(it) }
            movedFrom?.let { from ->
                movedTo?.let { to -> animateMove(from, to) }
            }
            if (win) animateWin()
        } else {
            placed?.let { pieceAnims[it] = PieceAnim(1f, 1f, 0f, 0f) }
            movedFrom?.let { pieceAnims[it] = PieceAnim(1f, 1f, 0f, 0f) }
            movedTo?.let { pieceAnims[it] = PieceAnim(1f, 1f, 0f, 0f) }
            if (!win) {
                winProgress = 1f
                winPulse = 1f
            }
        }
        updateHighlightedDestinations()
        invalidate()
        sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
    }

    fun setSelectedPoint(point: Int) {
        selectedPoint = point
        updateHighlightedDestinations()
        invalidate()
        sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
    }

    fun clearSelection() {
        selectedPoint = -1
        highlightedDestinations.clear()
        invalidate()
        sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
    }

    private fun updateHighlightedDestinations() {
        highlightedDestinations.clear()
        if (selectedPoint >= 0 && state.phase == GamePhase.Movement && state.result is GameResult.Ongoing) {
            val myPieces = when (state.currentPlayer) {
                Player.ONE -> state.playerOnePieces
                Player.TWO -> state.playerTwoPieces
            }
            if (selectedPoint in myPieces) {
                val occupied = (state.playerOnePieces + state.playerTwoPieces).toSet()
                for (to in GameEngine.getNeighbours(selectedPoint)) {
                    if (to !in occupied) {
                        highlightedDestinations.add(to)
                    }
                }
            }
        }
    }

    private fun animatePlacement(point: Int) {
        val anim = pieceAnims[point]
        anim.scale = 0.3f
        anim.alpha = 0f
        anim.lift = 0f
        val va = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 200
            interpolator = OvershootInterpolator(1.2f)
            addUpdateListener {
                val v = it.animatedValue as Float
                anim.scale = 0.3f + 0.7f * v
                anim.alpha = v
                invalidate()
            }
            onEndRemove()
        }
        runningAnimators.add(va)
        va.start()
    }

    private fun animateMove(from: Int, to: Int) {
        // Lift animation on from, then settle on to
        val fromAnim = pieceAnims[from]
        val toAnim = pieceAnims[to]

        val liftAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 150
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val v = it.animatedValue as Float
                fromAnim.lift = 8f * v
                fromAnim.alpha = 1f - v * 0.5f
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    fromAnim.lift = 0f
                    fromAnim.alpha = 1f
                    fromAnim.scale = 1f
                    // Now animate to point
                    toAnim.scale = 0.8f
                    val settle = ValueAnimator.ofFloat(0f, 1f).apply {
                        duration = 180
                        interpolator = OvershootInterpolator(1.3f)
                        addUpdateListener {
                            val v2 = it.animatedValue as Float
                            toAnim.scale = 0.8f + 0.2f * v2
                            invalidate()
                        }
                        onEndRemove()
                    }
                    runningAnimators.add(settle)
                    settle.start()
                }
            })
            onEndRemove()
        }
        runningAnimators.add(liftAnim)
        liftAnim.start()
    }

    private fun animateWin() {
        winProgress = 0f
        winPulse = 1f
        winAnimator?.cancel()
        pulseAnimator?.cancel()

        val wa = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 300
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
            startDelay = 150
            duration = 500
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener {
                val v = it.animatedValue as Float
                winPulse = 1f + 0.15f * sin(v * 2f * PI.toFloat())
                invalidate()
            }
            onEndRemove()
        }
        pulseAnimator = pa
        runningAnimators.add(pa)
        pa.start()

        // Bounce the winning pieces
        val winLine = (state.result as? GameResult.Won)?.line
        winLine?.forEach { point ->
            val anim = pieceAnims[point]
            val bounceAnim = ValueAnimator.ofFloat(0f, 1f).apply {
                startDelay = 100
                duration = 400
                repeatCount = 2
                repeatMode = ValueAnimator.REVERSE
                interpolator = DecelerateInterpolator()
                addUpdateListener {
                    anim.bounce = (it.animatedValue as Float) * 12f
                    invalidate()
                }
                onEndRemove()
            }
            runningAnimators.add(bounceAnim)
            bounceAnim.start()
        }
    }

    fun animateShake(point: Int) {
        shakePoint = point
        shakeProgress = 0f
        val sa = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 300
            addUpdateListener {
                shakeProgress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    shakePoint = -1
                    shakeProgress = 0f
                    invalidate()
                }
            })
            onEndRemove()
        }
        runningAnimators.add(sa)
        sa.start()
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

    fun clearTransientAnimations() {
        runningAnimators.forEach { it.cancel() }
        runningAnimators.clear()
        winAnimator?.cancel()
        pulseAnimator?.cancel()
        for (i in 0..8) pieceAnims[i] = PieceAnim()
        winProgress = 1f
        winPulse = 1f
        shakeProgress = 0f
        shakePoint = -1
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Draw slate background with subtle grain
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), slatePaint)
        drawGrain(canvas)

        // Draw board lines (chalk style)
        drawBoardLines(canvas)

        // Draw point rings
        drawPointRings(canvas)

        // Draw pieces
        drawPieces(canvas)

        // Draw win line
        drawWinLine(canvas)

        // Draw shake feedback
        if (shakePoint >= 0 && shakeProgress > 0) {
            drawShake(canvas)
        }
    }

    private fun buildGrainDots(width: Int, height: Int) {
        val points = ArrayList<Float>()
        for (y in 0 until height step 7) {
            for (x in 0 until width step 7) {
                val hash = ((x * 73856093) xor (y * 19349663)) and 0xFF
                if (hash < 12) {
                    points.add(x.toFloat())
                    points.add(y.toFloat())
                }
            }
        }
        grainDots = points.toFloatArray()
    }

    private fun drawGrain(canvas: Canvas) {
        val spacing = 24f * resources.displayMetrics.density
        var y = spacing * 0.5f
        var row = 0
        while (y < height) {
            val bend = spacing * (0.12f + (row % 4) * 0.035f)
            woodGrainPath.reset()
            woodGrainPath.moveTo(0f, y)
            woodGrainPath.cubicTo(width * 0.28f, y + bend, width * 0.68f, y - bend, width.toFloat(), y + bend * 0.25f)
            canvas.drawPath(woodGrainPath, woodGrainPaint)
            y += spacing
            row++
        }
        for (index in grainDots.indices step 2) {
            canvas.drawCircle(grainDots[index], grainDots[index + 1], 0.6f, grainPaint)
        }
    }

    private fun drawBoardLines(canvas: Canvas) {
        val stroke = min(boardRect.width(), boardRect.height()) * 0.014f
        boardGlowPaint.strokeWidth = stroke * 2.3f
        boardGlowPaint.alpha = 105
        boardLinePaint.strokeWidth = stroke
        boardLinePaint.alpha = 255
        boardHighlightPaint.strokeWidth = stroke * 0.34f
        boardHighlightPaint.alpha = 210
        GameEngine.getConnections().forEach { (from, to) ->
            val (x1, y1) = pointCenters[from]
            val (x2, y2) = pointCenters[to]
            canvas.drawLine(x1, y1, x2, y2, boardGlowPaint)
            canvas.drawLine(x1, y1, x2, y2, boardLinePaint)
            canvas.drawLine(x1, y1, x2, y2, boardHighlightPaint)
        }
    }

    private fun drawPointRings(canvas: Canvas) {
        if (highlightedDestinations.isNotEmpty()) postInvalidateDelayed(32L)
        for (i in 0..8) {
            val (cx, cy) = pointCenters[i]
            val owner = state.board[i]

            val nodeRadius = pieceRadius * 1.28f
            pointRingGlowPaint.alpha = if (owner != null) 175 else 115
            pointRingGlowPaint.strokeWidth = ringRadius * 0.23f
            canvas.drawCircle(cx, cy, nodeRadius, pointRingGlowPaint)
            pointRingPaint.alpha = if (owner != null) 255 else 225
            pointRingPaint.strokeWidth = ringRadius * 0.11f
            canvas.drawCircle(cx, cy, nodeRadius, pointRingPaint)
            pointRingPaint.alpha = 175
            pointRingPaint.strokeWidth = ringRadius * 0.045f
            canvas.drawCircle(cx, cy, nodeRadius * 0.82f, pointRingPaint)

            if (i == 4) {
                pointRingGlowPaint.alpha = 190
                pointRingGlowPaint.strokeWidth = ringRadius * 0.19f
                canvas.drawCircle(cx, cy, pieceRadius * 0.68f, pointRingGlowPaint)
                pointRingPaint.alpha = 255
                pointRingPaint.strokeWidth = ringRadius * 0.12f
                canvas.drawCircle(cx, cy, pieceRadius * 0.68f, pointRingPaint)
                canvas.drawCircle(cx, cy, pieceRadius * 0.2f, slatePaint)
                canvas.drawCircle(cx, cy, pieceRadius * 0.13f, centerHubPaint)
            }

            // Highlighted destination pulse
            if (i in highlightedDestinations) {
                val pulse = (System.currentTimeMillis() % 1000) / 1000f
                val pulseRadius = ringRadius * (1f + 0.3f * (1f - cos(pulse * 2f * PI.toFloat())))
                destinationPulsePaint.alpha = (255 * (1f - pulse) * 0.8f).toInt()
                destinationPulsePaint.strokeWidth = ringRadius * 0.12f
                canvas.drawCircle(cx, cy, pulseRadius, destinationPulsePaint)
            }

            // Selected point glow
            if (i == selectedPoint) {
                selectedGlowPaint.alpha = 200
                selectedGlowPaint.strokeWidth = ringRadius * 0.2f
                canvas.drawCircle(cx, cy, ringRadius * 1.3f, selectedGlowPaint)
            }
        }
    }

    private fun drawPieces(canvas: Canvas) {
        val winLine = (state.result as? GameResult.Won)?.line

        for (i in 0..8) {
            val owner = state.board[i] ?: continue
            val (cx, cy) = pointCenters[i]
            val anim = pieceAnims[i]
            val inWin = winLine?.contains(i) == true

            val (piecePaint, glowPaint) = when (owner) {
                Player.ONE -> p1PiecePaint to p1PieceGlowPaint
                Player.TWO -> p2PiecePaint to p2PieceGlowPaint
            }

            val baseAlpha = if (inWin && winProgress >= 1f) 1f else anim.alpha
            val effectiveScale = anim.scale * (if (inWin) winPulse else 1f)
            val effectiveRadius = pieceRadius * effectiveScale
            val liftOffset = anim.lift
            val bounceOffset = anim.bounce

            // Draw piece shadow when lifted
            if (liftOffset > 0) {
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.BLACK
                    alpha = (80 * (1f - liftOffset / 8f)).toInt()
                }
                canvas.drawCircle(cx, cy + liftOffset * 0.5f, effectiveRadius * 1.1f, shadowPaint)
            }

            // Draw matching colored circular pieces with a bright metallic rim.
            piecePaint.alpha = (255 * baseAlpha).toInt().coerceIn(0, 255)
            glowPaint.alpha = (200 * baseAlpha).toInt().coerceIn(0, 255)
            pieceRimPaint.alpha = (230 * baseAlpha).toInt().coerceIn(0, 255)
            pieceRimPaint.strokeWidth = effectiveRadius * 0.09f

            val selectedLift = if (i == selectedPoint) 5f * resources.displayMetrics.density else 0f
            val drawY = cy - liftOffset - bounceOffset - selectedLift

            pieceBackPaint.alpha = (210 * baseAlpha).toInt().coerceIn(0, 255)
            canvas.drawCircle(cx, drawY, effectiveRadius * 1.11f, pieceBackPaint)
            canvas.drawCircle(cx, drawY, effectiveRadius, piecePaint)
            canvas.drawCircle(cx, drawY, effectiveRadius * 0.93f, pieceRimPaint)
            if (inWin || i == selectedPoint) {
                glowPaint.strokeWidth = effectiveRadius * 0.12f
                canvas.drawCircle(cx, drawY, effectiveRadius * 1.05f, glowPaint)
            }
        }
    }

    private fun drawWinLine(canvas: Canvas) {
        val winLine = (state.result as? GameResult.Won)?.line ?: return
        if (winLine.size != 3) return

        val (x0, y0) = pointCenters[winLine[0]]
        val (x2, y2) = pointCenters[winLine[2]]

        val ex = x0 + (x2 - x0) * winProgress
        val ey = y0 + (y2 - y0) * winProgress

        // Glow line
        winLineGlowPaint.strokeWidth = pieceRadius * 1.2f
        winLineGlowPaint.alpha = (180 * winProgress).toInt()
        canvas.drawLine(x0, y0, ex, ey, winLineGlowPaint)

        // Core line
        winLinePaint.strokeWidth = pieceRadius * 0.5f
        winLinePaint.alpha = 255
        canvas.drawLine(x0, y0, ex, ey, winLinePaint)

        // Chalk texture on win line
        if (winProgress >= 1f) {
            val chalkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.parseColor("#EDE6D6")
                strokeCap = Paint.Cap.ROUND
                strokeWidth = pieceRadius * 0.15f
                alpha = 120
                pathEffect = android.graphics.DashPathEffect(floatArrayOf(pieceRadius * 0.1f, pieceRadius * 0.08f), 0f)
            }
            canvas.drawLine(x0, y0, ex, ey, chalkPaint)
        }
    }

    private fun drawShake(canvas: Canvas) {
        val (cx, cy) = pointCenters[shakePoint]
        val shakeIntensity = 8f * sin(shakeProgress * 20f * PI.toFloat()) * (1f - shakeProgress)
        val offsetX = shakeIntensity
        shakePaint.alpha = (255 * (1f - shakeProgress)).toInt()
        shakePaint.strokeWidth = ringRadius * 0.2f
        canvas.drawCircle(cx + offsetX, cy, ringRadius * 1.2f, shakePaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!inputEnabled) return super.onTouchEvent(event)
        if (state.result !is GameResult.Ongoing) return super.onTouchEvent(event)

        if (event.action == MotionEvent.ACTION_UP) {
            val x = event.x
            val y = event.y

            // Find closest point within touch slop
            val closestPoint = findTouchedPoint(x, y)

            if (closestPoint >= 0) {
                performClick()
                handleTap(closestPoint)
                return true
            }
        }
        if (event.action == MotionEvent.ACTION_DOWN) return true
        return super.onTouchEvent(event)
    }

    private fun handleTap(point: Int) {
        listener?.onPointTapped(point)
    }

    private fun findTouchedPoint(x: Float, y: Float): Int {
        var closestPoint = -1
        var closestDist = touchSlop * resources.displayMetrics.density
        for (point in 0..8) {
            val (cx, cy) = pointCenters[point]
            val dx = x - cx
            val dy = y - cy
            val dist = sqrt(dx * dx + dy * dy)
            if (dist < closestDist) {
                closestDist = dist
                closestPoint = point
            }
        }
        return closestPoint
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

    // Accessibility
    override fun onInitializeAccessibilityNodeInfo(info: android.view.accessibility.AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.setContentDescription(buildContentDescription())
        info.className = "android.view.ViewGroup"
        for (point in 0..8) info.addChild(this, point)
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = pointAccessibilityProvider

    override fun dispatchHoverEvent(event: MotionEvent): Boolean {
        if (!accessibilityManager.isEnabled || !accessibilityManager.isTouchExplorationEnabled) {
            return super.dispatchHoverEvent(event)
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                val nextPoint = findTouchedPoint(event.x, event.y)
                if (nextPoint != hoveredPoint) {
                    if (hoveredPoint >= 0) sendVirtualAccessibilityEvent(hoveredPoint, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT)
                    hoveredPoint = nextPoint
                    if (hoveredPoint >= 0) sendVirtualAccessibilityEvent(hoveredPoint, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER)
                }
                return true
            }
            MotionEvent.ACTION_HOVER_EXIT -> {
                if (hoveredPoint >= 0) sendVirtualAccessibilityEvent(hoveredPoint, AccessibilityEvent.TYPE_VIEW_HOVER_EXIT)
                hoveredPoint = -1
                return true
            }
        }
        return super.dispatchHoverEvent(event)
    }

    private fun pointBounds(point: Int): Rect {
        val (cx, cy) = pointCenters[point]
        val half = (48f * resources.displayMetrics.density) / 2f
        return Rect((cx - half).toInt(), (cy - half).toInt(), (cx + half).toInt(), (cy + half).toInt())
    }

    private fun sendVirtualAccessibilityEvent(point: Int, eventType: Int) {
        val event = AccessibilityEvent.obtain(eventType)
        event.packageName = context.packageName
        event.className = "android.widget.Button"
        event.contentDescription = getPointContentDescription(point)
        event.setSource(this, point)
        parent?.requestSendAccessibilityEvent(this, event)
    }

    private fun buildContentDescription(): String {
        val parts = mutableListOf<String>()
        parts.add(resources.getString(R.string.board_cd_prefix))

        val p1Points = state.playerOnePieces.joinToString(", ") { resources.getString(R.string.board_cd_point, it) }
        val p2Points = state.playerTwoPieces.joinToString(", ") { resources.getString(R.string.board_cd_point, it) }

        parts.add(resources.getString(R.string.board_cd_p1_at, if (p1Points.isEmpty()) resources.getString(R.string.board_cd_none) else p1Points))
        parts.add(resources.getString(R.string.board_cd_p2_at, if (p2Points.isEmpty()) resources.getString(R.string.board_cd_none) else p2Points))

        val turnDesc = when {
            state.result !is GameResult.Ongoing -> ""
            state.currentPlayer == Player.ONE -> resources.getString(R.string.board_cd_turn_p1)
            else -> resources.getString(R.string.board_cd_turn_p2)
        }
        parts.add(turnDesc)

        return parts.joinToString("; ")
    }

    // For accessibility on individual points
    fun getPointContentDescription(point: Int): String {
        val owner = state.board[point]
        val base = resources.getString(R.string.board_cd_point, point)
        return when (owner) {
            Player.ONE -> if (state.phase == GamePhase.Movement && state.result is GameResult.Ongoing && state.currentPlayer == Player.ONE) {
                "$base, ${resources.getString(R.string.board_cd_occupied_by_p1)}, ${resources.getString(R.string.board_cd_select_piece)}"
            } else {
                "$base, ${resources.getString(R.string.board_cd_occupied_by_p1)}"
            }
            Player.TWO -> if (state.phase == GamePhase.Movement && state.result is GameResult.Ongoing && state.currentPlayer == Player.TWO) {
                "$base, ${resources.getString(R.string.board_cd_occupied_by_p2)}, ${resources.getString(R.string.board_cd_select_piece)}"
            } else {
                "$base, ${resources.getString(R.string.board_cd_occupied_by_p2)}"
            }
            null -> {
                var desc = if (state.phase == GamePhase.Placement && state.result is GameResult.Ongoing) {
                    "$base, ${resources.getString(R.string.board_cd_place)}"
                } else {
                    "$base, ${resources.getString(R.string.board_cd_empty)}"
                }
                if (state.phase == GamePhase.Movement && state.result is GameResult.Ongoing) {
                    if (point in highlightedDestinations) {
                        desc += ", ${resources.getString(R.string.board_cd_tappable)}"
                    }
                }
                desc
            }
        }
    }
}
