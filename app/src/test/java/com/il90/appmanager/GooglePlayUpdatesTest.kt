package com.il90.appmanager

import com.il90.appmanager.data.CatalogApp
import com.il90.appmanager.data.Compatibility
import com.il90.appmanager.data.InstalledInfo
import com.il90.appmanager.data.Variant
import com.il90.appmanager.ui.AppRow
import com.il90.appmanager.ui.AppStatus
import com.il90.appmanager.ui.HomeState
import com.il90.appmanager.ui.PrimaryAction
import com.il90.appmanager.ui.appStatus
import com.il90.appmanager.ui.primaryAction
import com.il90.appmanager.work.updatesToNotify
import org.junit.Assert.assertEquals
import org.junit.Test

/** An app installed from Google Play is updated by Google Play; every other copy is updated here. */
class GooglePlayUpdatesTest {
    private val play = "com.android.vending"
    private val otherInstallers = listOf(null, "com.il90.appmanager", "com.google.android.packageinstaller", "com.android.chrome")

    private fun variant(pkg: String = "gallery", live: Boolean = false) =
        Variant(packageName = pkg, versionName = "2.0", versionCode = 20, url = "https://x/a.apk", live = live)

    private fun installed(installer: String?, name: String = "1.0", code: Long = 10) = InstalledInfo(name, code, installer)

    private fun row(variant: Variant, have: InstalledInfo?) = AppRow(
        app = CatalogApp(id = variant.packageName, name = variant.packageName, variants = listOf(variant)),
        compatibility = Compatibility.Ok(variant), variant = variant, otherVariants = emptyList(),
        installed = have, status = appStatus(variant, have), task = null, iconUrl = null,
    )

    private fun candidate(variant: Variant) =
        CatalogApp(id = variant.packageName, name = variant.packageName, variants = listOf(variant)) to variant

    @Test
    fun `a newer release is not offered over a copy from Google Play`() {
        // Both ways a newer release is known: from the catalog, and from the releases page.
        for (live in listOf(false, true)) {
            val row = row(variant(live = live), installed(play))
            assertEquals(AppStatus.UP_TO_DATE, row.status)
            assertEquals(PrimaryAction.OPEN, row.primaryAction())
            assertEquals(emptyList<AppRow>(), HomeState(rows = listOf(row)).updates)
        }
    }

    @Test
    fun `a newer release is offered over a copy from anywhere else`() {
        for (live in listOf(false, true)) for (installer in otherInstallers) {
            val row = row(variant(live = live), installed(installer))
            assertEquals("installer $installer", AppStatus.UPDATE_AVAILABLE, row.status)
            assertEquals(PrimaryAction.UPDATE, row.primaryAction())
            assertEquals(listOf(row), HomeState(rows = listOf(row)).updates)
        }
    }

    @Test
    fun `the other states do not change`() {
        assertEquals(AppStatus.UNAVAILABLE, appStatus(null, null))
        assertEquals(AppStatus.NOT_INSTALLED, appStatus(variant(), null))
        assertEquals(AppStatus.UP_TO_DATE, appStatus(variant(), installed(null, "2.0", 20)))
    }

    @Test
    fun `the notification leaves out copies from Google Play and keeps the rest`() {
        for (live in listOf(false, true)) {
            val fromPlay = candidate(variant("play", live))
            val sideloaded = otherInstallers.indices.map { candidate(variant("other$it", live)) }
            val missing = candidate(variant("missing", live))
            val have = otherInstallers.withIndex().associate { (i, installer) -> "other$i" to installed(installer) } +
                ("play" to installed(play))
            assertEquals(sideloaded, updatesToNotify(listOf(fromPlay, missing) + sideloaded, have))
        }
    }

    @Test
    fun `there is no notification when the only newer release is of a Google Play copy`() {
        assertEquals(emptyList<Any>(), updatesToNotify(listOf(candidate(variant())), mapOf("gallery" to installed(play))))
    }
}
