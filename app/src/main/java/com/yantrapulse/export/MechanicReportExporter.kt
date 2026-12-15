package com.yantrapulse.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.core.content.FileProvider
import com.yantrapulse.dsp.MachineCategory
import com.yantrapulse.dsp.ScanDiagnosis
import com.yantrapulse.reasoning.DiagnosticReport
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BilingualTtsSpeaker(context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
        }
    }

    fun speak(text: String, hindi: Boolean) {
        val engine = tts ?: return
        if (!ready) return
        val locale = if (hindi) Locale("hi", "IN") else Locale.ENGLISH
        engine.language = locale
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "yantrapulse_verdict")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
    }
}

object MechanicReportExporter {

    fun exportPdfCertificate(
        context: Context,
        applianceName: String,
        category: MachineCategory,
        diagnosis: ScanDiagnosis,
        report: DiagnosticReport
    ): Uri {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "YantraPulse_Report_${System.currentTimeMillis()}.pdf")

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        drawCertificate(c, 595f, 842f, applianceName, category, diagnosis, report)
        doc.finishPage(page)

        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun exportShareCardPng(
        context: Context,
        applianceName: String,
        category: MachineCategory,
        diagnosis: ScanDiagnosis,
        report: DiagnosticReport
    ): Uri {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "YantraPulse_Card_${System.currentTimeMillis()}.png")

