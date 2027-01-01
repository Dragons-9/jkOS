package com.jkos.app.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchPinQueueTest {

    private val sampleEntries = listOf(
        DoomIconEntry("dock_01", "Téléphone", "Dock", "Communication", listOf("com.dialer"), 1),
        DoomIconEntry("dock_02", "WhatsApp", "Dock", "Communication", listOf("com.whatsapp"), 2),
        DoomIconEntry("dock_03", "Discord", "Dock", "Communication", listOf("com.discord"), 3),
        DoomIconEntry("jeux_01", "Clash Royale", "Jeux", "Jeux", listOf("com.clash"), 4),
        DoomIconEntry("jeux_02", "Roblox", "Jeux", "Jeux", listOf("com.roblox"), 5)
    )

    @Test
    fun buildFolderQueue_returnsOnlyInstalledEntriesInSelectedFolder() {
        val installed = mapOf(
            "dock_01" to "com.dialer",
            "dock_02" to null,
            "dock_03" to "com.discord",
            "jeux_01" to "com.clash",
            "jeux_02" to ""
        )

        val dockQueue = BatchPinQueue.buildFolderQueue(sampleEntries, "Dock", installed)
        assertEquals(listOf("dock_01", "dock_03"), dockQueue.map { it.entry.id })
        assertEquals(listOf("com.dialer", "com.discord"), dockQueue.map { it.packageName })

        val jeuxQueue = BatchPinQueue.buildFolderQueue(sampleEntries, "Jeux", installed)
        assertEquals(listOf("jeux_01"), jeuxQueue.map { it.entry.id })

        val allViaNullFolder = BatchPinQueue.buildFolderQueue(sampleEntries, null, installed)
        assertEquals(listOf("dock_01", "dock_03", "jeux_01"), allViaNullFolder.map { it.entry.id })
    }

    @Test
    fun buildAllInstalledQueue_deduplicatesAndPreservesOrder() {
        val duplicated = sampleEntries + sampleEntries.first()
        val installed = mapOf(
            "dock_01" to "com.dialer",
            "jeux_01" to "com.clash",
            "jeux_02" to "com.roblox"
        )

        val queue = BatchPinQueue.buildAllInstalledQueue(duplicated, installed)
        assertEquals(listOf("dock_01", "jeux_01", "jeux_02"), queue.map { it.entry.id })
    }

    @Test
    fun batchPinSession_tracksPinSkipCompletionAndStopGracefully() {
        val installed = mapOf(
            "dock_01" to "com.dialer",
            "dock_03" to "com.discord",
            "jeux_01" to "com.clash"
        )
        val queue = BatchPinQueue.buildAllInstalledQueue(sampleEntries, installed)
        val session = BatchPinSession(queue, BatchPinMode.ALL_INSTALLED, "Toutes")

        assertTrue(session.isActive)
        assertFalse(session.isCompleted)
        assertEquals(1, session.currentStepNumber)
        assertEquals(3, session.totalCount)
        assertTrue(session.matchesCurrent("dock_01"))
        assertFalse(session.matchesCurrent("dock_03"))

        // Pin item 1 -> advances to item 2
        val afterPin = session.markPinnedAndAdvance()
        assertEquals("dock_03", afterPin?.entry?.id)
        assertEquals(1, session.pinnedCount)
        assertEquals(0, session.skippedCount)
        assertEquals(1, session.completedSteps)
        assertEquals(2, session.currentStepNumber)

        // Skip item 2 -> advances to item 3
        val afterSkip = session.skipAndAdvance()
        assertEquals("jeux_01", afterSkip?.entry?.id)
        assertEquals(1, session.pinnedCount)
        assertEquals(1, session.skippedCount)
        assertEquals(2, session.completedSteps)
        assertEquals(3, session.currentStepNumber)

        // Pin item 3 -> finishes cleanly
        val afterFinal = session.markPinnedAndAdvance()
        assertNull(afterFinal)
        assertFalse(session.isActive)
        assertTrue(session.isCompleted)
        assertEquals(2, session.pinnedCount)
        assertEquals(1, session.skippedCount)
    }

    @Test
    fun batchPinSession_stopCancelsImmediatelyWithoutAdvancing() {
        val installed = mapOf("dock_01" to "com.dialer", "dock_03" to "com.discord")
        val queue = BatchPinQueue.buildAllInstalledQueue(sampleEntries, installed)
        val session = BatchPinSession(queue, BatchPinMode.FOLDER, "Dock")

        session.stop()
        assertFalse(session.isActive)
        assertFalse(session.isCompleted)
        assertNull(session.currentItem)
        assertFalse(session.matchesCurrent("dock_01"))
        assertNull(session.markPinnedAndAdvance())
        assertNull(session.skipAndAdvance())
        assertEquals(0, session.pinnedCount)
        assertEquals(0, session.skippedCount)
    }
}
