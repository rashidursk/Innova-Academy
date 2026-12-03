package com.mrvisiontech.smartnotes

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

object BengaliOcr {
    @Synchronized fun read(context: Context, uri: Uri): String {
        val root = File(context.filesDir, "ocr_models")
        val folder = File(root, "tessdata").apply { mkdirs() }
        val model = File(folder, "ben.traineddata")
        if (!model.exists() || model.length() == 0L) {
            val temp = File(folder, "ben.tmp")
            context.assets.open("tessdata/ben.traineddata").use { input -> temp.outputStream().use { input.copyTo(it) } }
            check(temp.renameTo(model)) { "Cannot install Bengali OCR model" }
        }
        val bitmap = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val largest = maxOf(info.size.width, info.size.height)
                if (largest > 3000) decoder.setTargetSampleSize((largest + 2999) / 3000)
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 3000) sample *= 2
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: error("Cannot decode image")
        }
        val api = TessBaseAPI()
        try {
            check(api.init(root.absolutePath, "ben")) { "Cannot initialize Bengali OCR" }
            api.setImage(bitmap)
            return api.getUTF8Text() ?: ""
        } finally {
            api.recycle()
            bitmap.recycle()
        }
    }
}
