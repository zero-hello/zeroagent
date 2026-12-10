package me.rerere.zeroagent.ui.designsystem.glass

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class ZeroGlassHardwareTest {
    @Test
    fun liftedLensWarpsItsInputAndPreservesTransparentPixels() {
        val content = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        try {
            Canvas(content).drawRect(24f, 16f, 38f, 80f, Paint().apply { color = 0xfff3d185.toInt() })
            val lens = RuntimeShader(ZERO_ADAPTIVE_LUMINANCE).apply {
                setInputShader("content", BitmapShader(content, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
                setFloatUniform("lightSurface", 0f)
                setFloatUniform("amount", 0f)
                setFloatUniform("extent", 96f, 96f)
                setFloatUniform("capturePadding", 0f)
                setFloatUniform("dispersion", 1.39f)
                setFloatUniform("specular", .57f)
            }
            fun render(lift: Float): Bitmap {
                lens.setFloatUniform("lift", lift)
                val picture = Picture()
                picture.beginRecording(96, 96)
                    .drawRect(0f, 0f, 96f, 96f, Paint().apply { shader = lens })
                picture.endRecording()
                val hardware = Bitmap.createBitmap(picture, 96, 96, Bitmap.Config.HARDWARE)
                return try { hardware.copy(Bitmap.Config.ARGB_8888, false) } finally { hardware.recycle() }
            }
            val resting = render(0f)
            try {
                val lifted = render(1f)
                try {
                    assertFalse(resting.sameAs(lifted))
                    assertEquals(0, lifted.getPixel(48, 48) ushr 24)
                } finally { lifted.recycle() }
            } finally { resting.recycle() }
        } finally { content.recycle() }
    }
}
