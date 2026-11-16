package com.teba.tapaline

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.DashPathEffect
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
        color = Color.parseColor("#16130F")
    }

    private val boardLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#EDE6D6")
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isDither = true
    }

    private val pointRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#EDE6D6")
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 2f
    }

    private val pointRingGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#EDE6D6")
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 4f
    }

    private val p1PiecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#0D9488") // deep teal
        isDither = true
    }

    private val p1PieceGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#14B8A6") // teal glow
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3f
    }

    private val p2PiecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#EA580C") // ember orange
        isDither = true
    }

    private val p2PieceGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#F97316") // ember glow
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3f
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

    // Geometry
    private var pointCenters: Array<Pair<Float, Float>> = Array(9) { Pair(0f, 0f) }
    private var boardRect: RectF = RectF()
    private var pointRadius: Float = 0f
    private var pieceRadius: Float = 0f
    private var ringRadius: Float = 0f

    // Touch target expansion
    private val touchSlop: Float = 48f // min 48dp

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        val maxPx = (360 * resources.displayMetrics.density).toInt()
        val size = min(min(if (w == 0) maxPx else w, if (h == 0) maxPx else h), maxPx)
        val finalSize = if (size <= 0) maxPx else size
        setMeasuredDimension(finalSize, finalSize)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        calculateGeometry()
    }

    private fun calculateGeometry() {
        val s = width.toFloat()
        val pad = s * 0.08f
        val boardSize = s - 2 * pad
        boardRect.set(pad, pad, pad + boardSize, pad + boardSize)

        val cell = boardSize / 3f
        pointRadius = boardSize * 0.025f
        pieceRadius = boardSize * 0.055f
        ringRadius = pieceRadius * 1.4f

        // Point positions (0-8 left to right, top to bottom)
        for (i in 0..8) {
            val row = i / 3
            val col = i % 3
            val cx = pad + col * cell + cell / 2f
            val cy = pad + row * cell + cell / 2f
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
    }

    fun setSelectedPoint(point: Int) {
        selectedPoint = point
        updateHighlightedDestinations()
        invalidate()
    }

    fun clearSelection() {
        selectedPoint = -1
        highlightedDestinations.clear()
        invalidate()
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
        val s = width.toFloat()

        // Draw slate background with subtle grain
        canvas.drawRect(0f, 0f, s, s, slatePaint)
        drawGrain(canvas, s)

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

    private fun drawGrain(canvas: Canvas, size: Float) {
        // Subtle grain texture - draw a few thousand tiny dots
        val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#1D1A15")
        }
        // Deterministic pseudo-random based on position
        for (y in 0 until size.toInt() step 4) {
            for (x in 0 until size.toInt() step 4) {
                val hash = ((x * 73856093) xor (y * 19349663)) and 0xFF
                if (hash < 8) {
                    grainPaint.alpha = (hash * 4).coerceIn(0, 255)
                    canvas.drawCircle(x.toFloat(), y.toFloat(), 0.5f, grainPaint)
                }
            }
        }
    }

    private fun drawBoardLines(canvas: Canvas) {
        val pad = boardRect.left
        val boardSize = boardRect.width()
        val cell = boardSize / 3f
        val stroke = boardSize * 0.025f
        boardLinePaint.strokeWidth = stroke

        // Slightly uneven stroke for chalk effect
        val pathEffect = DashPathEffect(floatArrayOf(cell * 0.02f, cell * 0.01f), 0f)
        boardLinePaint.pathEffect = pathEffect

        val gap = cell * 0.12f

        // Grid lines
        for (i in 1..2) {
            val x = pad + cell * i
            canvas.drawLine(x, pad + gap, x, pad + boardSize - gap, boardLinePaint)
            val y = pad + cell * i
            canvas.drawLine(pad + gap, y, pad + boardSize - gap, y, boardLinePaint)
        }

        // Diagonals
        canvas.drawLine(pad + gap, pad + gap, pad + boardSize - gap, pad + boardSize - gap, boardLinePaint)
        canvas.drawLine(pad + boardSize - gap, pad + gap, pad + gap, pad + boardSize - gap, boardLinePaint)

        boardLinePaint.pathEffect = null
    }

    private fun drawPointRings(canvas: Canvas) {
        for (i in 0..8) {
            val (cx, cy) = pointCenters[i]
            val owner = state.board[i]

            // Base ring
            pointRingPaint.alpha = if (owner != null) 60 else 180
            pointRingPaint.strokeWidth = ringRadius * 0.15f
            canvas.drawCircle(cx, cy, ringRadius, pointRingPaint)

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

            // Draw piece (circle for Player 1, diamond for Player 2)
            piecePaint.alpha = (255 * baseAlpha).toInt().coerceIn(0, 255)
            glowPaint.alpha = (200 * baseAlpha).toInt().coerceIn(0, 255)

            val drawY = cy - liftOffset - bounceOffset

            when (owner) {
                Player.ONE -> {
                    // Circle (deep teal)
                    canvas.drawCircle(cx, drawY, effectiveRadius, piecePaint)
                    if (inWin || i == selectedPoint) {
                        canvas.drawCircle(cx, drawY, effectiveRadius * 1.05f, glowPaint)
                    }
                }
                Player.TWO -> {
                    // Diamond (ember orange)
                    val half = effectiveRadius
                    val path = Path().apply {
                        moveTo(cx, drawY - half)
                        lineTo(cx + half, drawY)
                        lineTo(cx, drawY + half)
                        lineTo(cx - half, drawY)
                        close()
                    }
                    canvas.drawPath(path, piecePaint)
                    if (inWin || i == selectedPoint) {
                        glowPaint.strokeWidth = effectiveRadius * 0.2f
                        canvas.drawPath(path, glowPaint)
                    }
                }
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
            var closestPoint = -1
            var closestDist = touchSlop * resources.displayMetrics.density

            for (i in 0..8) {
                val (cx, cy) = pointCenters[i]
                val dx = x - cx
                val dy = y - cy
                val dist = sqrt(dx * dx + dy * dy)
                if (dist < closestDist) {
                    closestDist = dist
                    closestPoint = i
                }
            }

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
            Player.ONE -> "$base, ${resources.getString(R.string.board_cd_occupied_by_p1)}"
            Player.TWO -> "$base, ${resources.getString(R.string.board_cd_occupied_by_p2)}"
            null -> {
                var desc = "$base, ${resources.getString(R.string.board_cd_empty)}"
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
