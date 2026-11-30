package com.example

import android.app.Application
import com.example.data.local.NexagramDatabase
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.ChatFolderRepository
import com.example.data.repository.LocalStorageInspector
import com.example.data.repository.VaultRepository
import com.example.data.telegram.Phase2TdLibGateway
import com.example.data.telegram.TdLibEngine
import com.example.data.telegram.TdLibGateway
import com.example.data.telegram.TdLibKeyStore
import com.example.data.telegram.TelegramClient

class AppContainer(application: Application) {
    private val database: NexagramDatabase = NexagramDatabase.getInstance(application)
    private val tdLibKeyStore: TdLibKeyStore = TdLibKeyStore(application)

    val preferencesRepository: PreferencesRepository = PreferencesRepository(application)
    val vaultRepository: VaultRepository = VaultRepository(database.vaultMessageDao())
    val chatFolderRepository: ChatFolderRepository = ChatFolderRepository(database.chatFolderDao())
    val localStorageInspector: LocalStorageInspector = LocalStorageInspector(application)
    val tdLibGateway: TdLibGateway = Phase2TdLibGateway()
    val telegramClient: TelegramClient = TelegramClient.getInstance(
        context = application,
        keyStore = tdLibKeyStore,
    )
    val tdLibEngine: TdLibEngine = TdLibEngine(
        telegramClient = telegramClient,
        accountDao = database.telegramAccountDao(),
    )
}

class NexagramApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
