package com.il90.appmanager

import com.il90.appmanager.data.CatalogApp
import com.il90.appmanager.data.Compatibility
import com.il90.appmanager.data.InstalledInfo
import com.il90.appmanager.data.Variant
import com.il90.appmanager.install.FailReason
import com.il90.appmanager.install.Task
import com.il90.appmanager.install.TaskState
import com.il90.appmanager.install.awaitOthers
import com.il90.appmanager.ui.AppRow
import com.il90.appmanager.ui.Filter
import com.il90.appmanager.ui.HomeState
import com.il90.appmanager.ui.appStatus
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Updates tab lists and counts every update, this app's own included, and that one goes last. */
class UpdatesTabTest {
    private fun variant(id: String) = Variant(packageName = id, versionName = "2.0", versionCode = 20, url = "https://x/$id.apk")

    private fun row(id: String, order: Int, code: Long? = 10, installer: String? = null): AppRow {
        val variant = variant(id)
        val have = code?.let { InstalledInfo("1.0", it, installer) }
        return AppRow(
            app = CatalogApp(id = id, name = id, order = order, variants = listOf(variant)),
            compatibility = Compatibility.Ok(variant), variant = variant, otherVariants = emptyList(),
            installed = have, status = appStatus(variant, have), task = null, iconUrl = null,
        )
    }

    // First in the catalog's order, so that only the rule puts it last.
    private val self = row("manager", order = 0)
    private val late = row("late", order = 3)
    private val early = row("early", order = 2)
    private val current = row("current", order = 1, code = 20)
    private val missing = row("missing", order = 4, code = null)
    private val play = row("play", order = 5, installer = "com.android.vending")
    private val rows = listOf(current, late, early, missing, play)

    private fun List<AppRow>.ids() = map { it.id }

    @Test
    fun `this app's update is listed and counted, last`() {
        val state = HomeState(rows = rows, self = self, selfUpdate = self)
        assertEquals(listOf("early", "late", "manager"), state.listed(Filter.UPDATES).ids())
        assertEquals("manager", state.updates.last().id)
        assertEquals(3, state.updates.size)
    }

    @Test
    fun `the tab is not empty when only this app has an update`() {
        val state = HomeState(rows = listOf(current, play), self = self, selfUpdate = self)
        assertEquals(listOf("manager"), state.listed(Filter.UPDATES).ids())
        assertEquals(listOf("manager"), state.updates.ids())
    }

    @Test
    fun `without an update of its own this app is not listed`() {
        val upToDate = row("manager", order = 0, code = 20)
        val state = HomeState(rows = rows, self = upToDate)
        assertEquals(listOf("early", "late"), state.listed(Filter.UPDATES).ids())
        assertEquals(null, state.selfBanner)
    }

    @Test
    fun `apps from Google Play stay out of the tab`() {
        assertFalse("play" in HomeState(rows = rows, selfUpdate = self).listed(Filter.UPDATES).ids())
    }

    @Test
    fun `the other tabs do not list this app`() {
        val state = HomeState(rows = rows, self = self, selfUpdate = self)
        assertEquals(listOf("early", "late", "current", "missing", "play"), state.listed(Filter.ALL).ids())
        assertEquals(listOf("early", "late", "current", "play"), state.listed(Filter.INSTALLED).ids())
    }

    @Test
    fun `the All tab offers this app's update once`() {
        // With other updates the card names it; alone it has the banner.
        assertEquals(null, HomeState(rows = rows, selfUpdate = self).selfBanner)
        assertEquals(self, HomeState(rows = listOf(current), selfUpdate = self).selfBanner)
    }

    @Test
    fun `this app's install waits for the others to finish or fail`() = runBlocking {
        fun task(id: String, state: TaskState) = id to Task(id, id, variant(id), state)
        val own = task("manager", TaskState.Queued)
        val tasks = MutableStateFlow(mapOf(own, task("a", TaskState.AwaitingUser), task("b", TaskState.Downloading(1, 2))))
        val waiting = launch(start = CoroutineStart.UNDISPATCHED) { tasks.awaitOthers("manager") }
        tasks.value = mapOf(own, task("b", TaskState.Installing))
        kotlinx.coroutines.yield()
        assertTrue(waiting.isActive)
        tasks.value = mapOf(own, task("b", TaskState.Failed(FailReason.NETWORK)))
        waiting.join()
    }
}
