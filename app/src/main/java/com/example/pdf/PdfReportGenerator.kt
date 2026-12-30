package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.R
import com.example.data.DefectItem
import com.example.data.DefectSeverity
import com.example.data.DefectSummaryCounts
import com.example.data.Inspection
import com.example.data.InspectorProfile
import com.example.data.PhotoStorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

class PdfReportGenerator(
    private val context: Context,
    private val photoStorage: PhotoStorageManager,
) {
    private val pageWidth = 612
    private val pageHeight = 792
    private val margin = 38f
    private val contentWidth = pageWidth - margin * 2f

    // Brand colors
    private val navyColor = Color.rgb(19, 41, 61)
    private val navyLightColor = Color.rgb(34, 66, 94)
    private val amberColor = Color.rgb(217, 107, 0)
    private val slateMuted = Color.rgb(82, 98, 114)
    private val inkDark = Color.rgb(15, 23, 42)
    private val borderLight = Color.rgb(215, 222, 230)
    private val cardBg = Color.rgb(248, 250, 252)

    suspend fun generateReport(
        inspection: Inspection,
        defects: List<DefectItem>,
        profile: InspectorProfile?,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val document = PdfDocument()
            val dateFormat = SimpleDateFormat("MMMM d, yyyy", Locale.US)
            val dateString = dateFormat.format(Date(inspection.displayDateMillis))
            val counts = DefectSummaryCounts.fromDefects(defects)

            // Collect all finished page drawers so we can stamp accurate "Page X of Y" footers at end
            val pages = mutableListOf<PdfDocument.Page>()

            fun newPage(): Pair<PdfDocument.Page, Canvas> {
                val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pages.size + 1).create()
                val page = document.startPage(info)
                return page to page.canvas
            }

            fun finishWithFooter(page: PdfDocument.Page, pageNum: Int, totalPagesHint: String) {
                drawFooter(page.canvas, inspection.reportNumber, pageNum, totalPagesHint)
                document.finishPage(page)
            }

            // First pass: estimate total pages roughly by laying out into PdfDocument directly
            // (We know exact count on Page 1 cover + dynamic findings pages.)
            val sortedDefects = defects.sortedWith(
                compareBy<DefectItem> { it.parsedSeverity.sortOrder }
                    .thenBy { it.code }
            )

            // Cover page (Page 1)
            val (coverPage, coverCanvas) = newPage()
            drawCoverPage(coverCanvas, inspection, counts, profile, dateString)
            pages.add(coverPage)
            finishWithFooter(coverPage, 1, "Report")

            // Findings pages
            if (sortedDefects.isNotEmpty()) {
                var (currPage, currCanvas) = newPage()
                pages.add(currPage)
                var y = drawRunningHeader(currCanvas, inspection, "DETAILED INSPECTION FINDINGS")

                for (defect in sortedDefects) {
                    val photoBitmaps = defect.photoPaths.mapIndexedNotNull { idx, path ->
                        val bmp = loadScaledBitmap(path, 720) ?: return@mapIndexedNotNull null
                        val cap = defect.photoCaptions.getOrNull(idx).orEmpty()
                        bmp to cap
                    }

                    val estimatedHeight = measureDefectCardHeight(defect, photoBitmaps.size)
                    val bottomLimit = pageHeight - 54f
                    if (y + estimatedHeight > bottomLimit && y > 100f) {
                        finishWithFooter(currPage, pages.size, "Findings")
                        val next = newPage()
                        currPage = next.first
                        currCanvas = next.second
                        pages.add(currPage)
                        y = drawRunningHeader(currCanvas, inspection, "DETAILED INSPECTION FINDINGS (CONT.)")
                    }

                    y = drawDefectCard(currCanvas, defect, photoBitmaps, y)
                    photoBitmaps.forEach { it.first.recycle() }
                    y += 14f
                }

                // Inspector sign-off block
                val signOffHeight = 132f
                if (y + signOffHeight > pageHeight - 54f) {
                    finishWithFooter(currPage, pages.size, "Findings")
                    val next = newPage()
                    currPage = next.first
                    currCanvas = next.second
                    pages.add(currPage)
                    y = drawRunningHeader(currCanvas, inspection, "CERTIFICATION & LIMITATIONS")
                }
                drawCertificationBlock(currCanvas, profile, dateString, y + 6f)
                finishWithFooter(currPage, pages.size, "Summary")
            } else {
                val (certPage, certCanvas) = newPage()
                pages.add(certPage)
                val y = drawRunningHeader(certCanvas, inspection, "INSPECTION FINDINGS SUMMARY")
                val bodyPaint = textPaint(11f, slateMuted)
                certCanvas.drawText(
                    "No defects or adverse observations were logged during this walkthrough.",
                    margin,
                    y + 24f,
                    bodyPaint,
                )
                drawCertificationBlock(certCanvas, profile, dateString, y + 62f)
                finishWithFooter(certPage, pages.size, "Summary")
            }

            val safeCode = inspection.reportNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val safeId = inspection.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val outputFile = File(photoStorage.reportsDir, "${safeCode}_${stamp}__${safeId}.pdf")

            FileOutputStream(outputFile).use { stream ->
                document.writeTo(stream)
            }
            document.close()
            outputFile
        }
    }

    private fun drawCoverPage(
        canvas: Canvas,
        inspection: Inspection,
        counts: DefectSummaryCounts,
        profile: InspectorProfile?,
        dateString: String,
    ) {
        // Deep Navy Header Banner
        val headerRect = RectF(0f, 0f, pageWidth.toFloat(), 112f)
        canvas.drawRect(headerRect, fillPaint(navyColor))
        // Amber accent rule
        canvas.drawRect(0f, 112f, pageWidth.toFloat(), 117f, fillPaint(amberColor))

        canvas.drawText(
            "FIELDCHECK",
            margin,
            48f,
            textPaint(22f, Color.WHITE, bold = true, letterSpacing = 0.08f),
        )
        canvas.drawText(
            (profile?.companyName?.takeIf { it.isNotBlank() } ?: "RESIDENTIAL PROPERTY INSPECTION REPORT").uppercase(Locale.US),
            margin,
            70f,
            textPaint(9.5f, Color.rgb(254, 215, 170), bold = true, letterSpacing = 0.07f),
        )
        canvas.drawText(
            "REPORT #${inspection.reportNumber}",
            pageWidth - margin,
            48f,
            textPaint(11f, Color.WHITE, bold = true).apply { textAlign = Paint.Align.RIGHT },
        )
        canvas.drawText(
            dateString,
            pageWidth - margin,
            68f,
            textPaint(9.5f, Color.rgb(203, 213, 225)).apply { textAlign = Paint.Align.RIGHT },
        )
        canvas.drawText(
            inspection.parsedStatus.label.uppercase(Locale.US),
            pageWidth - margin,
            88f,
            textPaint(9f, Color.rgb(251, 191, 36), bold = true).apply { textAlign = Paint.Align.RIGHT },
        )

        var y = 142f

        // Property Address Title
        val addrLayout = buildStaticLayout(
            inspection.propertyAddress,
            textPaint(21f, inkDark, bold = true),
            contentWidth.toInt(),
        )
        canvas.save()
        canvas.translate(margin, y)
        addrLayout.draw(canvas)
        canvas.restore()
        y += addrLayout.height + 4f

        if (inspection.cityStateZip.isNotBlank()) {
            canvas.drawText(inspection.cityStateZip, margin, y + 12f, textPaint(12f, slateMuted))
            y += 22f
        } else {
            y += 8f
        }

        // Cover Photo (real uploaded photo or bundled residential placeholder)
        val photoHeight = 205f
        val photoRect = RectF(margin, y, margin + contentWidth, y + photoHeight)
        val coverBitmap = loadScaledBitmap(inspection.coverPhotoPath, 1100)
            ?: BitmapFactory.decodeResource(context.resources, R.drawable.img_property_cover)

        if (coverBitmap != null) {
            drawBitmapCenterCrop(canvas, coverBitmap, photoRect, 8f)
            coverBitmap.recycle()
        } else {
            canvas.drawRoundRect(photoRect, 8f, 8f, fillPaint(cardBg))
        }
        canvas.drawRoundRect(photoRect, 8f, 8f, strokePaint(borderLight, 1f))
        y += photoHeight + 20f

        // Severity Summary Matrix
        canvas.drawText(
            "EXECUTIVE FINDING SUMMARY",
            margin,
            y,
            textPaint(10f, navyColor, bold = true, letterSpacing = 0.08f),
        )
        y += 10f

        val boxGap = 10f
        val boxW = (contentWidth - boxGap * 3f) / 4f
        val boxH = 62f
        val tiles = listOf(
            Triple("SAFETY HAZARDS", counts.critical.toString(), Color.rgb(185, 28, 28) to Color.rgb(254, 226, 226)),
            Triple("MAJOR DEFECTS", counts.major.toString(), Color.rgb(194, 65, 12) to Color.rgb(255, 237, 213)),
            Triple("MINOR / NOTES", counts.minor.toString(), Color.rgb(180, 83, 9) to Color.rgb(254, 243, 199)),
            Triple("SATISFACTORY", counts.satisfactory.toString(), Color.rgb(15, 118, 110) to Color.rgb(204, 251, 241)),
        )
        tiles.forEachIndexed { idx, (label, value, palette) ->
            val left = margin + idx * (boxW + boxGap)
            val rect = RectF(left, y, left + boxW, y + boxH)
            canvas.drawRoundRect(rect, 6f, 6f, fillPaint(palette.second))
            canvas.drawRect(left, y, left + boxW, y + 4f, fillPaint(palette.first))
            canvas.drawText(value, left + 12f, y + 36f, textPaint(22f, palette.first, bold = true))
            canvas.drawText(label, left + 12f, y + 51f, textPaint(7.2f, inkDark, bold = true, letterSpacing = 0.04f))
        }
        y += boxH + 20f

        // Metadata Two-Column Card
        val metaRect = RectF(margin, y, margin + contentWidth, y + 116f)
        canvas.drawRoundRect(metaRect, 6f, 6f, fillPaint(cardBg))
        canvas.drawRoundRect(metaRect, 6f, 6f, strokePaint(borderLight, 0.9f))

        val col1X = margin + 14f
        val col2X = margin + contentWidth / 2f + 10f
        var my = y + 20f

        drawMetaPair(canvas, col1X, my, "CLIENT", inspection.clientName)
        drawMetaPair(canvas, col2X, my, "INSPECTOR", profile?.displayName?.ifBlank { "Licensed Inspector" } ?: "Licensed Inspector")
        my += 30f

        val clientContact = inspection.clientEmail.ifBlank { "—" }
        val licenseStr = profile?.licenseNumber?.takeIf { it.isNotBlank() }?.let { "Lic. #$it" } ?: "Certified Inspector"
        drawMetaPair(canvas, col1X, my, "CLIENT EMAIL", clientContact)
        drawMetaPair(canvas, col2X, my, "CREDENTIALS", licenseStr)
        my += 30f

        val propertyLine = buildString {
            append(inspection.parsedPropertyType.label)
            inspection.yearBuilt?.let { append(" • Built $it") }
            inspection.squareFeet?.let { append(" • $it sq ft") }
        }
        val weatherLine = buildString {
            append(inspection.weather.ifBlank { "Standard" })
            inspection.temperatureF?.let { append(" • ${it}°F") }
        }
        drawMetaPair(canvas, col1X, my, "STRUCTURE", propertyLine)
        drawMetaPair(canvas, col2X, my, "CONDITIONS", weatherLine)

        y += 134f

        // Executive Summary Notes
        canvas.drawText(
            "INSPECTOR OVERVIEW",
            margin,
            y,
            textPaint(10f, navyColor, bold = true, letterSpacing = 0.08f),
        )
        y += 8f
        val overviewText = inspection.summaryNotes.ifBlank {
            "This report documents visual observations of accessible home systems on the date of inspection. " +
                "All safety hazards and major defects should be evaluated by qualified licensed trades prior to closing."
        }
        val layout = buildStaticLayout(overviewText, textPaint(10f, slateMuted), contentWidth.toInt(), lineSpacingMult = 1.25f)
        canvas.save()
        canvas.translate(margin, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawRunningHeader(canvas: Canvas, inspection: Inspection, sectionTitle: String): Float {
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 52f, fillPaint(navyColor))
        canvas.drawRect(0f, 52f, pageWidth.toFloat(), 55f, fillPaint(amberColor))
        canvas.drawText(sectionTitle, margin, 31f, textPaint(10.5f, Color.WHITE, bold = true, letterSpacing = 0.07f))
        canvas.drawText(
            "${inspection.reportNumber}  •  ${inspection.propertyAddress.take(36)}",
            pageWidth - margin,
            31f,
            textPaint(8.5f, Color.rgb(203, 213, 225)).apply { textAlign = Paint.Align.RIGHT },
        )
        return 74f
    }

    private fun measureDefectCardHeight(defect: DefectItem, photoCount: Int): Float {
        val innerW = (contentWidth - 28f).toInt()
        val descLayout = buildStaticLayout(
            defect.description.ifBlank { "No additional notes provided." },
            textPaint(9.5f, inkDark),
            innerW,
            lineSpacingMult = 1.2f,
        )
        val recHeight = if (defect.recommendation.isNotBlank()) {
            buildStaticLayout(
                defect.recommendation,
                textPaint(9f, navyLightColor),
                innerW,
                lineSpacingMult = 1.18f,
            ).height + 24f
        } else {
            0f
        }
        val photoRows = (photoCount + 1) / 2
        val photosHeight = if (photoRows > 0) photoRows * 132f + 12f else 0f
        return 62f + descLayout.height + recHeight + photosHeight + 22f
    }

    private fun drawDefectCard(
        canvas: Canvas,
        defect: DefectItem,
        photos: List<Pair<Bitmap, String>>,
        startY: Float,
    ): Float {
        val innerX = margin + 16f
        val innerW = (contentWidth - 28f).toInt()
        val severityColor = severityRgb(defect.parsedSeverity)
        val severityBg = severityBgRgb(defect.parsedSeverity)

        val cardHeight = measureDefectCardHeight(defect, photos.size)
        val cardRect = RectF(margin, startY, margin + contentWidth, startY + cardHeight)

        // Card container + left severity bar
        canvas.drawRoundRect(cardRect, 6f, 6f, fillPaint(Color.WHITE))
        canvas.drawRoundRect(cardRect, 6f, 6f, strokePaint(borderLight, 0.9f))
        canvas.drawRect(margin, startY + 2f, margin + 5f, startY + cardHeight - 2f, fillPaint(severityColor))

        var y = startY + 18f

        // Code + Category + Severity pill
        canvas.drawText(
            "${defect.code}  •  ${defect.parsedCategory.label.uppercase(Locale.US)}" +
                (if (defect.location.isNotBlank()) "  •  ${defect.location}" else ""),
            innerX,
            y,
            textPaint(8f, slateMuted, bold = true, letterSpacing = 0.05f),
        )

        val pillText = if (defect.resolved) "RESOLVED" else defect.parsedSeverity.pdfTag
        val pillPaint = textPaint(7.8f, if (defect.resolved) Color.rgb(15, 118, 110) else severityColor, bold = true)
        val pillW = pillPaint.measureText(pillText) + 16f
        val pillRect = RectF(margin + contentWidth - 14f - pillW, y - 10f, margin + contentWidth - 14f, y + 4f)
        canvas.drawRoundRect(
            pillRect,
            4f,
            4f,
            fillPaint(if (defect.resolved) Color.rgb(204, 251, 241) else severityBg),
        )
        canvas.drawText(pillText, pillRect.centerX(), y, pillPaint.apply { textAlign = Paint.Align.CENTER })
        y += 18f

        // Defect Title
        canvas.drawText(defect.title, innerX, y, textPaint(12.5f, inkDark, bold = true))
        y += 10f

        // Cost range badge if present
        if (defect.estimatedCostRange.isNotBlank()) {
            canvas.drawText(
                "Est. Cost: ${defect.estimatedCostRange}",
                innerX,
                y + 6f,
                textPaint(8.5f, amberColor, bold = true),
            )
            y += 14f
        } else {
            y += 4f
        }

        // Description
        val descLayout = buildStaticLayout(
            defect.description.ifBlank { "No additional observation text recorded." },
            textPaint(9.5f, inkDark),
            innerW,
            lineSpacingMult = 1.2f,
        )
        canvas.save()
        canvas.translate(innerX, y)
        descLayout.draw(canvas)
        canvas.restore()
        y += descLayout.height + 10f

        // Recommendation box
        if (defect.recommendation.isNotBlank()) {
            val recLayout = buildStaticLayout(
                defect.recommendation,
                textPaint(9f, navyLightColor),
                innerW - 14,
                lineSpacingMult = 1.18f,
            )
            val recBoxRect = RectF(innerX, y, innerX + innerW, y + recLayout.height + 20f)
            canvas.drawRoundRect(recBoxRect, 4f, 4f, fillPaint(Color.rgb(241, 245, 249)))
            canvas.drawText(
                "RECOMMENDATION",
                innerX + 8f,
                y + 11f,
                textPaint(7f, navyColor, bold = true, letterSpacing = 0.06f),
            )
            canvas.save()
            canvas.translate(innerX + 8f, y + 15f)
            recLayout.draw(canvas)
            canvas.restore()
            y += recBoxRect.height() + 10f
        }

        // Attached photos (2 per row)
        if (photos.isNotEmpty()) {
            val gap = 10f
            val photoW = (innerW - gap) / 2f
            val photoH = 108f
            var rowY = y
            photos.chunked(2).forEach { rowPhotos ->
                rowPhotos.forEachIndexed { colIdx, (bmp, caption) ->
                    val left = innerX + colIdx * (photoW + gap)
                    val pRect = RectF(left, rowY, left + photoW, rowY + photoH)
                    drawBitmapCenterCrop(canvas, bmp, pRect, 5f)
                    canvas.drawRoundRect(pRect, 5f, 5f, strokePaint(borderLight, 0.8f))
                    val label = caption.ifBlank { "Photo evidence" }.take(44)
                    canvas.drawText(label, left + 2f, rowY + photoH + 11f, textPaint(7.5f, slateMuted))
                }
                rowY += 130f
            }
        }

        return startY + cardHeight
    }

    private fun drawCertificationBlock(
        canvas: Canvas,
        profile: InspectorProfile?,
        dateString: String,
        startY: Float,
    ) {
        val box = RectF(margin, startY, margin + contentWidth, startY + 116f)
        canvas.drawRoundRect(box, 6f, 6f, fillPaint(cardBg))
        canvas.drawRoundRect(box, 6f, 6f, strokePaint(borderLight, 1f))
        canvas.drawRect(margin, startY, margin + contentWidth, startY + 4f, fillPaint(navyColor))

        canvas.drawText(
            "INSPECTOR CERTIFICATION",
            margin + 14f,
            startY + 24f,
            textPaint(9.5f, navyColor, bold = true, letterSpacing = 0.08f),
        )
        val disclaimer = buildStaticLayout(
            "This report represents a visual, non-invasive inspection of accessible systems and components " +
                "as observed on $dateString. Findings are not a warranty or guarantee of future performance.",
            textPaint(8.5f, slateMuted),
            (contentWidth - 28f).toInt(),
            lineSpacingMult = 1.25f,
        )
        canvas.save()
        canvas.translate(margin + 14f, startY + 32f)
        disclaimer.draw(canvas)
        canvas.restore()

        val sigY = startY + 90f
        canvas.drawLine(margin + 14f, sigY, margin + 210f, sigY, strokePaint(navyColor, 1f))
        val nameLine = profile?.displayName?.ifBlank { "Licensed Home Inspector" } ?: "Licensed Home Inspector"
        val licLine = profile?.licenseNumber?.takeIf { it.isNotBlank() }?.let { " • Lic. #$it" } ?: ""
        canvas.drawText("$nameLine$licLine", margin + 14f, sigY + 13f, textPaint(8.5f, inkDark, bold = true))

        val contact = listOfNotNull(
            profile?.phone?.takeIf { it.isNotBlank() },
            profile?.email?.takeIf { it.isNotBlank() },
        ).joinToString("  •  ")
        if (contact.isNotBlank()) {
            canvas.drawText(
                contact,
                pageWidth - margin - 14f,
                sigY + 13f,
                textPaint(8f, slateMuted).apply { textAlign = Paint.Align.RIGHT },
            )
        }
    }

    private fun drawFooter(canvas: Canvas, reportNumber: String, pageNum: Int, section: String) {
        val lineY = pageHeight - 34f
        canvas.drawLine(margin, lineY, pageWidth - margin, lineY, strokePaint(borderLight, 0.8f))
        canvas.drawText(
            "FieldCheck Inspection Report  •  $reportNumber",
            margin,
            pageHeight - 19f,
            textPaint(7.8f, slateMuted),
        )
        canvas.drawText(
            "$section  •  Page $pageNum",
            pageWidth - margin,
            pageHeight - 19f,
            textPaint(7.8f, slateMuted, bold = true).apply { textAlign = Paint.Align.RIGHT },
        )
    }

    private fun drawMetaPair(canvas: Canvas, x: Float, y: Float, label: String, value: String) {
        canvas.drawText(label, x, y, textPaint(7f, slateMuted, bold = true, letterSpacing = 0.06f))
        canvas.drawText(value.take(36), x, y + 13f, textPaint(10f, inkDark, bold = true))
    }

    private fun drawBitmapCenterCrop(canvas: Canvas, bitmap: Bitmap, dest: RectF, radius: Float) {
        canvas.save()
        val path = android.graphics.Path().apply { addRoundRect(dest, radius, radius, android.graphics.Path.Direction.CW) }
        canvas.clipPath(path)

        val srcW = bitmap.width.toFloat()
        val srcH = bitmap.height.toFloat()
        val destRatio = dest.width() / dest.height()
        val srcRatio = srcW / srcH

        val srcRect = if (srcRatio > destRatio) {
            val cropW = (srcH * destRatio).toInt()
            val offsetX = ((srcW - cropW) / 2f).toInt()
            Rect(offsetX, 0, offsetX + cropW, bitmap.height)
        } else {
            val cropH = (srcW / destRatio).toInt()
            val offsetY = ((srcH - cropH) / 2f).toInt()
            Rect(0, offsetY, bitmap.width, offsetY + cropH)
        }
        canvas.drawBitmap(bitmap, srcRect, dest, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        canvas.restore()
    }

    private fun loadScaledBitmap(fileName: String, maxEdge: Int): Bitmap? {
        val file = photoStorage.resolvePhotoFile(fileName) ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxEdge * 1.5f) {
            sample *= 2
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        val scale = min(1f, maxEdge.toFloat() / max(raw.width, raw.height).toFloat())
        return if (scale < 1f) {
            Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt().coerceAtLeast(1), (raw.height * scale).toInt().coerceAtLeast(1), true)
                .also { if (it !== raw) raw.recycle() }
        } else {
            raw
        }
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        lineSpacingMult: Float = 1.15f,
    ): StaticLayout = StaticLayout.Builder
        .obtain(text, 0, text.length, paint, width.coerceAtLeast(40))
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(0f, lineSpacingMult)
        .build()

    private fun textPaint(
        size: Float,
        color: Int,
        bold: Boolean = false,
        letterSpacing: Float = 0f,
    ) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = size
        this.color = color
        this.typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        this.letterSpacing = letterSpacing
    }

    private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    private fun strokePaint(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        this.color = color
    }

    private fun severityRgb(severity: DefectSeverity): Int = when (severity) {
        DefectSeverity.CRITICAL -> Color.rgb(185, 28, 28)
        DefectSeverity.MAJOR -> Color.rgb(194, 65, 12)
        DefectSeverity.MINOR -> Color.rgb(180, 83, 9)
        DefectSeverity.INFO -> Color.rgb(29, 78, 216)
        DefectSeverity.SATISFACTORY -> Color.rgb(15, 118, 110)
    }

    private fun severityBgRgb(severity: DefectSeverity): Int = when (severity) {
        DefectSeverity.CRITICAL -> Color.rgb(254, 226, 226)
        DefectSeverity.MAJOR -> Color.rgb(255, 237, 213)
        DefectSeverity.MINOR -> Color.rgb(254, 243, 199)
        DefectSeverity.INFO -> Color.rgb(219, 234, 254)
        DefectSeverity.SATISFACTORY -> Color.rgb(204, 251, 241)
    }

    companion object {
        fun sharePdfReport(context: Context, file: File, photoStorage: PhotoStorageManager) {
            val uri = photoStorage.fileProviderUriForReport(file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Home Inspection Report — ${file.nameWithoutExtension.substringBefore("__")}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share PDF Report"))
        }

        fun openPdfExternally(context: Context, file: File, photoStorage: PhotoStorageManager): Boolean {
            val uri = photoStorage.fileProviderUriForReport(file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NO_HISTORY)
            }
            return try {
                context.startActivity(Intent.createChooser(intent, "Open PDF Report"))
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
