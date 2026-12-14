package com.panafixed.gh5.protocol

import java.awt.image.BufferedImage
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class CompressionTests {
    @Test
    fun noisyPhotoFitsOneMegabyte() = runBlocking {
        val dir = Files.createTempDirectory("pana-photo").toFile()
        try {
            val source = dir.resolve("photo.png")
            val output = dir.resolve("small.jpg")
            val noise = Random(42)
            val photo = BufferedImage(1600, 1200, BufferedImage.TYPE_INT_RGB)
            for (y in 0 until photo.height) {
                for (x in 0 until photo.width) photo.setRGB(x, y, noise.nextInt())
            }
            ImageIO.write(photo, "png", source)
            val result = MediaCompressor.compressImage(source.path, output.path, ExportPreset.custom(1))
            assertTrue(result.success, result.note)
            assertTrue(output.length() in 1L..1_000_000L)
            assertEquals(output.length(), result.outputBytes)
            assertNotNull(ImageIO.read(output))
            assertTrue(source.length() > 1_000_000L)
        } finally {
            dir.deleteRecursively()
        }
        Unit
    }
}
