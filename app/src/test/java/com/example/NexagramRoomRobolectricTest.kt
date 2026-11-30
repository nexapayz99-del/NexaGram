package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NexagramDatabase
import com.example.data.local.VaultCategory
import com.example.data.local.VaultSourceType
import com.example.data.repository.ChatFolderRepository
import com.example.data.repository.VaultRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NexagramRoomRobolectricTest {

    private lateinit var db: NexagramDatabase
    private lateinit var vaultRepository: VaultRepository
    private lateinit var folderRepository: ChatFolderRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NexagramDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        vaultRepository = VaultRepository(db.vaultMessageDao())
        folderRepository = ChatFolderRepository(db.chatFolderDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `vault archives message with 64 char sha256 hash supports search and clearAll`() = runBlocking {
        vaultRepository.archiveMessage(
            senderName = "Suspicious Account",
            senderHandle = "@fake_support",
            senderTelegramId = "99112233",
            chatTitle = "Direct Support",
            messageBody = "Send your recovery phrase immediately.",
            category = VaultCategory.SCAM_EVIDENCE,
            sourceType = VaultSourceType.PRIVATE_CHAT,
            evidenceNotes = "Impersonating official support",
            originalTimestampMillis = 1_700_000_000_000L,
        )

        val entries = vaultRepository.allEntries.first()
        assertEquals(1, entries.size)
        val saved = entries.first()
        assertEquals(64, saved.contentHashSha256.length)
        assertTrue(saved.contentHashSha256.all { it in '0'..'9' || it in 'a'..'f' })

        val found = vaultRepository.searchEntries("recovery phrase", VaultCategory.SCAM_EVIDENCE).first()
        assertEquals(1, found.size)

        val wrongCategory = vaultRepository.searchEntries("recovery phrase", VaultCategory.RECEIPT).first()
        assertEquals(0, wrongCategory.size)

        vaultRepository.clearAll()
        assertEquals(0, vaultRepository.totalCount.first())
    }

    @Test
    fun `chat folders seed four defaults and protect defaults from deletion`() = runBlocking {
        folderRepository.ensureDefaultFolders()
        val defaults = folderRepository.folders.first()
        assertEquals(4, defaults.size)

        val defaultId = defaults.first().id
        folderRepository.deleteCustomFolder(defaultId)
        assertEquals(4, folderRepository.folders.first().size)

        val customId = folderRepository.createCustomFolder("Work VIP", includeMuted = false)
        assertEquals(5, folderRepository.folders.first().size)

        folderRepository.deleteCustomFolder(customId)
        assertEquals(4, folderRepository.folders.first().size)
    }
}
