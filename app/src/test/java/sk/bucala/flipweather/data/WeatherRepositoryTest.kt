package sk.bucala.flipweather.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.bucala.flipweather.data.model.LocationMode
import sk.bucala.flipweather.data.model.LocationSettings
import sk.bucala.flipweather.data.remote.GeocodingClient

class WeatherRepositoryTest {

    private var clock = 1_000_000_000L
    private val primary = FakeSource("primary", now = { clock })
    private val fallback = FakeSource("fallback", now = { clock })

    private fun repo(store: InMemoryStore, device: FakeDeviceLocation = FakeDeviceLocation()) = WeatherRepository(
        store = store,
        deviceLocation = device,
        geocoding = GeocodingClient { error("no network in tests") },
        sources = listOf(primary, fallback),
        now = { clock },
    )

    @Test
    fun `manual mode fetches manual city and caches it`() = runTest {
        val store = InMemoryStore(settings = LocationSettings(mode = LocationMode.MANUAL, manual = KOSICE))
        val device = FakeDeviceLocation(BRATISLAVA)
        val result = repo(store, device).refresh()

        assertTrue(result is RefreshResult.Updated)
        assertEquals(KOSICE, primary.requested.single())
        assertEquals(KOSICE, store.snapshotFlow.value?.location)
        assertTrue("manual mode must not touch device location", device.requests.isEmpty())
    }

    @Test
    fun `auto mode uses device location and remembers it`() = runTest {
        val store = InMemoryStore()
        val device = FakeDeviceLocation(BRATISLAVA)
        repo(store, device).refresh(foreground = true)

        assertEquals(listOf(true), device.requests)
        assertEquals(BRATISLAVA, store.settingsFlow.value.lastDevice)
    }

    @Test
    fun `background refresh without device location falls back to last known`() = runTest {
        val store = InMemoryStore(settings = LocationSettings(lastDevice = BRATISLAVA))
        val device = FakeDeviceLocation(null)
        val result = repo(store, device).refresh(foreground = false)

        assertEquals(listOf(false), device.requests)
        assertTrue(result is RefreshResult.Updated)
        assertEquals(BRATISLAVA, primary.requested.single())
    }

    @Test
    fun `no permission and no saved city reports NoLocation`() = runTest {
        val result = repo(InMemoryStore()).refresh()
        assertEquals(RefreshResult.NoLocation, result)
        assertTrue(primary.requested.isEmpty())
    }

    @Test
    fun `fresh cache for the same place is not refetched unless forced`() = runTest {
        val store = InMemoryStore(
            snapshot = snapshot(BRATISLAVA, fetchedAt = clock - 5 * 60_000),
            settings = LocationSettings(mode = LocationMode.MANUAL, manual = BRATISLAVA),
        )
        val repository = repo(store)

        assertEquals(RefreshResult.UpToDate, repository.refresh())
        assertTrue(primary.requested.isEmpty())

        assertTrue(repository.refresh(force = true) is RefreshResult.Updated)
        assertEquals(1, primary.requested.size)
    }

    @Test
    fun `screen-off refresh keeps data up to the longer idle age`() = runTest {
        val store = InMemoryStore(
            snapshot = snapshot(BRATISLAVA, fetchedAt = clock - 45 * 60_000),
            settings = LocationSettings(mode = LocationMode.MANUAL, manual = BRATISLAVA),
        )
        val repository = repo(store)
        assertEquals(RefreshResult.UpToDate, repository.refresh(foreground = false, minIntervalMs = 90 * 60_000L))
        assertTrue(primary.requested.isEmpty())
        assertTrue(repository.refresh(foreground = false) is RefreshResult.Updated)
    }

    @Test
    fun `stale cache or a different place triggers a fetch`() = runTest {
        val stale = InMemoryStore(
            snapshot = snapshot(BRATISLAVA, fetchedAt = clock - 31 * 60_000),
            settings = LocationSettings(mode = LocationMode.MANUAL, manual = BRATISLAVA),
        )
        assertTrue(repo(stale).refresh() is RefreshResult.Updated)

        val moved = InMemoryStore(
            snapshot = snapshot(BRATISLAVA, fetchedAt = clock - 60_000),
            settings = LocationSettings(mode = LocationMode.MANUAL, manual = KOSICE),
        )
        assertTrue(repo(moved).refresh() is RefreshResult.Updated)
        assertEquals(KOSICE, moved.snapshotFlow.value?.location)
    }

    @Test
    fun `fallback source is used when primary fails`() = runTest {
        primary.fail = true
        val store = InMemoryStore(settings = LocationSettings(mode = LocationMode.MANUAL, manual = BRATISLAVA))
        val result = repo(store).refresh()

        assertTrue(result is RefreshResult.Updated)
        assertEquals("fallback", store.snapshotFlow.value?.source)
    }

    @Test
    fun `when all sources fail the cache is kept`() = runTest {
        primary.fail = true
        fallback.fail = true
        val cached = snapshot(BRATISLAVA, fetchedAt = clock - 60 * 60_000)
        val store = InMemoryStore(cached, LocationSettings(mode = LocationMode.MANUAL, manual = BRATISLAVA))
        val result = repo(store).refresh()

        assertTrue(result is RefreshResult.Failed)
        result as RefreshResult.Failed
        assertTrue(result.hasCache)
        assertEquals(2, result.errors.size)
        assertEquals(cached, store.snapshotFlow.value)
    }

    @Test
    fun `unnamed device fix nearby reuses the previous city name`() = runTest {
        val store = InMemoryStore(settings = LocationSettings(lastDevice = BRATISLAVA))
        val nearby = BRATISLAVA.copy(name = "", latitude = 48.16, country = null)
        repo(store, FakeDeviceLocation(nearby)).refresh()

        assertEquals("Bratislava", store.snapshotFlow.value?.locationName)
    }

    @Test
    fun `selecting a city switches to manual mode and stores it in recents`() = runTest {
        val store = InMemoryStore(settings = LocationSettings(recent = listOf(BRATISLAVA)))
        val repository = repo(store)

        repository.selectManualLocation(KOSICE)
        repository.selectManualLocation(BRATISLAVA.copy(latitude = 48.1490)) // to isté mesto znova

        val settings = repository.locationSettings.first()
        assertEquals(LocationMode.MANUAL, settings.mode)
        assertEquals(listOf("Bratislava", "Košice"), settings.recent.map { it.name })

        repository.useDeviceLocation()
        assertEquals(LocationMode.AUTO, repository.locationSettings.first().mode)
        assertFalse(repository.locationSettings.first().recent.isEmpty())
    }
}
