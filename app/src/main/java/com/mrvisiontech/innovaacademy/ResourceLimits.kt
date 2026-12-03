package com.mrvisiontech.innovaacademy

import java.io.InputStream
import java.io.ByteArrayOutputStream

internal fun readBoundedBytes(input: InputStream, limit: Int): ByteArray {
    require(limit > 0)
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        require(count <= limit - out.size()) { "Response exceeds size limit" }
        out.write(buffer, 0, count)
    }
    return out.toByteArray()
}

internal fun previewSampleSize(width: Int, height: Int, limit: Int): Int {
    require(width > 0 && height > 0 && limit > 0) { "Invalid image dimensions" }
    var sample = 1
    while ((maxOf(width, height).toLong() + sample - 1) / sample > limit) {
        require(sample <= Int.MAX_VALUE / 2) { "Image dimensions exceed limit" }
        sample *= 2
    }
    return sample
}
