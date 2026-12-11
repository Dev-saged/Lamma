package com.devsaged.lamma

import android.Manifest
import com.devsaged.lamma.domain.model.GameFamily
import com.devsaged.lamma.domain.model.SeatAssignment
import com.devsaged.lamma.domain.rules.RulePresets
import com.devsaged.lamma.domain.trix.TrixContract
import com.devsaged.lamma.domain.trix.TrixDealEntry
import com.devsaged.lamma.domain.trix.TrixRules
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
import org.junit.Assume.assumeNotNull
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
                capture(main.window.decorView, "home-${language.name.lowercase()}")
            }
        }
    }

    @Test fun `persists offline scores with non zero opening balances`() {
        val app = RuntimeEnvironment.getApplication() as LammaApp
        runBlocking {
            app.settings.setLanguage(SettingsStore.AppLanguage.AR)
            val repo = app.gameRepository
            val rules = repo.json.encodeToString(TrixRules.serializer(), RulePresets.trixNormal())
            val session = repo.createSession("TRIX_NORMAL", GameFamily.TRIX, rules,
                SeatAssignment(listOf("ريم", "سامي", "آدم", "نور")), openingBalances = listOf(10, 0, 0, -10))
            val result = repo.recordTrixDeal(repo.session(session)!!,
                TrixDealEntry(setOf(TrixContract.LTOOSH), tricks = listOf(2, 4, 3, 4)))
            assertEquals(true, result.isValid)
            assertEquals(listOf(-20, -60, -45, -70), repo.totals(session))
        }
    }

    @Test fun `installs and removes a locally provided commentary pack without internet`() {
        val source = System.getProperty("lamma.privatePack")
        assumeNotNull(source)
        val app = RuntimeEnvironment.getApplication() as LammaApp
        runBlocking {
            val name = File(checkNotNull(source)).inputStream().use { app.soundManager.install(it) }
            assertEquals("Private playback test", name)
            assertEquals(name, app.soundManager.packName())
            app.soundManager.removePack()
            assertEquals(null, app.soundManager.packName())
        }
    }

    private fun capture(view: View, key: String) {
        val proofDir = System.getProperty("lamma.proof") ?: return
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(300))
        val width = 786
        val height = 1704
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(200))
        val rendered = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(rendered))
        File(proofDir, "lamma-$key.png").outputStream().use { rendered.compress(Bitmap.CompressFormat.PNG, 100, it) }
        rendered.recycle()
    }
}
