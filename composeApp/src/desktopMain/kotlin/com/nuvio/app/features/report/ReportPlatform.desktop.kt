package com.nuvio.app.features.report

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Frame
import java.awt.Image
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.Robot
import java.awt.Window
import java.awt.image.BufferedImage
import java.awt.image.MultiResolutionImage
import java.io.ByteArrayOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.swing.RootPaneContainer
import kotlin.math.max

internal actual object ReportPlatform {
    /** The app's window as it is on screen: the player is not Compose, so only a screen grab has it. */
    actual suspend fun screenshot(): ByteArray? = withContext(Dispatchers.IO) {
        val area = reportWindow()?.contentOnScreen() ?: return@withContext null
        jpeg(Robot().createMultiResolutionScreenCapture(area).sharpest())
    }
}

/** The app's main window: the biggest one showing. */
internal fun reportWindow(): Window? =
    Frame.getFrames().filter { it.isShowing && it.extendedState and Frame.ICONIFIED == 0 }.maxByOrNull { it.width.toLong() * it.height }

/** Without the title bar, whose buttons keep working while the form is open. */
internal fun Window.contentOnScreen(): Rectangle? = runCatching {
    val content = (this as? RootPaneContainer)?.contentPane ?: this
    Rectangle(content.locationOnScreen, content.size).takeIf { it.width > 0 && it.height > 0 }
}.getOrNull()

private fun MultiResolutionImage.sharpest(): Image = resolutionVariants.maxBy { it.getWidth(null) }

private fun jpeg(image: Image): ByteArray {
    val width = image.getWidth(null)
    val height = image.getHeight(null)
    val scale = (1280.0 / max(width, height)).coerceAtMost(1.0)
    val small = BufferedImage((width * scale).toInt(), (height * scale).toInt(), BufferedImage.TYPE_INT_RGB)
    small.createGraphics().apply {
        setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        drawImage(image, 0, 0, small.width, small.height, null)
        dispose()
    }
    val out = ByteArrayOutputStream()
    val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
    ImageIO.createImageOutputStream(out).use { stream ->
        writer.output = stream
        val quality = writer.defaultWriteParam.apply { compressionMode = ImageWriteParam.MODE_EXPLICIT; compressionQuality = 0.72f }
        writer.write(null, IIOImage(small, null, null), quality)
        writer.dispose()
    }
    return out.toByteArray()
}
