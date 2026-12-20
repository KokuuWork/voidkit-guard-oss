package org.voidkit.guard.client.capture

import net.minecraft.client.Minecraft
import net.minecraft.client.Screenshot
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/** 只读取当前游戏渲染目标。不取桌面像素，不依赖窗口的显示器、遮挡或缩放。 */
object ScreenCapturer {
    fun capture(maxW: Int, maxH: Int): ByteArray? = runCatching {
        val mc = Minecraft.getInstance()
        if (!mc.isSameThread || mc.level == null || maxW <= 0 || maxH <= 0) return null
        Screenshot.takeScreenshot(mc.mainRenderTarget).use { shot ->
            val bytes = shot.asByteArray()
            if (shot.width <= maxW && shot.height <= maxH) return bytes
            val src = ImageIO.read(bytes.inputStream()) ?: return null
            val out = ByteArrayOutputStream()
            if (!ImageIO.write(scale(src, maxW, maxH), "png", out)) return null
            out.toByteArray()
        }
    }.getOrNull()

    private fun scale(img: BufferedImage, maxW: Int, maxH: Int): BufferedImage {
        val w = img.width
        val h = img.height
        if (w <= maxW && h <= maxH) return img
        val scale = minOf(maxW.toDouble() / w, maxH.toDouble() / h)
        val nw = (w * scale).toInt().coerceAtLeast(1)
        val nh = (h * scale).toInt().coerceAtLeast(1)
        val out = BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        g.drawImage(img.getScaledInstance(nw, nh, java.awt.Image.SCALE_SMOOTH), 0, 0, null)
        g.dispose()
        return out
    }
}
