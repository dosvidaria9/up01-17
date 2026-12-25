package com.example.stoyka

import android.Manifest
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import androidx.camera.core.ExperimentalGetImage
import androidx.activity.OnBackPressedCallback
import androidx.annotation.OptIn

/**
 * Телефонная версия программы начисления за стойку для дата-центра «Стойка».
 * История и журнал сохраняются во внутренние файлы приложения. Передача с ПК
 * выполняется камерой телефона по последовательности QR-кодов протокола STOIKA.
 */
@OptIn(markerClass = [ExperimentalGetImage::class])
class MainActivity : ComponentActivity() {

    private lateinit var stockInput: EditText
    private lateinit var unitsInput: EditText
    private lateinit var monthsInput: EditText
    private lateinit var employeeInput: EditText
    private lateinit var statusText: TextView
    private lateinit var historyText: TextView
    private lateinit var mainView: View

    private val history = mutableListOf<String>()
    private val pricePerUnitMonth = 2500L

    private val historyFile: File
        get() = File(filesDir, "history.txt")

    private val journalFile: File
        get() = File(filesDir, "journal.log")

    private val cameraExecutor: ExecutorService by lazy { Executors.newSingleThreadExecutor() }
    private var cameraProvider: ProcessCameraProvider? = null
    private var barcodeScanner: BarcodeScanner? = null
    private var scannerActive = false
    private var scanStatusText: TextView? = null
    private var lastPayload: String? = null
    private var lastPayloadAt = 0L

    // Состояние одного сеанса передачи STOIKA.
    private var expectedParts: Int? = null
    private val receivedParts = mutableMapOf<Int, Pair<String, String>>()
    private var endReceived = false
    private var transferCompleted = false

    companion object {
        private const val CAMERA_PERMISSION_REQUEST = 1701
        private const val APP_VERSION = "v0.2.4_release"
        private const val BRAND_DESCRIPTION =
            "Дата-центру нужно начисление за стойку: номер, сколько юнитов занято и на сколько месяцев"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.app_name)

        // Замена устаревшего onBackPressed()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (scannerActive) {
                    stopQrScanner(restoreMain = true)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        mainView = createMainScreen()
        setContentView(mainView)