        val bmp = Bitmap.createBitmap(800, 1130, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(800f / 595f, 1130f / 842f)
        drawCertificate(c, 595f, 842f, applianceName, category, diagnosis, report)

        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
        bmp.recycle()
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun launchShareIntent(context: Context, uri: Uri, mimeType: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "YantraPulse Mechanic-Proof Diagnostic Report")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, title))
        }.onFailure {
            android.widget.Toast.makeText(context, "Saved report in app cache; no share app found.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun drawCertificate(
        c: Canvas,
        w: Float,
        h: Float,
        applianceName: String,
        category: MachineCategory,
        diagnosis: ScanDiagnosis,
        report: DiagnosticReport
    ) {
        val bg = Paint().apply { color = Color.parseColor("#0B0F14") }
        c.drawRect(0f, 0f, w, h, bg)

        val cardBg = Paint().apply { color = Color.parseColor("#131B26") }
        val cyanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00E5FF"); textSize = 22f; isFakeBoldText = true }
        val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 18f; isFakeBoldText = true }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); textSize = 11.5f }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#94A3B8"); textSize = 10f }

        val statusColor = when {
            diagnosis.healthScore >= 80 -> Color.parseColor("#00E676")
            diagnosis.healthScore >= 60 -> Color.parseColor("#FFB300")
            else -> Color.parseColor("#FF3D57")
        }
        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = statusColor; textSize = 28f; isFakeBoldText = true }

        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        c.drawText("YANTRAPULSE DIAGNOSTIC CERTIFICATE", 32f, 48f, cyanPaint)
        c.drawText("Mechanic-Proof On-Device Acoustic & Vibration Report • $dateStr", 32f, 68f, mutedPaint)

        // Summary Header Card
        c.drawRoundRect(32f, 84f, w - 32f, 185f, 14f, 14f, cardBg)
        c.drawText("$applianceName (${category.displayName})", 48f, 114f, whiteTitle)
        c.drawText("Fault: ${diagnosis.primaryFault.titleEn} | Urgency: ${diagnosis.urgency.labelEn}", 48f, 138f, bodyPaint)
        c.drawText("Measured RPM: ${diagnosis.evidence.measuredRpm.toInt()} • Engine: ${report.generatedBy}", 48f, 160f, mutedPaint)
        c.drawText("${diagnosis.healthScore}/100", w - 135f, 138f, statusPaint)

        // Spectrum Comparison Box (Green Baseline vs Red Current)
        c.drawRoundRect(32f, 200f, w - 32f, 355f, 14f, 14f, cardBg)
        c.drawText("Vibration Spectrum Overlay (0–200 Hz)", 48f, 224f, whiteTitle)
        drawSpectrumOverlay(
            c = c,
            left = 48f, top = 236f, right = w - 48f, bottom = 338f,
            currentDb = diagnosis.currentImuSpectrumDb,
            baselineDb = diagnosis.baselineImuSpectrumDb
        )

        // Diagnosis & Root Cause
        c.drawRoundRect(32f, 370f, w - 32f, 520f, 14f, 14f, cardBg)
        c.drawText("Root Cause & Physics Evidence", 48f, 396f, whiteTitle)
        var y = 418f
        y = drawWrappedText(c, report.summaryEn, 48f, y, w - 96f, bodyPaint)
        y = drawWrappedText(c, report.rootCauseEn, 48f, y + 4f, w - 96f, mutedPaint)
        for (bullet in diagnosis.evidence.evidenceBullets.take(2)) {
            y = drawWrappedText(c, "• $bullet", 48f, y + 4f, w - 96f, mutedPaint)
        }

        // Fair Indian Cost Card
        c.drawRoundRect(32f, 535f, w - 32f, 650f, 14f, 14f, cardBg)
        c.drawText("Fair Indian Repair Cost Estimate (₹)", 48f, 562f, whiteTitle)
        val fc = report.fairCostInr
        val totalMin = fc.partsMin + fc.laborMin
        val totalMax = fc.partsMax + fc.laborMax
        c.drawText("Expected Total: ₹$totalMin – ₹$totalMax  (Parts: ₹${fc.partsMin}–₹${fc.partsMax} | Labor: ₹${fc.laborMin}–₹${fc.laborMax})", 48f, 588f, bodyPaint)
        drawWrappedText(c, "Mechanic Brief: ${report.technicianBriefEn}", 48f, 610f, w - 96f, mutedPaint)

        // Hindi Summary Box
        c.drawRoundRect(32f, 665f, w - 32f, 785f, 14f, 14f, cardBg)
        c.drawText("Hindi Summary (उपयोगकर्ता और मैकेनिक हेतु)", 48f, 692f, whiteTitle)
        val hy = drawWrappedText(c, report.summaryHi, 48f, 716f, w - 96f, bodyPaint)
        drawWrappedText(c, report.technicianBriefHi, 48f, hy + 4f, w - 96f, mutedPaint)

        c.drawText("Generated offline-capable by YantraPulse • 100% Standard Android Hardware Sensors", 32f, 818f, mutedPaint)
    }

    private fun drawSpectrumOverlay(
        c: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        currentDb: List<Float>,
        baselineDb: List<Float>?
    ) {
        val gridPaint = Paint().apply { color = Color.parseColor("#243042"); strokeWidth = 1f }
        c.drawRect(left, top, right, bottom, gridPaint.apply { style = Paint.Style.STROKE })

        fun buildPath(bins: List<Float>): Path {
            val p = Path()
            if (bins.isEmpty()) return p
            val w = right - left
            val h = bottom - top
            for (i in bins.indices) {
                val x = left + (i.toFloat() / (bins.size - 1)) * w
                val norm = ((bins[i] + 90f) / 90f).coerceIn(0f, 1f)
                val y = bottom - norm * h
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            return p
        }

        if (baselineDb != null) {
            val greenLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#00E676")
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
            }
            c.drawPath(buildPath(baselineDb), greenLine)
        }
        val redLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF3D57")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        c.drawPath(buildPath(currentDb), redLine)
    }

    private fun drawWrappedText(c: Canvas, text: String, x: Float, startY: Float, maxW: Float, paint: Paint): Float {
        var y = startY
        var line = ""
        for (word in text.split(" ")) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > maxW) {
                c.drawText(line, x, y, paint)
                y += paint.textSize + 4f
                line = word
            } else {
                line = candidate
            }
        }
        if (line.isNotEmpty()) {
            c.drawText(line, x, y, paint)
            y += paint.textSize + 4f
        }
        return y
    }
}
