package com.lagradost.cloudstream3.ui.settings

import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import com.lagradost.cloudstream3.BuildConfig
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.CommonActivity.showToast
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.mvvm.logError
import com.lagradost.cloudstream3.ui.settings.logcat.LogcatDialog
import com.lagradost.cloudstream3.utils.AppDebug
import com.lagradost.cloudstream3.utils.Coroutines.ioSafe
import com.lagradost.cloudstream3.utils.Coroutines.runOnMainThread
import com.lagradost.cloudstream4.rememberAppSettings
import com.mihon.presentation.settings.Preference
import com.mihon.presentation.settings.SearchableSettings
import com.mihon.presentation.settings.collectAsState
import kotlinx.collections.immutable.persistentListOf
import java.io.File

object SettingsDebugScreen : SearchableSettings {
    @Composable
    override fun getTitleRes(): String = stringResource(R.string.title_debug)

    @Composable
    override fun getPreferences(): List<Preference> {
        val settings = rememberAppSettings()
        val debugMode by settings.debug.debugMode.collectAsState()
        var showLogcat by remember { mutableStateOf(false) }

        // Debug logging is opt-in: keep AppDebug in sync with the switch here, and with
        // the stored value on startup (CloudStreamApp).
        LaunchedEffect(debugMode) {
            AppDebug.isDebug = debugMode || BuildConfig.DEBUG
        }

        if (showLogcat) {
            LogcatDialog(dismiss = { showLogcat = false })
        }

        fun shareFile(file: File, subject: String) {
            // An Activity context can startActivity directly; the Application context
            // needs FLAG_ACTIVITY_NEW_TASK or the chooser throws AndroidRuntimeException.
            val act = com.lagradost.cloudstream3.CommonActivity.activity
            val ctx = act ?: CloudStreamApp.context ?: return
            runOnMainThread {
                try {
                    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.provider", file)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, subject)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        if (act == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    ctx.startActivity(Intent.createChooser(send, ctx.getString(R.string.share_logs)))
                } catch (t: Throwable) {
                    logError(t)
                    showToast(t.message ?: t.javaClass.simpleName)
                }
            }
        }

        fun shareLogs() {
            val ctx = CloudStreamApp.context ?: return
            ioSafe {
                try {
                    val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-v", "time"))
                    val logs = process.inputStream.bufferedReader().use { it.readText() }
                    process.waitFor()
                    val text = buildString {
                        appendLine("CloudStream debug log")
                        appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                        appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                        appendLine()
                        append(logs)
                    }
                    val file = File(ctx.cacheDir, "cloudstream_debug_log.txt")
                    file.writeText(text)
                    shareFile(file, "CloudStream debug log")
                } catch (t: Throwable) {
                    logError(t)
                }
            }
        }

        fun shareLastCrash() {
            val ctx = CloudStreamApp.context ?: return
            ioSafe {
                try {
                    val file = ctx.filesDir.resolve("last_error")
                    if (!file.exists() || file.length() == 0L) {
                        runOnMainThread { showToast(R.string.no_crash_logs) }
                        return@ioSafe
                    }
                    shareFile(file, "CloudStream crash report")
                } catch (t: Throwable) {
                    logError(t)
                }
            }
        }

        return persistentListOf(
            Preference.PreferenceGroup(
                title = stringResource(R.string.title_debug),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        title = stringResource(R.string.debug_mode),
                        subtitle = stringResource(R.string.debug_mode_des),
                        icon = painterResource(R.drawable.ic_baseline_developer_mode_24),
                        preference = settings.debug.debugMode,
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(R.string.view_logcat),
                        subtitle = stringResource(R.string.view_logcat_des),
                        icon = painterResource(R.drawable.mobile_code_24px),
                        onClick = {
                            showLogcat = true
                        }
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(R.string.share_logs),
                        subtitle = stringResource(R.string.share_logs_des),
                        icon = painterResource(R.drawable.baseline_network_ping_24),
                        onClick = {
                            shareLogs()
                        }
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(R.string.share_last_crash),
                        subtitle = stringResource(R.string.share_last_crash_des),
                        icon = painterResource(R.drawable.restore_page_24px),
                        onClick = {
                            shareLastCrash()
                        }
                    ),
                )
            )
        )
    }
}
