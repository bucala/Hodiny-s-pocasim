package sk.bucala.flipweather.data.remote

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeocodingClientTest {

    @Test
    fun `parses results and encodes query`() = runTest {
        var requested = ""
        val client = GeocodingClient { url ->
            requested = url
            """{"results":[{"id":1,"name":"Žilina","latitude":49.223,"longitude":18.739,"country":"Slovensko","admin1":"Žilinský kraj"}]}"""
        }
        val results = client.search(" Žilina ", "sk")

        assertTrue(requested.contains("name=%C5%BDilina"))
        assertTrue(requested.contains("language=sk"))
        assertEquals("Žilina", results.single().name)
        assertEquals("Žilinský kraj", results.single().region)
    }

    @Test
    fun `missing results and too short query yield empty list`() = runTest {
        var calls = 0
        val client = GeocodingClient { calls++; """{"generationtime_ms":0.5}""" }
        assertTrue(client.search("x", "sk").isEmpty())
        assertEquals(0, calls)
        assertTrue(client.search("Xyzzyq", "sk").isEmpty())
        assertEquals(1, calls)
    }
}
