package com.arcade.guessnumber

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup

class FlowLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    override fun generateDefaultLayoutParams(): LayoutParams {
        return MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
    }

    override fun generateLayoutParams(attrs: AttributeSet): LayoutParams {
        return MarginLayoutParams(context, attrs)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxWidth = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        var currentX = 0
        var currentY = 0
        var rowHeight = 0
        var maxLineWidth = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            measureChild(child, widthMeasureSpec, heightMeasureSpec)
            val lp = child.layoutParams as MarginLayoutParams
            val childWidth = child.measuredWidth + lp.leftMargin + lp.rightMargin
            val childHeight = child.measuredHeight + lp.topMargin + lp.bottomMargin

            if (currentX + childWidth > maxWidth && currentX > 0) {
                maxLineWidth = maxOf(maxLineWidth, currentX)
                currentX = 0
                currentY += rowHeight
                rowHeight = 0
            }
            currentX += childWidth
            rowHeight = maxOf(rowHeight, childHeight)
        }
        maxLineWidth = maxOf(maxLineWidth, currentX)

        val measuredWidth = maxLineWidth + paddingLeft + paddingRight
        val measuredHeight = currentY + rowHeight + paddingTop + paddingBottom

        setMeasuredDimension(
            resolveSize(measuredWidth, widthMeasureSpec),
            resolveSize(measuredHeight, heightMeasureSpec)
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxWidth = r - l - paddingLeft - paddingRight
        var currentX = paddingLeft
        var currentY = paddingTop
        var rowHeight = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            val lp = child.layoutParams as MarginLayoutParams
            val childWidth = child.measuredWidth + lp.leftMargin + lp.rightMargin
            val childHeight = child.measuredHeight + lp.topMargin + lp.bottomMargin

            if (currentX - paddingLeft + childWidth > maxWidth && currentX > paddingLeft) {
                currentX = paddingLeft
                currentY += rowHeight
                rowHeight = 0
            }
            child.layout(
                currentX + lp.leftMargin,
                currentY + lp.topMargin,
                currentX + childWidth - lp.rightMargin,
                currentY + childHeight - lp.bottomMargin
            )
            currentX += childWidth
            rowHeight = maxOf(rowHeight, childHeight)
        }
    }
}