package com.awracyber.play.presentation.tv

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.awracyber.play.data.remote.update.AppUpdateInfo
import com.awracyber.play.data.remote.update.GitHubUpdateChecker
import com.awracyber.play.domain.repository.SettingsRepository
import com.awracyber.play.presentation.player.PlaybackManager
import com.awracyber.play.presentation.player.service.AwraMediaSessionService
import com.awracyber.play.presentation.theme.AppColorTheme
import com.awracyber.play.presentation.theme.AwraCyberPlayTheme
import com.awracyber.play.presentation.theme.CyberSurface
import com.awracyber.play.presentation.theme.NeonCyan
import com.awracyber.play.presentation.theme.TextPrimary
import com.awracyber.play.presentation.theme.TextSecondary
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class TvMainActivity : ComponentActivity() {

    @Inject lateinit var playbackManager: PlaybackManager
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var updateChecker: GitHubUpdateChecker

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestTvPermissions()

        setContent {
            val settings by settingsRepository.settings.collectAsState(initial = null)
            AwraCyberPlayTheme(themeName = settings?.appThemeName ?: AppColorTheme.CYBER_NEON.name) {
                var showSplash by remember { mutableStateOf(true) }
                var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
                var isDownloadingUpdate by remember { mutableStateOf(false) }
                var updateProgress by remember { mutableStateOf(0f) }
                val scope = rememberCoroutineScope()

                LaunchedEffect(Unit) {
                    updateChecker.checkForUpdate().getOrNull()?.let { info ->
                        availableUpdate = info
                    }
                }

                TvMainShell(
                    playbackManager = playbackManager,
                    onExitApp = {
                        playbackManager.pause()
                        stopService(Intent(this@TvMainActivity, AwraMediaSessionService::class.java))
                        finishAndRemoveTask()
                    }
                )

                TvSplashOverlay(
                    visible = showSplash,
                    onFinished = { showSplash = false }
                )

                availableUpdate?.let { info ->
                    AlertDialog(
                        onDismissRequest = { if (!isDownloadingUpdate) availableUpdate = null },
                        containerColor = CyberSurface,
                        title = { Text("Update Tersedia v${info.latestVersion}", color = NeonCyan) },
                        text = {
                            androidx.compose.foundation.layout.Column {
                                Text(info.releaseNotes.take(400), color = TextPrimary, fontSize = 13.sp)
                                if (isDownloadingUpdate) {
                                    LinearProgressIndicator(progress = { updateProgress })
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = !isDownloadingUpdate,
                                onClick = {
                                    isDownloadingUpdate = true
                                    scope.launch {
                                        updateChecker.downloadAndInstallApk(info.apkDownloadUrl) { p ->
                                            updateProgress = p
                                        }
                                        isDownloadingUpdate = false
                                        availableUpdate = null
                                    }
                                }
                            ) {
                                Text("Update Sekarang", color = NeonCyan)
                            }
                        },
                        dismissButton = {
                            if (!isDownloadingUpdate) {
                                TextButton(onClick = { availableUpdate = null }) {
                                    Text("Nanti", color = TextSecondary)
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    private fun requestTvPermissions() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (perms.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, perms.toTypedArray(), 2001)
        }
    }
}
