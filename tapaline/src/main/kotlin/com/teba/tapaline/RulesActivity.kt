package com.teba.tapaline

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.min
import kotlin.math.sqrt

class RulesActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scrollView = ScrollView(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padding = dp(24)
            setPadding(padding, padding, padding, padding)
        }
        scrollView.addView(container)
        if (Build.VERSION.SDK_INT >= 35) {
            scrollView.setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }

        // Title
        container.addView(createHeading(R.string.rules_title))

        // Board illustration
        container.addView(BoardIllustrationView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(300)
            )
            setBackgroundColor(Color.parseColor("#1D1A15"))
        })

        // Rules sections
        addSection(container, R.string.rules_board_heading, R.string.rules_board_body)
        addSection(container, R.string.rules_moves_heading, R.string.rules_moves_body)
        addSection(container, R.string.rules_win_heading, R.string.rules_win_body)
        addSection(container, R.string.rules_phases_heading, R.string.rules_phases_body)
        addSection(container, R.string.rules_win_heading2, R.string.rules_win_body2)
        addSection(container, R.string.rules_cpu_heading, R.string.rules_cpu_body)

        setContentView(scrollView)
    }

    private fun createHeading(resId: Int): TextView {
        return TextView(this).apply {
            text = getString(resId)
            textSize = 22f
            setTextColor(resources.getColor(R.color.text_primary, theme))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, dp(24), 0, dp(12))
        }
    }

    private fun addSection(container: LinearLayout, headingRes: Int, bodyRes: Int) {
        container.addView(createHeading(headingRes))
        container.addView(TextView(this).apply {
            text = getString(bodyRes)
            textSize = 16f
            setTextColor(resources.getColor(R.color.text_secondary, theme))
            setLineSpacing(0f, 1.4f)
            setPadding(0, 0, 0, dp(16))
        })
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

class BoardIllustrationView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#EDE6D6")
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 2f
        isDither = true
    }

    private val pointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#EDE6D6")
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 2f
    }

    private val winLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#22C55E")
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 3f
    }

    private val moveArrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#FBBF24")
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 2f
    }

    private val p1PiecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#0D9488")
    }

    private val p2PiecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#EA580C")
    }

    private val pointCenters = Array(9) { Pair(0f, 0f) }
    private var cellSize: Float = 0f
    private var pad: Float = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        pad = 20f * resources.displayMetrics.density
        val boardWidth = w.toFloat() - 2 * pad
        val boardHeight = h.toFloat() - 2 * pad
        val cellWidth = boardWidth / 3f
        val cellHeight = boardHeight / 3f
        cellSize = min(cellWidth, cellHeight)

        for (i in 0..8) {
            val row = i / 3
            val col = i % 3
            val cx = pad + col * cellWidth + cellWidth / 2f
            val cy = pad + row * cellHeight + cellHeight / 2f
            pointCenters[i] = Pair(cx, cy)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        GameEngine.getConnections().forEach { (from, to) ->
            val (x1, y1) = pointCenters[from]
            val (x2, y2) = pointCenters[to]
            canvas.drawLine(x1, y1, x2, y2, linePaint)
        }

        // Draw point rings
        val ringRadius = cellSize * 0.12f
        for (i in 0..8) {
            val (cx, cy) = pointCenters[i]
            canvas.drawCircle(cx, cy, ringRadius, pointPaint)
        }

        // Draw winning lines (all 8) very faintly
        val faintWinPaint = Paint(winLinePaint).apply { alpha = 40 }
        for (line in GameEngine.getWinLines()) {
            val (x0, y0) = pointCenters[line[0]]
            val (x2, y2) = pointCenters[line[2]]
            canvas.drawLine(x0, y0, x2, y2, faintWinPaint)
        }

        // Show the opening positions on opposite short edges.
        p1PiecePaint.alpha = 200
        val pieceRadius = cellSize * 0.08f
        canvas.drawCircle(pointCenters[0].first, pointCenters[0].second, pieceRadius, p1PiecePaint)
        canvas.drawCircle(pointCenters[3].first, pointCenters[3].second, pieceRadius, p1PiecePaint)
        canvas.drawCircle(pointCenters[6].first, pointCenters[6].second, pieceRadius, p1PiecePaint)

        // Player 2 starts on the opposite short edge.
        p2PiecePaint.alpha = 200
        drawDiamond(canvas, pointCenters[2].first, pointCenters[2].second, pieceRadius, p2PiecePaint)
        drawDiamond(canvas, pointCenters[5].first, pointCenters[5].second, pieceRadius, p2PiecePaint)
        drawDiamond(canvas, pointCenters[8].first, pointCenters[8].second, pieceRadius, p2PiecePaint)

        // Show Player 1 moving one step inward from the starting edge.
        moveArrowPaint.alpha = 180
        val sampleMoves = listOf(0 to 1, 0 to 4, 3 to 4, 6 to 4, 6 to 7)
        for ((from, to) in sampleMoves) {
            val start = pointCenters[from]
            val target = pointCenters[to]
            val dx = target.first - start.first
            val dy = target.second - start.second
            val dist = sqrt((dx * dx + dy * dy).toDouble()).toFloat()
            val ux = dx / dist
            val uy = dy / dist
            val startX = start.first + ux * ringRadius * 1.5f
            val startY = start.second + uy * ringRadius * 1.5f
            val endX = target.first - ux * ringRadius * 1.5f
            val endY = target.second - uy * ringRadius * 1.5f
            canvas.drawLine(startX, startY, endX, endY, moveArrowPaint)
            // Arrowhead
            val arrowSize = 8f * resources.displayMetrics.density
            val arrowX = endX - ux * arrowSize
            val arrowY = endY - uy * arrowSize
            val perpX = -uy * arrowSize * 0.6f
            val perpY = ux * arrowSize * 0.6f
            val path = Path().apply {
                moveTo(endX, endY)
                lineTo(arrowX + perpX, arrowY + perpY)
                lineTo(arrowX - perpX, arrowY - perpY)
                close()
            }
            canvas.drawPath(path, moveArrowPaint.apply { style = Paint.Style.FILL })
        }
    }

    private fun drawDiamond(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx, cy - radius)
            lineTo(cx + radius, cy)
            lineTo(cx, cy + radius)
            lineTo(cx - radius, cy)
            close()
        }
        canvas.drawPath(path, paint)
    }
}
