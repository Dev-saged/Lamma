package com.devsaged.lamma

import android.Manifest
import android.content.pm.PackageManager
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.devsaged.lamma.data.prefs.SettingsStore
import com.devsaged.lamma.domain.model.GameFamily
import com.devsaged.lamma.domain.model.SeatAssignment
import com.devsaged.lamma.domain.rules.RulePresets
import com.devsaged.lamma.domain.trix.TrixContract
import com.devsaged.lamma.domain.trix.TrixDealEntry
import com.devsaged.lamma.domain.trix.TrixRules
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AndroidSmokeTest {
    private val app get() = InstrumentationRegistry.getInstrumentation()
        .targetContext.applicationContext as LammaApp

    @Test fun launchesWithArabicAndEnglishResources() {
        @Suppress("DEPRECATION")
        val permissions = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty()
        assertFalse(Manifest.permission.INTERNET in permissions)
        try {
            for ((language, direction) in listOf(
                SettingsStore.AppLanguage.AR to View.LAYOUT_DIRECTION_RTL,
                SettingsStore.AppLanguage.EN to View.LAYOUT_DIRECTION_LTR,
            )) {
                runBlocking { app.settings.setLanguage(language) }
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    scenario.onActivity { activity ->
                        assertEquals(direction, activity.resources.configuration.layoutDirection)
                        assertEquals(if (language == SettingsStore.AppLanguage.AR) "لَمَّة" else "LAMMA",
                            activity.getString(R.string.app_name))
                    }
                }
            }
        } finally {
            runBlocking { app.settings.setLanguage(SettingsStore.AppLanguage.AR) }
        }
    }

    @Test fun scoreAndUndoRedoUseAndroidStorage() = runBlocking {
        val repo = app.gameRepository
        val rules = repo.json.encodeToString(TrixRules.serializer(), RulePresets.trixNormal())
        val seats = SeatAssignment((1..4).map { "Test $it ${UUID.randomUUID()}" })
        val session = repo.createSession("TRIX_NORMAL", GameFamily.TRIX, rules, seats,
            openingBalances = listOf(10, 0, 0, -10))
        assertTrue(repo.recordTrixDeal(checkNotNull(repo.session(session)),
            TrixDealEntry(setOf(TrixContract.LTOOSH), tricks = listOf(2, 4, 3, 4))).isValid)
        assertEquals(listOf(-20, -60, -45, -70), repo.totals(session))
        assertTrue(repo.undo(checkNotNull(repo.session(session))))
        assertEquals(listOf(10, 0, 0, -10), repo.totals(session))
        assertTrue(repo.redo(checkNotNull(repo.session(session))))
        assertEquals(listOf(-20, -60, -45, -70), repo.totals(session))
    }
}
