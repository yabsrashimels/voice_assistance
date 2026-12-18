package com.example.utils

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.example.domain.SupportedApp

interface AppLaunchController {
    fun launch(app: SupportedApp): Boolean
}

class AppLauncher(private val context: Context) : AppLaunchController {

    override fun launch(app: SupportedApp): Boolean {
        if (app == SupportedApp.SETTINGS) {
            return startSafely(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }

        val pm = context.packageManager

        // First try known package names explicitly declared in <queries>
        for (pkg in app.candidatePackages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (startSafely(launchIntent)) return true
            }
        }

        // Fallback category intents for Calculator & Chrome/Browser
        val categoryIntent = when (app) {
            SupportedApp.CALCULATOR -> Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_CALCULATOR)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            SupportedApp.CHROME -> Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_BROWSER)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            else -> null
        }

        if (categoryIntent != null && categoryIntent.resolveActivity(pm) != null) {
            return startSafely(categoryIntent)
        }

        return false
    }

    private fun startSafely(intent: Intent): Boolean {
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
