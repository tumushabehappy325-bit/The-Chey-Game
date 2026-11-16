package com.teba.tapaline

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class RecordsActivity : Activity() {

    private lateinit var recordsStore: RecordsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        recordsStore = RecordsStore.getInstance(this)

        val scrollView = ScrollView(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        scrollView.addView(container)

        // Title
        container.addView(createTitle())

        // Longest win card
        container.addView(createRecordCard(
            getString(R.string.records_longest_win),
            recordsStore.getLongestWin()
        ))

        // Fastest win card
        container.addView(createRecordCard(
            getString(R.string.records_fastest_win),
            recordsStore.getFastestWin()
        ))

        // Reset button
        val resetBtn = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 32 }
            text = getString(R.string.btn_reset_records)
            textSize = 16f
            setTextColor(resources.getColor(R.color.accent_gold, theme))
            setPadding(32, 16, 32, 16)
            background = resources.getDrawable(R.drawable.btn_icon_bg, theme)
            gravity = Gravity.CENTER
            setOnClickListener { confirmReset() }
        }
        container.addView(resetBtn)

        setContentView(scrollView)
    }

    private fun createTitle(): TextView {
        return TextView(this).apply {
            text = getString(R.string.records_title)
            textSize = 28f
            setTextColor(resources.getColor(R.color.text_primary, theme))
            setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 32)
        }
    }

    private fun createRecordCard(title: String, record: WinRecord?): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 16 }
            setPadding(24, 24, 24, 24)
            background = resources.getDrawable(R.drawable.card_bg, theme)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        card.addView(TextView(this).apply {
            text = title
            textSize = 18f
            setTextColor(resources.getColor(R.color.accent_gold, theme))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 16)
        })

        if (record != null) {
            card.addView(TextView(this).apply {
                text = getString(R.string.records_moves, record.moves)
                textSize = 32f
                setTextColor(resources.getColor(R.color.text_primary, theme))
                setTypeface(null, android.graphics.Typeface.BOLD)
                setPadding(0, 0, 0, 8)
            })
            card.addView(TextView(this).apply {
                text = getString(R.string.records_winner, record.winner)
                textSize = 16f
                setTextColor(resources.getColor(R.color.text_secondary, theme))
                setPadding(0, 0, 0, 4)
            })
            card.addView(TextView(this).apply {
                text = getString(R.string.records_mode, record.mode)
                textSize = 14f
                setTextColor(resources.getColor(R.color.text_muted, theme))
                setPadding(0, 0, 0, 4)
            })
            card.addView(TextView(this).apply {
                text = getString(R.string.records_date, record.dateString())
                textSize = 14f
                setTextColor(resources.getColor(R.color.text_muted, theme))
            })
        } else {
            card.addView(TextView(this).apply {
                text = getString(R.string.records_no_record)
                textSize = 18f
                setTextColor(resources.getColor(R.color.text_muted, theme))
                gravity = Gravity.CENTER
            })
        }

        return card
    }

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setTitle(R.string.confirm_reset_records_title)
            .setMessage(R.string.confirm_reset_records_message)
            .setPositiveButton(R.string.btn_confirm) { _, _ ->
                recordsStore.reset()
                recreate()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }
}
