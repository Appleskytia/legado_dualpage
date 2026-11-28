package io.legado.app.ui.book.read.page.vertical

import io.legado.app.help.config.ReadBookConfig
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReadBookConfigVerticalTest {

    @Test
    fun `legacy config without verticalLayout defaults to false`() {
        val config = GSON.fromJsonObject<ReadBookConfig.Config>("{}").getOrThrow()

        assertFalse(config.verticalLayout)
        assertEquals(false, config.toMap()["verticalLayout"])
    }

    @Test
    fun `verticalLayout survives json round trip`() {
        val config = ReadBookConfig.Config(verticalLayout = true)
        val restored = GSON.fromJsonObject<ReadBookConfig.Config>(GSON.toJson(config)).getOrThrow()

        assertTrue(restored.verticalLayout)
        assertEquals(true, restored.toMap()["verticalLayout"])
    }

    @Test
    fun `style dialog exposes vertical layout toggle button`() {
        val layout = projectFile("src/main/res/layout/dialog_read_book_style.xml").readText()
        val dialog = projectFile("src/main/java/io/legado/app/ui/book/read/config/ReadStyleDialog.kt").readText()

        assertTrue(layout.contains("@+id/tv_vertical_layout"))
        assertTrue(dialog.contains("tvVerticalLayout.setOnClickListener"))
        assertTrue(dialog.contains("ReadBookConfig.verticalLayout"))
    }

    private fun projectFile(pathInApp: String): File {
        return listOf(File(pathInApp), File("app/$pathInApp")).first { it.isFile }
    }
}
