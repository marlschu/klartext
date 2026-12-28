package dev.marlschu.klartext

import android.app.Activity
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher

object AssistantRole {

    private val settingsActions = listOf(
        Settings.ACTION_VOICE_INPUT_SETTINGS,
        Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,
        Settings.ACTION_SETTINGS,
    )

    fun isHeld(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val manager = context.getSystemService(RoleManager::class.java) ?: return false
        return manager.isRoleHeld(RoleManager.ROLE_ASSISTANT)
    }

    fun request(launcher: ActivityResultLauncher<Intent>): Boolean =
        launchFirstAvailable { intent -> launcher.launch(intent) }

    fun openSettings(context: Context): Boolean =
        launchFirstAvailable { intent ->
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }

    private fun launchFirstAvailable(launch: (Intent) -> Unit): Boolean {
        for (action in settingsActions) {
            try {
                launch(Intent(action))
                return true
            } catch (_: ActivityNotFoundException) {
                continue
            } catch (_: SecurityException) {
                continue
            }
        }
        return false
    }
}
