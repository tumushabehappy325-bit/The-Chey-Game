package com.arcade.tictactoe

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundColor(resources.getColor(R.color.navy, theme))
        }
        root.addView(TextView(this).apply {
            text = getString(R.string.history_title)
            setTextColor(resources.getColor(R.color.white, theme))
            textSize = 26f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)))

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }
        val entries = HistoryModel(getSharedPreferences("tictactoe_prefs", MODE_PRIVATE)).getAll()
        if (entries.isEmpty()) {
            content.addView(TextView(this).apply {
                text = getString(R.string.history_empty)
                setTextColor(resources.getColor(R.color.grey, theme))
                textSize = 17f
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        } else {
            val dateFormat = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
            entries.forEach { entry ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundResource(R.drawable.bg_card)
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                }
                card.addView(TextView(this).apply {
                    text = getString(R.string.history_winner, winnerLabel(entry))
                    setTextColor(resources.getColor(R.color.teal, theme))
                    textSize = 18f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                })
                card.addView(TextView(this).apply {
                    text = getString(R.string.history_score, entry.xWins, entry.oWins, entry.draws)
                    setTextColor(resources.getColor(R.color.white, theme))
                    textSize = 16f
                    setPadding(0, dp(6), 0, 0)
                })
                val modeText = if (entry.mode == "VS_CPU") {
                    getString(R.string.history_cpu_mode, entry.difficulty.lowercase().replaceFirstChar { it.titlecase(Locale.getDefault()) })
                } else {
                    getString(R.string.history_two_player_mode)
                }
                card.addView(TextView(this).apply {
                    text = modeText
                    setTextColor(resources.getColor(R.color.grey, theme))
                    textSize = 14f
                    setPadding(0, dp(4), 0, 0)
                })
                card.addView(TextView(this).apply {
                    text = dateFormat.format(Date(entry.timestamp))
                    setTextColor(resources.getColor(R.color.grey, theme))
                    textSize = 13f
                    setPadding(0, dp(4), 0, 0)
                })
                content.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(10)
                })
            }
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(Button(this).apply {
            text = getString(R.string.btn_back)
            isAllCaps = false
            setBackgroundResource(R.drawable.bg_button_secondary)
            setTextColor(resources.getColor(R.color.white, theme))
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply {
            topMargin = dp(8)
        })
        setContentView(root)
    }

    private fun winnerLabel(entry: MatchHistoryEntry): String = when {
        entry.mode == "VS_CPU" && entry.winner == Player.X.name -> getString(R.string.name_you)
        entry.mode == "VS_CPU" -> getString(R.string.name_cpu)
        entry.winner == Player.X.name -> getString(R.string.name_player_x)
        else -> getString(R.string.name_player_o)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
