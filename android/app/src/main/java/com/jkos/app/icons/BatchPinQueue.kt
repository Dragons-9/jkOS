package com.jkos.app.icons

/**
 * Pure, JVM-testable queue filtering and session state machine for sequential batch shortcut pinning
 * ("Épingler ce dossier" / "Tout épingler (installées)").
 */
enum class BatchPinMode {
    FOLDER,
    ALL_INSTALLED
}

data class BatchPinItem(
    val entry: DoomIconEntry,
    val packageName: String
)

object BatchPinQueue {

    fun buildFolderQueue(
        entries: List<DoomIconEntry>,
        selectedFolder: String?,
        installedPackagesByEntryId: Map<String, String?>
    ): List<BatchPinItem> {
        val scopedEntries = if (selectedFolder == null) {
            entries
        } else {
            entries.filter { it.folder == selectedFolder }
        }
        return filterInstalledUnique(scopedEntries, installedPackagesByEntryId)
    }

    fun buildAllInstalledQueue(
        entries: List<DoomIconEntry>,
        installedPackagesByEntryId: Map<String, String?>
    ): List<BatchPinItem> = filterInstalledUnique(entries, installedPackagesByEntryId)

    private fun filterInstalledUnique(
        entries: List<DoomIconEntry>,
        installedPackagesByEntryId: Map<String, String?>
    ): List<BatchPinItem> {
        val seenIds = HashSet<String>()
        val result = ArrayList<BatchPinItem>()
        for (entry in entries) {
            if (!seenIds.add(entry.id)) continue
            val pkg = installedPackagesByEntryId[entry.id]?.takeIf { it.isNotBlank() } ?: continue
            result += BatchPinItem(entry = entry, packageName = pkg)
        }
        return result
    }
}

class BatchPinSession(
    val items: List<BatchPinItem>,
    val mode: BatchPinMode,
    val scopeLabel: String
) {
    var currentIndex: Int = 0
        private set

    var pinnedCount: Int = 0
        private set

    var skippedCount: Int = 0
        private set

    var stopped: Boolean = false
        private set

    val totalCount: Int
        get() = items.size

    val currentItem: BatchPinItem?
        get() = if (stopped) null else items.getOrNull(currentIndex)

    val isActive: Boolean
        get() = !stopped && currentIndex < items.size

    val isCompleted: Boolean
        get() = !stopped && currentIndex >= items.size

    val completedSteps: Int
        get() = pinnedCount + skippedCount

    val currentStepNumber: Int
        get() = if (items.isEmpty()) 0 else (currentIndex + 1).coerceAtMost(items.size)

    fun matchesCurrent(entryId: String): Boolean =
        isActive && currentItem?.entry?.id == entryId

    fun markPinnedAndAdvance(): BatchPinItem? {
        if (!isActive) return null
        pinnedCount++
        currentIndex++
        return currentItem
    }

    fun skipAndAdvance(): BatchPinItem? {
        if (!isActive) return null
        skippedCount++
        currentIndex++
        return currentItem
    }

    fun stop() {
        stopped = true
    }
}
