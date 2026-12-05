package com.android.purebilibili.feature.dynamic.components

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.IntSize
import java.awt.Rectangle
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import javax.imageio.ImageReader
import javax.imageio.stream.ImageInputStream
import org.jetbrains.skia.Image as SkiaImage

internal actual class PlatformRegionDecoder actual constructor(filePath: String) {
    private val file = File(filePath)
    private var stream: ImageInputStream? = null
    private var reader: ImageReader? = null
    private var fallbackFullImage: BufferedImage? = null

    actual val size: IntSize

    init {
        val iis = ImageIO.createImageInputStream(file)
        val foundReader = iis?.let { input ->
            val readers = ImageIO.getImageReaders(input)
            if (readers.hasNext()) readers.next() else null
        }
        if (foundReader != null) {
            foundReader.setInput(iis, true, true)
            stream = iis
            reader = foundReader
            size = IntSize(foundReader.getWidth(0), foundReader.getHeight(0))
        } else {
            iis?.close()
            val full = checkNotNull(ImageIO.read(file)) { "Unsupported image region format" }
            fallbackFullImage = full
            size = IntSize(full.width, full.height)
        }
    }

    actual fun decode(request: ImageRegionRequest): ImageBitmap? {
        val bounds = request.bounds
        val left = bounds.left.coerceIn(0, (size.width - 1).coerceAtLeast(0))
        val top = bounds.top.coerceIn(0, (size.height - 1).coerceAtLeast(0))
        val width = (bounds.right - left).coerceIn(1, (size.width - left).coerceAtLeast(1))
        val height = (bounds.bottom - top).coerceIn(1, (size.height - top).coerceAtLeast(1))
        val sample = request.sampleSize.coerceAtLeast(1)

        val activeReader = reader
        val decoded: BufferedImage? = if (activeReader != null) {
            synchronized(this) {
                val param = activeReader.defaultReadParam.apply {
                    sourceRegion = Rectangle(left, top, width, height)
                    setSourceSubsampling(sample, sample, 0, 0)
                }
                activeReader.read(0, param)
            }
        } else {
            val full = fallbackFullImage ?: return null
            val sub = full.getSubimage(left, top, width, height)
            if (sample <= 1) {
                sub
            } else {
                val outW = (width / sample).coerceAtLeast(1)
                val outH = (height / sample).coerceAtLeast(1)
                val scaled = BufferedImage(outW, outH, BufferedImage.TYPE_INT_ARGB)
                val g = scaled.createGraphics()
                try {
                    g.drawImage(sub, 0, 0, outW, outH, null)
                } finally {
                    g.dispose()
                }
                scaled
            }
        }
        val image = decoded ?: return null
        val baos = ByteArrayOutputStream()
        ImageIO.write(image, "png", baos)
        return SkiaImage.makeFromEncoded(baos.toByteArray()).toComposeImageBitmap()
    }

    actual fun close() {
        runCatching { reader?.dispose() }
        runCatching { stream?.close() }
        reader = null
        stream = null
        fallbackFullImage = null
    }
}
