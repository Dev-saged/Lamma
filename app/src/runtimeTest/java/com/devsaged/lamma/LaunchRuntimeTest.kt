package com.devsaged.lamma

import android.Manifest
import android.content.pm.PackageManager
import android.view.View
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
@Config(sdk = [34], application = LammaApp::class)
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
            }
        }
    }
}
