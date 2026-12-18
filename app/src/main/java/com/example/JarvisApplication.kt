package com.example

import android.app.Application
import com.example.data.CommandHistoryRepository
import com.example.data.SettingsRepository
import com.example.data.db.JarvisDatabase
import com.example.domain.CommandExecutor
import com.example.services.JarvisController
import com.example.utils.AppLauncher
import com.example.utils.ContactsHelper
import com.example.utils.DeviceController

class JarvisApplication : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var historyRepository: CommandHistoryRepository
        private set

    lateinit var jarvisController: JarvisController
        private set

    override fun onCreate() {
        super.onCreate()
        val database = JarvisDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        historyRepository = CommandHistoryRepository(database.commandHistoryDao())

        val contactsHelper = ContactsHelper(this)
        val appLauncher = AppLauncher(this)
        val deviceController = DeviceController(this)
        val commandExecutor = CommandExecutor(
            contactsLookup = contactsHelper,
            appLauncher = appLauncher,
            deviceController = deviceController,
        )

        jarvisController = JarvisController(
            context = this,
            settingsRepository = settingsRepository,
            historyRepository = historyRepository,
            commandExecutor = commandExecutor,
        )
    }
}
