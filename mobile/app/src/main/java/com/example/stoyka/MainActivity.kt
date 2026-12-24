package com.example.stoyka

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Экран телефона для дата-центра «Стойка».
 * Экран повторяет операцию настольной версии и не использует базу данных.
 */
class MainActivity : Activity() {

    private lateinit var stockInput: EditText
    private lateinit var unitsInput: EditText
    private lateinit var monthsInput: EditText
    private lateinit var employeeInput: EditText
    private lateinit var statusText: TextView
    private lateinit var historyText: TextView

    private val history = mutableListOf<String>()

    // Контрольные примеры из задания соответствуют тарифу 2500 за юнит в месяц.
    // Перед сдачей сверьте ставку с формулой в исходном коде версии для ПК.
    private val pricePerUnitMonth = 2500L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Начисление за стойку"

        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(24))
        }
        scroll.addView(root)
        setContentView(scroll)

        root.addView(TextView(this).apply {
            text = "Дата-центр «Стойка»"
            textSize = 23f
            setTextColor(Color.rgb(28, 48, 72))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }, matchWidth())

        root.addView(TextView(this).apply {
            text = "v0.2.0_dev"
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(4), 0, dp(14))
        }, matchWidth())

        stockInput = addField(root, "Стойка", "Например, С-2", InputType.TYPE_CLASS_TEXT)
        unitsInput = addField(root, "Юниты", "Количество занятых юнитов", InputType.TYPE_CLASS_NUMBER)
        monthsInput = addField(root, "Месяцы", "Срок размещения в месяцах", InputType.TYPE_CLASS_NUMBER)
        employeeInput = addField(root, "Сотрудник", "Имя сотрудника (необязательно)", InputType.TYPE_CLASS_TEXT)

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val calculateButton = Button(this).apply { text = "Рассчитать" }
        val clearButton = Button(this).apply { text = "Очистить" }
        buttons.addView(calculateButton, LinearLayout.LayoutParams(0, dp(52), 1f).apply {
            marginEnd = dp(8)
        })
        buttons.addView(clearButton, LinearLayout.LayoutParams(0, dp(52), 1f))
        root.addView(buttons, matchWidth().apply {
            topMargin = dp(6)
            bottomMargin = dp(12)
        })

        statusText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.rgb(170, 35, 35))
            visibility = View.GONE
            setPadding(0, 0, 0, dp(8))
        }
        root.addView(statusText, matchWidth())

        root.addView(TextView(this).apply {
            text = "История запросов"
            textSize = 18f
            setTextColor(Color.rgb(28, 48, 72))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(8))
        }, matchWidth())

        historyText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.rgb(35, 35, 35))
            setLineSpacing(dp(4).toFloat(), 1f)
            setTextIsSelectable(true)
        }
        root.addView(historyText, matchWidth())
        renderHistory()

        calculateButton.setOnClickListener { calculate() }
        clearButton.setOnClickListener { clearHistory() }
    }

    private fun addField(parent: LinearLayout, label: String, hintText: String, type: Int): EditText {
        parent.addView(TextView(this).apply {
            text = label
            textSize = 15f
            setTextColor(Color.rgb(40, 40, 40))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, dp(5), 0, dp(2))
        }, matchWidth())

        val input = EditText(this).apply {
            hint = hintText
            inputType = type
            isSingleLine = true
            textSize = 16f
            minHeight = dp(50)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        parent.addView(input, matchWidth().apply { bottomMargin = dp(7) })
        return input
    }

    private fun calculate() {
        val stock = stockInput.text.toString().trim()
        val units = unitsInput.text.toString().trim().toIntOrNull()
        val months = monthsInput.text.toString().trim().toIntOrNull()

        // Сотрудник необязателен. Остальные три поля должны быть заполнены корректно.
        if (stock.isBlank() || units == null || units <= 0 || months == null || months <= 0) {
            statusText.text = "Ввод не принят"
            statusText.visibility = View.VISIBLE
            return
        }

        val employee = employeeInput.text.toString().trim().ifBlank { "—" }
        val amount = units.toLong() * months.toLong() * pricePerUnitMonth
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val result = "$stock, $units, $months — Начисление за стойку: $amount"
        history.add("$time, $employee, $result")

        statusText.text = ""
        statusText.visibility = View.GONE
        renderHistory()
    }

    private fun clearHistory() {
        history.clear()
        statusText.text = ""
        statusText.visibility = View.GONE
        renderHistory()
    }

    private fun renderHistory() {
        historyText.text = if (history.isEmpty()) {
            "История пуста"
        } else {
            history.joinToString(separator = "\n\n")
        }
    }

    private fun matchWidth() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
