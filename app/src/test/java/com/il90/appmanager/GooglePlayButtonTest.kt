package com.il90.appmanager

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * The Google Play button depends on nothing but the catalog having a store page: not on whether
 * the app is installed, can be installed here, or has an update.
 */
class GooglePlayButtonTest {
    private fun source(path: String) =
        listOf(File(path), File("app/$path")).first { it.exists() }.readText().replace("\r\n", "\n")

    @Test
    fun `the card and the app's page show the button whenever there is a store page`() {
        for (screen in listOf("home/HomeScreen.kt", "details/DetailsScreen.kt")) {
            val text = source("src/main/java/com/il90/appmanager/ui/$screen")
            val button = Regex("""\n( +)row\.app\.storeUrl\?\.let \{ store ->\n(?:.*\n)?\s+GooglePlayButton\(onClick = \{ onOpenUrl\(store\) \}""")
            assertEquals(screen, 1, button.findAll(text).count())
        }
    }
}
