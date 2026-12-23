package com.mymoney.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.platform.app.InstrumentationRegistry
import com.mymoney.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrandResourceTest {
  @Test fun launcherAndAvatarRenderWithTheSameArtwork() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    for (id in listOf(R.mipmap.ic_launcher, R.mipmap.ic_launcher_round, R.drawable.my_money_avatar)) {
      val artwork = checkNotNull(context.getDrawable(id))
      if (id != R.drawable.my_money_avatar) assertTrue(artwork is AdaptiveIconDrawable)
      val pixels = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888)
      artwork.setBounds(0, 0, 144, 144)
      artwork.draw(Canvas(pixels))
      // Check the teal backdrop, the upper gold coin, and the absence of a white outer frame.
      val teal = pixels.getPixel(72, 6)
      assertEquals(255, Color.alpha(teal))
      assertTrue(Color.green(teal) > Color.red(teal))
      val gold = pixels.getPixel(82, 26)
      assertTrue(Color.red(gold) > 200 && Color.red(gold) > Color.blue(gold))
    }
  }
}
