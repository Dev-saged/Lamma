package com.devsaged.lamma.ui.settings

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
                        onClick = { scope.launch { app.settings.setLanguage(SettingsStore.AppLanguage.AR) } },
                        label = { Text(stringResource(R.string.lang_ar)) })
                    FilterChip(selected = language == SettingsStore.AppLanguage.EN,
                        onClick = { scope.launch { app.settings.setLanguage(SettingsStore.AppLanguage.EN) } },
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
