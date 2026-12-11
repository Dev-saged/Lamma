package com.devsaged.lamma

import android.Manifest
import android.content.pm.PackageManager
import android.view.View
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import java.io.File
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import com.devsaged.lamma.data.prefs.SettingsStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = LammaApp::class, qualifiers = "w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LaunchRuntimeTest {
    @Test fun `launches with both configured languages without internet permission`() {
        val app = RuntimeEnvironment.getApplication() as LammaApp
        @Suppress("DEPRECATION")
        val requested = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty()
        assertFalse(Manifest.permission.INTERNET in requested)
        for ((language, direction) in listOf(
            SettingsStore.AppLanguage.AR to View.LAYOUT_DIRECTION_RTL,
            SettingsStore.AppLanguage.EN to View.LAYOUT_DIRECTION_LTR,
        )) {
            runBlocking { app.settings.setLanguage(language) }
            Robolectric.buildActivity(MainActivity::class.java).use { controller ->
                val main = controller.setup().get()
                assertEquals(direction, main.resources.configuration.layoutDirection)
                val proofDir = System.getProperty("lamma.proof")
                if (proofDir != null) {
                    shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(300))
                    val view = main.window.decorView
                    val width = 786
                    val height = 1704
                    view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                    view.layout(0, 0, width, height)
                    shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(200))
                    val rendered = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(rendered))
                    val file = File(proofDir, "lamma-home-${language.name.lowercase()}.png")
                    file.outputStream().use { rendered.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    rendered.recycle()
                }
            }
        }
    }
}
