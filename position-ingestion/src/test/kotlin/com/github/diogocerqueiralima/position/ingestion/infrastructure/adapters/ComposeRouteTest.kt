package com.github.diogocerqueiralima.position.ingestion.infrastructure.adapters

import org.springframework.core.io.FileSystemResource
import tools.jackson.module.kotlin.jacksonObjectMapper
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Checks the route that the Compose service replays.
 */
class ComposeRouteTest {

    private val positions = ReplayPositionProviderImpl(
        jacksonObjectMapper(),
        FileSystemResource("../compose/routes/lisboa-castelo-branco.json")
    ).load()

    @Test
    fun `starts in Lisboa and ends in Castelo Branco`() {
        val first = positions.first()
        val last = positions.last()

        assertTrue(abs(first.latitude - 38.7223) < 0.01 && abs(first.longitude + 9.1393) < 0.01)
        assertTrue(abs(last.latitude - 39.8222) < 0.01 && abs(last.longitude + 7.4909) < 0.01)
    }

    @Test
    fun `has no jumps between consecutive positions`() {
        // 1. At 10 seconds per position, even a motorway covers less than 0.005 degrees
        positions.zipWithNext { previous, next ->
            assertTrue(abs(next.latitude - previous.latitude) < 0.005, "jump from $previous to $next")
            assertTrue(abs(next.longitude - previous.longitude) < 0.005, "jump from $previous to $next")
        }
    }
}
