package com.phresq.vanguard.data.emergency

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** Offline Family QR Code Card from encrypted Medical ID vault. */
object QrCard {
    fun encode(payload: String, size: Int = 512): Bitmap? = try {
        val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, size, size, hints)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
        for (x in 0 until size) for (y in 0 until size) {
            bmp.setPixel(x, y, if (matrix[x, y]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt())
        }
        bmp
    } catch (_: Exception) { null }

    fun medicalPayload(name: String, blood: String, allergies: String, meds: String, contact: String): String =
        "PH-RESQ MEDICAL ID|N:$name|B:$blood|A:$allergies|M:$meds|C:$contact"
}
