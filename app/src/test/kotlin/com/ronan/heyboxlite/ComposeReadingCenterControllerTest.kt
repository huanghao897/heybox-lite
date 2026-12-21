package com.ronan.heyboxlite

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test

class ComposeReadingCenterControllerTest {
    @Test fun refreshKeepsCachedSnapshotAndDoesNotDuplicateInitialWork() {
        val fixture = Fixture()
        repeat(3) { fixture.controller.open() }
        assertEquals(1, fixture.requests.size)
        fixture.requests.single().complete(readingCenterFixture(null))
        fixture.controller.open()
        assertEquals(5, fixture.controller.state.value!!.watchLaterCount)
        fixture.requests.last().completeExceptionally(IllegalStateException())
        assertEquals(5, fixture.controller.state.value!!.watchLaterCount)
        assertFalse(fixture.controller.loading.value)
        assertEquals(1, fixture.errors)
    }

    @Test fun closedControllerRejectsLateSnapshots() {
        val fixture = Fixture()
        fixture.controller.open()
        fixture.controller.close()
        fixture.requests.single().complete(readingCenterFixture(null))
        fixture.controller.open()
        assertNull(fixture.controller.state.value)
        assertEquals(1, fixture.requests.size)
    }

    @Test fun invalidationDropsOldSessionAndItsPendingWork() {
        val f = Fixture()
        f.controller.open()
        f.controller.invalidate()
        f.controller.open()
        f.requests.first().complete(readingCenterFixture(null, 3))
        assertNull(f.controller.state.value)
        f.requests.last().complete(readingCenterFixture(null, 8))
        assertEquals(8, f.controller.state.value!!.watchLaterCount)
        f.controller.browse(1000)
        assertEquals(79, f.controller.daysAgo)
        f.controller.invalidate()
        assertEquals(0, f.controller.daysAgo)
        assertNull(f.controller.state.value)
    }

    private class Fixture {
        val requests = ArrayList<CompletableDeferred<ComposeReadingCenterState>>()
        var errors = 0
        val controller = ComposeReadingCenterController(
            loadSnapshot = { CompletableDeferred<ComposeReadingCenterState>().also(requests::add).await() },
            reportError = { errors++ },
            dispatcher = Dispatchers.Unconfined,
        )
    }
}
