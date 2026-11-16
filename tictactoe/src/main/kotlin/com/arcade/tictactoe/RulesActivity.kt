package com.arcade.tictactoe

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class RulesActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundColor(resources.getColor(R.color.navy, theme))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(scroll, LinearLayout.LayoutParams( ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val sections = listOf(
            R.string.rules_goal_heading to R.string.rules_goal_body,
            R.string.rules_board_heading to R.string.rules_board_body,
            R.string.rules_fading_heading to R.string.rules_fading_body,
            R.string.rules_planning_heading to R.string.rules_planning_body,
            R.string.rules_where_heading to R.string.rules_where_body,
            R.string.rules_winning_round_heading to R.string.rules_winning_round_body,
            R.string.rules_stalemate_heading to R.string.rules_stalemate_body,
            R.string.rules_winning_match_heading to R.string.rules_winning_match_body,
            R.string.rules_cpu_heading to R.string.rules_cpu_body,
            R.string.rules_tips_heading to R.string.rules_tips_body
        )
        sections.forEach { (heading, body) ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.bg_card)
                setPadding(dp(16), dp(14), dp(16), dp(14))
            }
            card.addView(TextView(this).apply {
                text = getString(heading)
                setTextColor(resources.getColor(R.color.teal, theme))
                textSize = 18f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            card.addView(TextView(this).apply {
                text = getString(body)
                setTextColor(resources.getColor(R.color.white, theme))
                textSize = 15f
                setPadding(0, dp(6), 0, 0)
            })
            content.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            })
        }

        page.addView(Button(this).apply {
            text = getString(R.string.btn_back)
            isAllCaps = false
            setBackgroundResource(R.drawable.bg_button_secondary)
            setTextColor(resources.getColor(R.color.white, theme))
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply {
            topMargin = dp(8)
        })
        setContentView(page)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
