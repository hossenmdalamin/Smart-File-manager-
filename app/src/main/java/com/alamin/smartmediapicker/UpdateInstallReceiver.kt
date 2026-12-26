package com.alamin.smartmediapicker

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.content.IntentCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException

sealed class UpdateInstallEvent {
    data class PendingUserAction(val confirmIntent: Intent) : UpdateInstallEvent()
    data object Success : UpdateInstallEvent()
    data class Cancelled(val message: String) : UpdateInstallEvent()
    data class Failed(val message: String) : UpdateInstallEvent()
}

object UpdateInstallEvents {
    private val _events = MutableSharedFlow<UpdateInstallEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UpdateInstallEvent> = _events.asSharedFlow()

    fun emit(event: UpdateInstallEvent) {
        _events.tryEmit(event)
    }
}

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val rawMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java,
                )
                if (confirmIntent != null) {
                    UpdateInstallEvents.emit(UpdateInstallEvent.PendingUserAction(confirmIntent))
                } else {
                    UpdateInstallEvents.emit(
                        UpdateInstallEvent.Failed("Android could not open the installation confirmation dialog.")
                    )
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                UpdateInstallEvents.emit(UpdateInstallEvent.Success)
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                UpdateInstallEvents.emit(
                    UpdateInstallEvent.Cancelled("Installation was cancelled in Android's package installer.")
                )
            }
            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                UpdateInstallEvents.emit(
                    UpdateInstallEvent.Failed(
                        "Package or signing certificate conflict: this APK cannot update the installed app." +
                            detailSuffix(rawMessage)
                    )
                )
            }
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                UpdateInstallEvents.emit(
                    UpdateInstallEvent.Failed("This APK is incompatible with your device." + detailSuffix(rawMessage))
                )
            }
            PackageInstaller.STATUS_FAILURE_INVALID -> {
                UpdateInstallEvents.emit(
                    UpdateInstallEvent.Failed("Android rejected this APK as invalid." + detailSuffix(rawMessage))
                )
            }
            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                UpdateInstallEvents.emit(
                    UpdateInstallEvent.Failed("Not enough storage space to install this update.")
                )
            }
            PackageInstaller.STATUS_FAILURE_BLOCKED -> {
                UpdateInstallEvents.emit(
                    UpdateInstallEvent.Failed("Installation was blocked by Android security settings." + detailSuffix(rawMessage))
                )
            }
            else -> {
                UpdateInstallEvents.emit(
                    UpdateInstallEvent.Failed("Installation failed." + detailSuffix(rawMessage))
                )
            }
        }
    }

    private fun detailSuffix(message: String): String =
        if (message.isNotBlank()) " ($message)" else ""
}

object UpdateSessionInstaller {

    suspend fun startInstallSession(context: Context, apkFile: File): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!apkFile.isFile || apkFile.length() <= 0L) {
                    throw IOException("Verified update APK is missing.")
                }
                val installer = context.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(context.packageName)
                    setSize(apkFile.length())
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
                    }
                }
                val sessionId = installer.createSession(params)
                val session = installer.openSession(sessionId)
                try {
                    FileInputStream(apkFile).buffered().use { input ->
                        session.openWrite("update.apk", 0L, apkFile.length()).use { output ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                            }
                            session.fsync(output)
                        }
                    }
                    val callbackIntent = Intent(context, UpdateInstallReceiver::class.java).apply {
                        setPackage(context.packageName)
                    }
                    var flags = PendingIntent.FLAG_UPDATE_CURRENT
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        flags = flags or PendingIntent.FLAG_MUTABLE
                    }
                    val pendingIntent = PendingIntent.getBroadcast(context, sessionId, callbackIntent, flags)
                    session.commit(pendingIntent.intentSender)
                    sessionId
                } catch (error: Exception) {
                    session.abandon()
                    throw error
                } finally {
                    session.close()
                }
            }
        }
}
