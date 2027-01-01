package com.jkos.app.data

/**
 * Minimal key-value storage abstraction so per-widget Photo state logic is 100% JVM-testable
 * without Android framework dependencies.
 */
interface PhotoWidgetKeyValueStore {
    fun contains(key: String): Boolean
    fun getInt(key: String, defaultValue: Int): Int
    fun putInt(key: String, value: Int)
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun remove(key: String)
}

/**
 * Pure Kotlin per-widget Photo state controller for jkOS v2.0.0.
 *
 * Manages independent `photo_index_<appWidgetId>` and `photo_locked_<appWidgetId>` entries:
 * - Tapping one Photo widget cycles ONLY that exact `appWidgetId`.
 * - A widget with `photo_locked_<id> == true` ignores tap cycling (fixed image mode).
 * - Uninitialized widget IDs fall back cleanly to the legacy global `photo_current_index`.
 * - Deleted widget IDs have both per-widget keys purged in `onDeleted`.
 */
object PhotoWidgetState {

    private const val PREFIX_INDEX = "photo_index_"
    private const val PREFIX_LOCKED = "photo_locked_"

    fun photoIndexKey(appWidgetId: Int): String = "$PREFIX_INDEX$appWidgetId"

    fun photoLockedKey(appWidgetId: Int): String = "$PREFIX_LOCKED$appWidgetId"

    fun resolvePhotoIndex(
        store: PhotoWidgetKeyValueStore,
        appWidgetId: Int,
        legacyGlobalIndex: Int,
        poolSize: Int
    ): Int {
        val key = photoIndexKey(appWidgetId)
        val raw = if (store.contains(key)) {
            store.getInt(key, legacyGlobalIndex)
        } else {
            legacyGlobalIndex
        }
        return WidgetStateHelper.safePhotoIndex(raw, poolSize)
    }

    fun setPhotoIndex(
        store: PhotoWidgetKeyValueStore,
        appWidgetId: Int,
        index: Int,
        poolSize: Int
    ): Int {
        val safe = WidgetStateHelper.safePhotoIndex(index, poolSize)
        store.putInt(photoIndexKey(appWidgetId), safe)
        return safe
    }

    fun isPhotoLocked(store: PhotoWidgetKeyValueStore, appWidgetId: Int): Boolean =
        store.getBoolean(photoLockedKey(appWidgetId), false)

    fun setPhotoLocked(store: PhotoWidgetKeyValueStore, appWidgetId: Int, locked: Boolean) {
        store.putBoolean(photoLockedKey(appWidgetId), locked)
    }

    fun cycleWidgetPhoto(
        store: PhotoWidgetKeyValueStore,
        appWidgetId: Int,
        legacyGlobalIndex: Int,
        poolSize: Int
    ): Boolean {
        if (poolSize <= 0 || isPhotoLocked(store, appWidgetId)) {
            return false
        }
        val current = resolvePhotoIndex(store, appWidgetId, legacyGlobalIndex, poolSize)
        val next = WidgetStateHelper.nextPhotoIndex(current, poolSize)
        store.putInt(photoIndexKey(appWidgetId), next)
        return true
    }

    fun clearWidgets(store: PhotoWidgetKeyValueStore, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            store.remove(photoIndexKey(id))
            store.remove(photoLockedKey(id))
        }
    }

    fun formatWidgetLabel(ordinal: Int, isWide: Boolean): String {
        val sizeTag = if (isWide) "4×2" else "2×2"
        return "Widget #${ordinal.coerceAtLeast(1)} · $sizeTag"
    }
}
