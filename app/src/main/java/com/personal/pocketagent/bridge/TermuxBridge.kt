package com.personal.pocketagent.bridge

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

object TermuxBridge {
    private const val TERMUX_PACKAGE = "com.termux"
    private const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
    private const val SERVICE_RUN_COMMAND = "com.termux.app.RunCommandService"

    private const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
    private const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
    private const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
    private const val EXTRA_SESSION_ACTION = "com.termux.RUN_COMMAND_SESSION_ACTION"

    fun isTermuxInstalled(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    TERMUX_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun runBashCommand(
        context: Context,
        bashCommand: String,
        background: Boolean = false
    ): Result<String> {
        if (!isTermuxInstalled(context)) {
            return Result.failure(
                IllegalStateException("Official Termux app is not installed. Install Termux from F-Droid or GitHub first.")
            )
        }
        return try {
            val intent = Intent(ACTION_RUN_COMMAND).apply {
                setClassName(TERMUX_PACKAGE, SERVICE_RUN_COMMAND)
                putExtra(EXTRA_COMMAND_PATH, "/data/data/com.termux/files/usr/bin/bash")
                putExtra(EXTRA_ARGUMENTS, arrayOf("-lc", bashCommand))
                putExtra(EXTRA_BACKGROUND, background)
                // "0" opens Termux session in foreground so you can see live output
                putExtra(EXTRA_SESSION_ACTION, if (background) "1" else "0")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            Result.success("Sent command to Termux: $bashCommand")
        } catch (e: SecurityException) {
            Result.failure(
                IllegalStateException(
                    "Permission denied by Termux. Add `allow-external-apps=true` in ~/.termux/termux.properties and restart Termux."
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
