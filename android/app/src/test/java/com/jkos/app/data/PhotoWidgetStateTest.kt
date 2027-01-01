package com.jkos.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoWidgetStateTest {

    private class InMemoryStore : PhotoWidgetKeyValueStore {
        val ints = HashMap<String, Int>()
        val bools = HashMap<String, Boolean>()

        override fun contains(key: String): Boolean = ints.containsKey(key) || bools.containsKey(key)
        override fun getInt(key: String, defaultValue: Int): Int = ints[key] ?: defaultValue
        override fun putInt(key: String, value: Int) { ints[key] = value }
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean = bools[key] ?: defaultValue
        override fun putBoolean(key: String, value: Boolean) { bools[key] = value }
        override fun remove(key: String) {
            ints.remove(key)
            bools.remove(key)
        }
    }

    @Test
    fun perWidgetIndex_isCompletelyIndependentAcrossMultipleWidgets() {
        val store = InMemoryStore()
        val poolSize = 24

        // Assign split Iron Man (0) to widget 101 and Doom Mask (1) to widget 102
        PhotoWidgetState.setPhotoIndex(store, appWidgetId = 101, index = 0, poolSize = poolSize)
        PhotoWidgetState.setPhotoIndex(store, appWidgetId = 102, index = 1, poolSize = poolSize)

        // Tap widget 101 twice: ONLY widget 101 advances (0 -> 1 -> 2), widget 102 stays at 1
        assertTrue(PhotoWidgetState.cycleWidgetPhoto(store, appWidgetId = 101, legacyGlobalIndex = 5, poolSize = poolSize))
        assertTrue(PhotoWidgetState.cycleWidgetPhoto(store, appWidgetId = 101, legacyGlobalIndex = 5, poolSize = poolSize))

        assertEquals(2, PhotoWidgetState.resolvePhotoIndex(store, 101, legacyGlobalIndex = 5, poolSize = poolSize))
        assertEquals(1, PhotoWidgetState.resolvePhotoIndex(store, 102, legacyGlobalIndex = 5, poolSize = poolSize))

        // Tap widget 102 once: ONLY widget 102 advances (1 -> 2), widget 101 stays at 2
        assertTrue(PhotoWidgetState.cycleWidgetPhoto(store, appWidgetId = 102, legacyGlobalIndex = 5, poolSize = poolSize))
        assertEquals(2, PhotoWidgetState.resolvePhotoIndex(store, 101, legacyGlobalIndex = 5, poolSize = poolSize))
        assertEquals(2, PhotoWidgetState.resolvePhotoIndex(store, 102, legacyGlobalIndex = 5, poolSize = poolSize))
    }

    @Test
    fun uninitializedWidget_fallsBackCleanlyToLegacyGlobalIndexOnlyUntilSet() {
        val store = InMemoryStore()
        val poolSize = 24

        // No photo_index_201 stored yet -> uses legacyGlobalIndex (7)
        assertEquals(7, PhotoWidgetState.resolvePhotoIndex(store, 201, legacyGlobalIndex = 7, poolSize = poolSize))

        // First cycle persists photo_index_201 = 8, detaching from legacy global index
        assertTrue(PhotoWidgetState.cycleWidgetPhoto(store, 201, legacyGlobalIndex = 7, poolSize = poolSize))
        assertEquals(8, PhotoWidgetState.resolvePhotoIndex(store, 201, legacyGlobalIndex = 0, poolSize = poolSize))
        assertTrue(store.contains("photo_index_201"))
    }

    @Test
    fun lockedWidget_blocksCycleNoOpWhileUnlockedWidgetStillCycles() {
        val store = InMemoryStore()
        val poolSize = 24

        PhotoWidgetState.setPhotoIndex(store, appWidgetId = 301, index = 0, poolSize = poolSize)
        PhotoWidgetState.setPhotoIndex(store, appWidgetId = 302, index = 4, poolSize = poolSize)
        PhotoWidgetState.setPhotoLocked(store, appWidgetId = 301, locked = true)

        assertTrue(PhotoWidgetState.isPhotoLocked(store, 301))
        assertFalse(PhotoWidgetState.isPhotoLocked(store, 302))

        // Locked widget 301 must refuse to cycle (returns false, index unchanged)
        assertFalse(PhotoWidgetState.cycleWidgetPhoto(store, 301, legacyGlobalIndex = 0, poolSize = poolSize))
        assertEquals(0, PhotoWidgetState.resolvePhotoIndex(store, 301, legacyGlobalIndex = 0, poolSize = poolSize))

        // Unlocked widget 302 still cycles normally
        assertTrue(PhotoWidgetState.cycleWidgetPhoto(store, 302, legacyGlobalIndex = 0, poolSize = poolSize))
        assertEquals(5, PhotoWidgetState.resolvePhotoIndex(store, 302, legacyGlobalIndex = 0, poolSize = poolSize))

        // Unlocking widget 301 allows cycling again
        PhotoWidgetState.setPhotoLocked(store, appWidgetId = 301, locked = false)
        assertTrue(PhotoWidgetState.cycleWidgetPhoto(store, 301, legacyGlobalIndex = 0, poolSize = poolSize))
        assertEquals(1, PhotoWidgetState.resolvePhotoIndex(store, 301, legacyGlobalIndex = 0, poolSize = poolSize))
    }

    @Test
    fun clearWidgets_removesDeletedWidgetPrefsWithoutAffectingSurvivors() {
        val store = InMemoryStore()
        PhotoWidgetState.setPhotoIndex(store, 401, 3, poolSize = 24)
        PhotoWidgetState.setPhotoLocked(store, 401, true)
        PhotoWidgetState.setPhotoIndex(store, 402, 9, poolSize = 24)
        PhotoWidgetState.setPhotoLocked(store, 402, true)

        PhotoWidgetState.clearWidgets(store, intArrayOf(401))

        assertFalse(store.contains("photo_index_401"))
        assertFalse(store.contains("photo_locked_401"))
        assertFalse(PhotoWidgetState.isPhotoLocked(store, 401))
        // Deleted widget falls back cleanly to legacy index if ID were ever reused
        assertEquals(0, PhotoWidgetState.resolvePhotoIndex(store, 401, legacyGlobalIndex = 0, poolSize = 24))

        // Surviving widget 402 remains intact
        assertTrue(store.contains("photo_index_402"))
        assertTrue(store.contains("photo_locked_402"))
        assertEquals(9, PhotoWidgetState.resolvePhotoIndex(store, 402, legacyGlobalIndex = 0, poolSize = 24))
        assertTrue(PhotoWidgetState.isPhotoLocked(store, 402))
    }

    @Test
    fun formatWidgetLabel_formatsSquareAndWideCleanly() {
        assertEquals("Widget #1 · 2×2", PhotoWidgetState.formatWidgetLabel(1, isWide = false))
        assertEquals("Widget #2 · 4×2", PhotoWidgetState.formatWidgetLabel(2, isWide = true))
        assertEquals("Widget #1 · 2×2", PhotoWidgetState.formatWidgetLabel(0, isWide = false))
    }
}
