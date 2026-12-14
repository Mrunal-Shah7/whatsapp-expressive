package com.xenostar.zapfast.core.designsystem.icons

import android.graphics.drawable.VectorDrawable
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AC-9 (spec 005): all 143 icons (139, change 007's two and change 019's two) exist, outlined and filled, and load
 * as vectors.
 */
@RunWith(AndroidJUnit4::class)
class IconsTest {
    @Test
    fun everyIconLoadsInBothForms() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val icons =
            ZapIcons::class.java.declaredFields
                .filter { it.type == ZapIcon::class.java }
                .map {
                    it.isAccessible = true
                    it.name to it.get(ZapIcons) as ZapIcon
                }
        assertEquals(143, icons.size)
        for ((name, icon) in icons) {
            for (id in listOf(icon.outlined, icon.filled)) {
                assertTrue("$name ($id)", ContextCompat.getDrawable(context, id) is VectorDrawable)
            }
        }
    }
}