        history.addAll(loadHistory())
        renderHistory()
    }

    private fun createMainScreen(): View {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(24))
        }
        scroll.addView(root)

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brandRow.addView(ImageView(this).apply {
            setImageResource(R.drawable.brand_icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Иконка дата-центра «Стойка»"
        }, LinearLayout.LayoutParams(dp(88), dp(88)).apply { marginEnd = dp(14) })

        val brandText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brandText.addView(TextView(this).apply {
            text = "Дата-центр «Стойка»"
            textSize = 21f
            setTextColor(Color.rgb(28, 48, 72))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }, matchWidth())
        brandText.addView(TextView(this).apply {
            text = BRAND_DESCRIPTION
            textSize = 13f
            setTextColor(Color.rgb(75, 88, 104))
            setPadding(0, dp(4), 0, 0)
        }, matchWidth())
        brandRow.addView(brandText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(brandRow, matchWidth())

        root.addView(TextView(this).apply {
            text = APP_VERSION
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(8), 0, dp(14))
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
            bottomMargin = dp(4)
        })

        val transferButton = Button(this).apply { text = "Принять с компьютера" }
        root.addView(transferButton, matchWidth().apply { bottomMargin = dp(6) })

        val journalButton = Button(this).apply { text = "Открыть журнал" }
        root.addView(journalButton, matchWidth().apply { bottomMargin = dp(12) })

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

        calculateButton.setOnClickListener { calculate() }
        clearButton.setOnClickListener { clearHistory() }
        journalButton.setOnClickListener { showJournal() }
        transferButton.setOnClickListener { requestCameraAndStart() }
        return scroll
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
        val unitsRaw = unitsInput.text.toString().trim()
        val monthsRaw = monthsInput.text.toString().trim()
        val employeeRaw = employeeInput.text.toString().trim()
        val units = unitsRaw.toIntOrNull()
        val months = monthsRaw.toIntOrNull()

        if (stock.isBlank() || units == null || units <= 0 || months == null || months <= 0) {
            statusText.text = "Ввод не принят"
            statusText.setTextColor(Color.rgb(170, 35, 35))
            statusText.visibility = View.VISIBLE
            appendJournal(
                "ERROR",
                "Ввод не принят; стойка='${oneLine(stock)}', юниты='${oneLine(unitsRaw)}', " +
                    "месяцы='${oneLine(monthsRaw)}', сотрудник='${oneLine(employeeRaw)}"
            )
            return
        }

        val employee = employeeRaw.ifBlank { "—" }
        val amount = units.toLong() * months.toLong() * pricePerUnitMonth
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val result = "$stock, $units, $months — Начисление за стойку: $amount"
        val historyRecord = "$time, $employee, $result"

        history.add(historyRecord)
        saveHistory()
        appendJournal("INFO", "Принят запрос: $historyRecord")

        statusText.text = ""
        statusText.visibility = View.GONE
        renderHistory()
    }

    private fun clearHistory() {
        history.clear()
        saveHistory()
        statusText.text = ""
        statusText.visibility = View.GONE
        renderHistory()
    }

    private fun loadHistory(): List<String> {
        return try {
            if (historyFile.exists()) historyFile.readLines(Charsets.UTF_8).filter { it.isNotBlank() }
            else emptyList()
        } catch (_: Exception) {
            Toast.makeText(this, "Не удалось загрузить историю", Toast.LENGTH_LONG).show()
            emptyList()
        }
    }

    private fun saveHistory() {
        try {
            historyFile.writeText(history.joinToString("\n"), Charsets.UTF_8)
        } catch (_: Exception) {
            Toast.makeText(this, "Не удалось сохранить историю", Toast.LENGTH_LONG).show()
        }
    }

    private fun appendJournal(level: String, message: String) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        try {
            journalFile.appendText("$timestamp [$level] $message\n", Charsets.UTF_8)
        } catch (_: Exception) {
            Toast.makeText(this, "Не удалось записать журнал", Toast.LENGTH_LONG).show()
        }
    }

    private fun showJournal() {
        val journalContent = try {
            if (journalFile.exists() && journalFile.length() > 0L) journalFile.readText(Charsets.UTF_8)
            else "Журнал пуст"
        } catch (_: Exception) {
            "Не удалось прочитать журнал"
        }
        val journalView = TextView(this).apply {
            text = journalContent
            textSize = 14f
            setTextColor(Color.rgb(35, 35, 35))
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setTextIsSelectable(true)
        }
        val journalScroll = ScrollView(this).apply { addView(journalView) }
        AlertDialog.Builder(this)
            .setTitle("Журнал событий (journal.log)")
            .setView(journalScroll)
            .setPositiveButton("Закрыть", null)
            .show()
    }

    private fun requestCameraAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startQrScanner()
        } else {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION_REQUEST)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_REQUEST) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startQrScanner()
            } else {
                Toast.makeText(this, "Для приёма QR-кодов нужен доступ к камере", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun startQrScanner() {
        resetTransferState()
        scannerActive = true
        lastPayload = null
        lastPayloadAt = 0L

        val scannerOptions = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        barcodeScanner = BarcodeScanning.getClient(scannerOptions)

        val scanRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        scanRoot.addView(TextView(this).apply {
            text = "Приём данных с компьютера"
            textSize = 20f
            setTextColor(Color.rgb(28, 48, 72))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }, matchWidth())

        scanStatusText = TextView(this).apply {
            text = "Наведите камеру на QR-код на экране компьютера"
            textSize = 15f
            setTextColor(Color.rgb(55, 75, 96))
            setPadding(0, dp(8), 0, dp(10))
        }
        scanRoot.addView(scanStatusText, matchWidth())

        val previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        scanRoot.addView(previewView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        scanRoot.addView(Button(this).apply {
            text = "Отмена"
            setOnClickListener { stopQrScanner(restoreMain = true) }
        }, matchWidth().apply { topMargin = dp(10) })

        setContentView(scanRoot)

        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            if (!scannerActive) return@addListener
            try {
                val provider = cameraProviderFuture.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(cameraExecutor) { imageProxy -> processCameraFrame(imageProxy) }
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            } catch (ex: Exception) {
                stopQrScanner(restoreMain = true)
                Toast.makeText(this, "Не удалось запустить камеру: ${ex.message}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    @OptIn(ExperimentalGetImage::class)
    private fun processCameraFrame(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        val scanner = barcodeScanner
        if (!scannerActive || mediaImage == null || scanner == null) {
            imageProxy.close()
            return
        }
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                val raw = barcodes.firstOrNull { it.format == Barcode.FORMAT_QR_CODE }?.rawValue
                if (!raw.isNullOrBlank()) {
                    val now = SystemClock.elapsedRealtime()
                    if (raw != lastPayload || now - lastPayloadAt > 1200L) {
                        lastPayload = raw
                        lastPayloadAt = now
                        runOnUiThread { handleQrPayload(raw) }
                    }
                }
            }
            .addOnCompleteListener { imageProxy.close() }
    }

    private fun handleQrPayload(raw: String) {
        if (!scannerActive || transferCompleted) return
        val fields = raw.split('|', limit = 5)
        if (fields.size < 2 || fields[0] != "STOIKA") return

        when (fields[1]) {
            "BEGIN" -> {
                if (fields.size != 3) return
                val total = fields[2].toIntOrNull() ?: return
                if (total < 0 || total > 10000) return
                if (expectedParts == null || expectedParts != total) {
                    receivedParts.clear()
                    expectedParts = total
                }
                endReceived = false
                val missing = firstMissingPart(total)
                if (missing != null && receivedParts.isNotEmpty()) {
                    updateScanStatus("Ждём кусок №$missing. Держите камеру направленной на экран компьютера.")
                } else {
                    updateScanStatus("Приём данных: получено ${receivedParts.size} из $total")
                }
            }
            "PART" -> {
                if (fields.size != 5) return
                val index = fields[2].toIntOrNull() ?: return
                val type = fields[3]
                val total = expectedParts ?: return
                if (index !in 1..total || (type != "HISTORY" && type != "JOURNAL")) return
                val decoded = try {
                    String(android.util.Base64.decode(fields[4], android.util.Base64.DEFAULT), Charsets.UTF_8)
                } catch (_: IllegalArgumentException) {
                    return
                }
                receivedParts[index] = type to decoded
                val missing = firstMissingPart(total)
                if (endReceived && missing != null) {
                    updateScanStatus("Ждём кусок №$missing. Держите камеру направленной на экран компьютера.")
                } else {
                    updateScanStatus("Приём данных: получено ${receivedParts.size} из $total")
                }
                if (endReceived) finishIfComplete()
            }
            "END" -> {
                if (fields.size != 2 || expectedParts == null) return
                endReceived = true
                finishIfComplete()
            }
        }
    }

    private fun finishIfComplete() {
        val total = expectedParts ?: return
        val missing = firstMissingPart(total)
        if (missing != null) {
            updateScanStatus("Ждём кусок №$missing. Держите камеру направленной на экран компьютера.")
            return
        }
        if (!endReceived) return

        val ordered = (1..total).mapNotNull { receivedParts[it] }
        val receivedHistory = ordered.filter { it.first == "HISTORY" }.map { it.second }
        val receivedJournal = ordered.filter { it.first == "JOURNAL" }.map { it.second }
        try {
            // Сначала сохраняем обе части передачи. Только после успешной записи
            // обновляем экран и показываем оператору сообщение о завершении.
            historyFile.writeText(receivedHistory.joinToString("\n"), Charsets.UTF_8)
            journalFile.writeText(receivedJournal.joinToString("\n"), Charsets.UTF_8)
            history.clear()
            history.addAll(receivedHistory)
            transferCompleted = true
            stopQrScanner(restoreMain = true)
            statusText.text = "Приём закончен"
            statusText.setTextColor(Color.rgb(25, 125, 70))
            statusText.visibility = View.VISIBLE
            renderHistory()
            Toast.makeText(this, "Данные с компьютера приняты", Toast.LENGTH_SHORT).show()
        } catch (ex: Exception) {
            updateScanStatus("Не удалось сохранить принятые данные: ${ex.message}")
        }
    }

    private fun firstMissingPart(total: Int): Int? = (1..total).firstOrNull { it !in receivedParts }

    private fun updateScanStatus(message: String) {
        runOnUiThread { scanStatusText?.text = message }
    }

    private fun resetTransferState() {
        expectedParts = null
        receivedParts.clear()
        endReceived = false
        transferCompleted = false
    }

    private fun stopQrScanner(restoreMain: Boolean) {
        scannerActive = false
        try {
            cameraProvider?.unbindAll()
        } catch (_: Exception) {
        }
        cameraProvider = null
        try {
            barcodeScanner?.close()
        } catch (_: Exception) {
        }
        barcodeScanner = null
        scanStatusText = null
        if (restoreMain && ::mainView.isInitialized) setContentView(mainView)
    }

    override fun onDestroy() {
        stopQrScanner(restoreMain = false)
        cameraExecutor.shutdown()
        super.onDestroy()
    }

    private fun oneLine(value: String): String = value.replace('\n', ' ').replace('\r', ' ')

    private fun renderHistory() {
        if (::historyText.isInitialized) {
            historyText.text = if (history.isEmpty()) "История пуста" else history.joinToString("\n\n")
        }
    }

    private fun matchWidth() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
