package com.jkos.app.data

import com.jkos.app.widget.PhotoWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryExporterTest {

    @Test
    fun albumPathAndFileNameSanitization_targetPicturesJkOSCleanly() {
        assertEquals("jkOS", GalleryExportSpec.ALBUM_NAME)
        assertEquals("Pictures/jkOS", GalleryExportSpec.ALBUM_RELATIVE_PATH)

        assertEquals("jkOS_loki_emerald.jpg", GalleryExportSpec.sanitizeFileName("loki_emerald", isPng = false))
        assertEquals("jkOS_green_arrow_minimal.png", GalleryExportSpec.sanitizeFileName("Green Arrow / Minimal!", isPng = true))
        assertEquals("jkOS_photo.jpg", GalleryExportSpec.sanitizeFileName("   ", isPng = false))

        assertEquals("image/jpeg", GalleryExportSpec.mimeTypeForFileName("jkOS_loki_emerald.jpg"))
        assertEquals("image/png", GalleryExportSpec.mimeTypeForFileName("jkOS_green_arrow_minimal.png"))
    }

    @Test
    fun formatMessages_returnClearFrenchSummaries() {
        val singleNew = GalleryExportSpec.formatSingleSaveMessage("Loki", alreadyExists = false, success = true)
        assertTrue(singleNew.contains("Pictures/jkOS"))

        val singleExisting = GalleryExportSpec.formatSingleSaveMessage("Loki", alreadyExists = true, success = true)
        assertTrue(singleExisting.contains("déjà"))

        val batchNew = GalleryExportSpec.formatBatchSaveMessage(savedCount = 24, alreadyExistsCount = 0, failedCount = 0)
        assertTrue(batchNew.contains("24") && batchNew.contains("jkOS"))

        val batchAllExisting = GalleryExportSpec.formatBatchSaveMessage(savedCount = 0, alreadyExistsCount = 24, failedCount = 0)
        assertTrue(batchAllExisting.contains("déjà"))
    }

    @Test
    fun bundledPhotoGallery_includesAll24McuAndVectorVisualsWithUniqueCleanLabels() {
        val items = PhotoWidgetProvider.GALLERY_EXPORT_ITEMS
        val builtIns = PhotoWidgetProvider.BUILT_IN_VISUALS

        assertEquals("Expected 24 pure MCU & vector visuals", 24, items.size)
        assertEquals(builtIns.size, items.size)

        val fileNames = items.map { GalleryExportSpec.sanitizeFileName(it.id, it.isPng) }
        assertEquals(items.size, fileNames.distinct().size)

        val forbidden = listOf("latvérie", "fatalis", "armure", "réacteur", "citadelle", "serpent", "forêt", "aurore", "green lantern", "green arrow")
        for (item in items) {
            val lower = item.label.lowercase()
            for (word in forbidden) {
                assertFalse("Unexpected word '$word' in label '${item.label}'", lower.contains(word))
            }
        }
    }
}
