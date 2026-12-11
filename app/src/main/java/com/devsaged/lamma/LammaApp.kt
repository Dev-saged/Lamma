package com.devsaged.lamma

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.devsaged.lamma.data.db.LammaDatabase
import com.devsaged.lamma.data.prefs.SettingsStore
import com.devsaged.lamma.data.repo.BackupRepository
import com.devsaged.lamma.data.repo.GameRepository
import com.devsaged.lamma.sound.SoundManager

class LammaApp : Application() {
    val database: LammaDatabase by lazy { LammaDatabase.get(this) }
    val gameRepository: GameRepository by lazy { GameRepository(database) }
    val backupRepository: BackupRepository by lazy { BackupRepository(this, database) }
    val settings: SettingsStore by lazy { SettingsStore(this) }
    val soundManager: SoundManager by lazy { SoundManager(this) }
    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.Main).launch { soundManager.initialize() }
    }
}
