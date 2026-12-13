package com.aivastu.homearchitect.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Environment
import android.provider.MediaStore
import android.content.ContentValues
import com.aivastu.homearchitect.geometry.HouseDesign
import com.google.gson.GsonBuilder
import java.io.File
import java.io.FileOutputStream

object ExportManager {
    fun exportSvg(context: Context, design: HouseDesign): String? {
        val layout = design.floors.firstOrNull() ?: return null
        val scale = 10f
        val parts = StringBuilder()
        parts.append("""<svg xmlns="http://www.w3.org/2000/svg" width="${(design.requirements.plotWidthFeet * scale).toInt()}" height="${(design.requirements.plotLengthFeet * scale).toInt()}">""")
        parts.append("""<rect width="100%" height="100%" fill="#fff"/>""")
        layout.rooms.forEach { room ->
            val r = room.rect
            val fill = when {
                room.name.contains("Bedroom", true) -> "#90CAF9"
                room.name.contains("Kitchen", true) -> "#FFCC80"
                room.name.contains("Bathroom", true) -> "#80CBC4"
                room.name.contains("Puja", true) -> "#FFE082"
                else -> "#D7CCC8"
            }
            parts.append("""<rect x="${r.x * scale}" y="${r.y * scale}" width="${r.width * scale}" height="${r.height * scale}" fill="$fill" stroke="#333" stroke-width="2"/>""")
            parts.append("""<text x="${(r.x + 1f) * scale}" y="${(r.y + 2f) * scale}" font-family="sans-serif" font-size="12">${room.name}</text>""")
        }
        parts.append("</svg>")
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "${design.title}-${design.id}.svg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/svg+xml")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { it.write(parts.toString().toByteArray()) }
        return uri.toString()
    }
    fun exportJson(context: Context, design: HouseDesign): String? {
        val json = GsonBuilder().setPrettyPrinting().create().toJson(design)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "${design.title}-${design.id}.json")
            put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
        return uri.toString()
    }

    fun exportPng(context: Context, design: HouseDesign): String? {
        val layout = design.floors.firstOrNull() ?: return null
        val bitmap = Bitmap.createBitmap(1200, 1200, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 5f
        val scale = 10f
        val offset = 100f
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 20f
        }
        layout.rooms.forEach { room ->
            val r = room.rect
            paint.color = if (room.name.contains("Bedroom", true)) Color.rgb(55, 116, 170)
            else if (room.name.contains("Kitchen", true)) Color.rgb(190, 120, 60)
            else if (room.name.contains("Bathroom", true)) Color.rgb(70, 150, 160)
            else Color.rgb(125, 125, 125)
            canvas.drawRect(offset + r.x * scale, offset + r.y * scale,
                offset + r.right * scale, offset + r.bottom * scale, paint)
            canvas.drawText("${room.name} (${r.width.toInt()}x${r.height.toInt()} ft)",
                offset + r.x * scale + 8f, offset + r.y * scale + 28f, label)
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "${design.title}-${design.id}.png")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES)
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return uri.toString()
    }

    fun exportPdf(context: Context, design: HouseDesign): String? {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas
        val title = Paint().apply { textSize = 22f; isFakeBoldText = true }
        val body = Paint().apply { textSize = 12f }
        canvas.drawText(design.title, 40f, 50f, title)
        canvas.drawText("Plot: ${design.requirements.plotWidthFeet.toInt()} x ${design.requirements.plotLengthFeet.toInt()} ft", 40f, 80f, body)
        canvas.drawText("Vastu score: ${design.vastu.score}/100", 40f, 105f, body)
        var y = 140f
        design.floors.forEach { floor ->
            canvas.drawText(floor.name, 40f, y, title)
            y += 25f
            floor.rooms.forEach { room ->
                val r = room.rect
                canvas.drawText("${room.name}: ${r.width.toInt()} x ${r.height.toInt()} ft (${r.area.toInt()} sq ft)", 50f, y, body)
                y += 18f
            }
        }
        document.finishPage(page)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "${design.title}-${design.id}.pdf")
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { document.writeTo(it) }
        document.close()
        return uri.toString()
    }
}
