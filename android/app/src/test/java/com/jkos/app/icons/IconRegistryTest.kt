package com.jkos.app.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconRegistryTest {

    @Test
    fun registry_containsAll113UniqueIconsWithPrivacySafeFolders() {
        assertEquals(113, IconRegistry.entries.size)

        val uniqueIds = IconRegistry.entries.map { it.id }.toSet()
        assertEquals(113, uniqueIds.size)

        assertTrue(IconRegistry.entries.all { it.displayName.isNotBlank() && it.folder.isNotBlank() })
        assertTrue(IconRegistry.folders.contains("Études & Pro"))
        assertTrue(IconRegistry.folders.containsAll(listOf("Dock", "Page 2", "Page 3", "Jeux", "Google", "Mi", "Finance", "Déplacement", "Alimentation")))
    }

    @Test
    fun filterEntries_supportsInstalledOnlyToggleFolderAndAccentTolerantSearch() {
        val dockIcons = IconRegistry.filterEntries(query = "", selectedFolder = "Dock")
        assertEquals(4, dockIcons.size)

        val allIcons = IconRegistry.filterEntries(query = "", selectedFolder = null)
        assertEquals(113, allIcons.size)

        // Installed-only mode restricts cleanly to detected app IDs
        val detected = setOf("dock_01", "dock_02", "pro_01")
        val installedAll = IconRegistry.filterEntries(
            query = "",
            selectedFolder = null,
            installedOnly = true,
            installedIds = detected
        )
        assertEquals(3, installedAll.size)

        val installedPro = IconRegistry.filterEntries(
            query = "",
            selectedFolder = "Études & Pro",
            installedOnly = true,
            installedIds = detected
        )
        assertEquals(1, installedPro.size)
        assertEquals("pro_01", installedPro[0].id)

        val installedNone = IconRegistry.filterEntries(
            query = "",
            selectedFolder = "Jeux",
            installedOnly = true,
            installedIds = detected
        )
        assertTrue(installedNone.isEmpty())

        // Accent-insensitive search across all folders
        val phoneMatches = IconRegistry.filterEntries(query = "telephone", selectedFolder = "Jeux")
        assertTrue(phoneMatches.any { it.id == "dock_01" })

        val folderMatches = IconRegistry.filterEntries(query = "etudes", selectedFolder = "Dock")
        assertEquals(4, folderMatches.size)
    }
}
