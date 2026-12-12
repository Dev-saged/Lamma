package com.devsaged.lamma.ui.settings

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException
import com.devsaged.lamma.data.repo.BackupRepository
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.devsaged.lamma.BuildConfig
import com.devsaged.lamma.LammaApp
import com.devsaged.lamma.R
import com.devsaged.lamma.data.prefs.SettingsStore
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(app: LammaApp, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val activity = LocalContext.current as? Activity
    val language by app.settings.language.collectAsState(initial = SettingsStore.AppLanguage.AR)
    val theme by app.settings.theme.collectAsState(initial = SettingsStore.AppTheme.SYSTEM)
    val commentary by app.settings.commentary.collectAsState(initial = SettingsStore.CommentaryLevel.LIGHT)
    val volume by app.settings.volume.collectAsState(initial = 0.8f)

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_settings)) }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsCard(stringResource(R.string.settings_language)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = language == SettingsStore.AppLanguage.AR,
                        onClick = { scope.launch { app.settings.setLanguage(SettingsStore.AppLanguage.AR); activity?.recreate() } },
                        label = { Text(stringResource(R.string.lang_ar)) })
                    FilterChip(selected = language == SettingsStore.AppLanguage.EN,
                        onClick = { scope.launch { app.settings.setLanguage(SettingsStore.AppLanguage.EN); activity?.recreate() } },
                        label = { Text(stringResource(R.string.lang_en)) })
                }
            }
            SettingsCard(stringResource(R.string.settings_theme)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        SettingsStore.AppTheme.SYSTEM to R.string.theme_system,
                        SettingsStore.AppTheme.LIGHT to R.string.theme_light,
                        SettingsStore.AppTheme.DARK to R.string.theme_dark,
                    ).forEach { (t, label) ->
                        FilterChip(selected = theme == t,
                            onClick = { scope.launch { app.settings.setTheme(t) } },
                            label = { Text(stringResource(label)) })
                    }
                }
            }
            SettingsCard(stringResource(R.string.settings_commentary)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        SettingsStore.CommentaryLevel.OFF to R.string.commentary_off,
                        SettingsStore.CommentaryLevel.LIGHT to R.string.commentary_light,
                        SettingsStore.CommentaryLevel.HEAVY to R.string.commentary_heavy,
                    ).forEach { (c, label) ->
                        FilterChip(selected = commentary == c,
                            onClick = { scope.launch { app.settings.setCommentary(c) } },
                            label = { Text(stringResource(label)) })
                    }
                }
                Text(stringResource(R.string.settings_volume), style = MaterialTheme.typography.bodyMedium)
                Slider(value = volume, onValueChange = {
                    scope.launch { app.settings.setVolume(it) }
                })
            }
            AudioPackControls(app)
            BackupControls(app)
            SettingsCard(stringResource(R.string.settings_about)) {
                Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.settings_offline_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_back))
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun BackupControls(app: LammaApp) {
    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<Int?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                val file = app.backupRepository.export()
                try {
                    withContext(Dispatchers.IO) {
                        val sink = resolver.openOutputStream(uri, "wt") ?: throw IOException()
                        sink.use { out -> file.inputStream().use { it.copyTo(out) } }
                    }
                    status = R.string.backup_exported
                } finally { file.delete() }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { status = R.string.backup_error }
            finally { busy = false }
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                val result = withContext(Dispatchers.IO) {
                    val file = File.createTempFile("lamma-import-", ".json", app.cacheDir)
                    try {
                        val source = resolver.openInputStream(uri) ?: throw IOException()
                        source.use { input -> file.outputStream().use { output ->
                            val bytes = ByteArray(16 * 1024)
                            var total = 0
                            while (true) {
                                val count = input.read(bytes)
                                if (count < 0) break
                                total += count
                                if (total > 25_000_000) throw IOException()
                                output.write(bytes, 0, count)
                            }
                        } }
                        app.backupRepository.restore(file)
                    } finally { file.delete() }
                }
                status = if (result is BackupRepository.RestoreResult.Ok) R.string.backup_imported else R.string.backup_error
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { status = R.string.backup_error }
            finally { busy = false }
        }
    }
    SettingsCard(stringResource(R.string.backup_title)) {
        Text(stringResource(R.string.backup_note))
        OutlinedButton(enabled = !busy, onClick = { export.launch("lamma-backup.json") }) {
            Text(stringResource(R.string.backup_export))
        }
        OutlinedButton(enabled = !busy, onClick = { import.launch(arrayOf("application/json", "text/plain")) }) {
            Text(stringResource(R.string.backup_import))
        }
        status?.let { Text(stringResource(it)) }
    }
}

@Composable
private fun AudioPackControls(app: LammaApp) {
    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    val effects by app.settings.sfxEnabled.collectAsState(initial = true)
    var busy by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { name = withContext(Dispatchers.IO) { app.soundManager.packName() } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true; error = false
            try {
                name = withContext(Dispatchers.IO) {
                    (resolver.openInputStream(uri) ?: throw IOException()).use { app.soundManager.install(it) }
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { error = true }
            finally { busy = false }
        }
    }
    SettingsCard(stringResource(R.string.audio_pack)) {
        Text(name ?: stringResource(R.string.audio_no_pack))
        Text(stringResource(R.string.audio_effects))
        Switch(effects, { value -> scope.launch { app.settings.setSfxEnabled(value) } })
        OutlinedButton(enabled = !busy, onClick = { picker.launch(arrayOf("application/zip", "application/octet-stream")) }) {
            Text(stringResource(R.string.audio_import))
        }
        if (name != null) OutlinedButton(enabled = !busy, onClick = {
            scope.launch {
                busy = true; error = false
                try { app.soundManager.removePack(); name = null }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { error = true }
                finally { busy = false }
            }
        }) { Text(stringResource(R.string.audio_remove)) }
        if (error) Text(stringResource(R.string.audio_error), color = MaterialTheme.colorScheme.error)
    }
}
