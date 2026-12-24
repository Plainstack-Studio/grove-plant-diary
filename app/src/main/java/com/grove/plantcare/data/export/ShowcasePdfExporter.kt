package com.grove.plantcare.data.export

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
import androidx.core.content.FileProvider
import com.grove.plantcare.data.local.PlantEntity
import com.grove.plantcare.data.local.PlantPhotoEntity
import com.grove.plantcare.domain.model.DisplayName
import com.grove.plantcare.domain.model.UnknownPlant
import com.grove.plantcare.domain.profile.PlantPlacement
import java.io.File

class ShowcasePdfExporter(private val context: Context) {
    fun exportAndShare(plants: List<PlantEntity>, photos: List<PlantPhotoEntity>) {
        val file = writePdf(plants, photos)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Grove - Plant Diary")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(share, "Share plant showcase").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun writePdf(plants: List<PlantEntity>, photos: List<PlantPhotoEntity>): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "grove-plant-diary-showcase.pdf")
        val document = PdfDocument()
        val pageWidth = 612
        val pageHeight = 792
        val margin = 36f
        val headerHeight = 64f
        val cardWidth = (pageWidth - margin * 2 - 16f) / 2f
        val cardHeight = 210f
        val latestPhotoByPlant = photos.groupBy { it.plantId }.mapValues { entry ->
            entry.value.maxByOrNull { it.takenAtMillis }?.filePath
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        drawHeader(canvas, pageWidth, plants.size)
        var index = 0
        var y = margin + headerHeight

        fun newPage() {
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            drawHeader(canvas, pageWidth, plants.size)
            y = margin + headerHeight
        }

        if (plants.isEmpty()) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4A554F")
                textSize = 14f
            }
            canvas.drawText("No plants in this diary yet.", margin, y + 24f, paint)
        }

        plants.forEach { plant ->
            if (y + cardHeight > pageHeight - margin) newPage()
            val column = index % 2
            val x = margin + column * (cardWidth + 16f)
            val photoPath = latestPhotoByPlant[plant.id] ?: plant.coverPhotoPath
            drawCard(canvas, plant, photoPath, x, y, cardWidth, cardHeight)
            if (column == 1) y += cardHeight + 16f
            index += 1
        }

        document.finishPage(page)
        file.outputStream().use { document.writeTo(it) }
        document.close()
        return file
    }

    private fun drawHeader(canvas: Canvas, pageWidth: Int, plantCount: Int) {
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B2420")
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4A554F")
            textSize = 12f
        }
        canvas.drawColor(Color.parseColor("#F4F1EA"))
        canvas.drawText("Grove - Plant Diary", 36f, 42f, title)
        canvas.drawText("$plantCount plants", 36f, 60f, subtitle)
        val line = Paint().apply { color = Color.parseColor("#D7D2C8"); strokeWidth = 1.5f }
        canvas.drawLine(36f, 72f, pageWidth - 36f, 72f, line)
    }

    private fun drawCard(
        canvas: Canvas,
        plant: PlantEntity,
        photoPath: String?,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
    ) {
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D7D2C8")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val rect = RectF(x, y, x + width, y + height)
        canvas.drawRoundRect(rect, 16f, 16f, cardPaint)
        canvas.drawRoundRect(rect, 16f, 16f, border)

        val photoRect = RectF(x + 12f, y + 12f, x + width - 12f, y + 132f)
        val bitmap = photoPath?.let { decodeScaled(it, photoRect.width().toInt(), photoRect.height().toInt()) }
        if (bitmap != null) {
            val src = centerCrop(bitmap, photoRect.width() / photoRect.height())
            canvas.drawBitmap(bitmap, src, photoRect, Paint(Paint.FILTER_BITMAP_FLAG))
            bitmap.recycle()
        } else {
            val placeholder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D7EBDD") }
            canvas.drawRoundRect(photoRect, 12f, 12f, placeholder)
            val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2F6B4F")
                textSize = 12f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("No photo yet", photoRect.centerX(), photoRect.centerY() + 4f, label)
        }

        val name = DisplayName.primary(plant.nickname, plant.commonName, plant.scientificName)
        val placement = PlantPlacement.fromStorage(plant.placement).label
        val unknown = UnknownPlant.isUnknown(plant.scientificName, plant.commonName)
        val commonLine = if (unknown) UnknownPlant.COMMON_NAME else plant.commonName
        val scientificLine = if (unknown) "Species not identified yet" else plant.scientificName
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B2420")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val speciesPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4A554F")
            textSize = 11f
        }
        canvas.drawText(ellipsize(name, namePaint, width - 24f), x + 12f, y + 150f, namePaint)
        canvas.drawText(ellipsize("$commonLine · $placement", speciesPaint, width - 24f), x + 12f, y + 168f, speciesPaint)
        speciesPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
        canvas.drawText(ellipsize(scientificLine, speciesPaint, width - 24f), x + 12f, y + 186f, speciesPaint)
    }

    private fun decodeScaled(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > reqWidth * 2 || bounds.outHeight / sample > reqHeight * 2) {
            sample *= 2
        }
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun centerCrop(bitmap: Bitmap, targetRatio: Float): Rect {
        val bitmapRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
        return if (bitmapRatio > targetRatio) {
            val width = (bitmap.height * targetRatio).toInt()
            val left = (bitmap.width - width) / 2
            Rect(left, 0, left + width, bitmap.height)
        } else {
            val height = (bitmap.width / targetRatio).toInt()
            val top = (bitmap.height - height) / 2
            Rect(0, top, bitmap.width, top + height)
        }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var value = text
        while (value.isNotEmpty() && paint.measureText("$value…") > maxWidth) {
            value = value.dropLast(1)
        }
        return "$value…"
    }
}
