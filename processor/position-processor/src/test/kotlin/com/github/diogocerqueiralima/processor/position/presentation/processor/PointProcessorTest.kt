package com.github.diogocerqueiralima.processor.position.presentation.processor

import com.github.diogocerqueiralima.schema.proto.FixType
import com.github.diogocerqueiralima.schema.proto.Point
import com.github.diogocerqueiralima.schema.proto.Position
import com.github.diogocerqueiralima.schema.utils.ReservedHeaders
import org.apache.kafka.streams.processor.api.MockProcessorContext
import org.apache.kafka.streams.processor.api.Record
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Checks which point the processor forwards for each position.
 */
class PointProcessorTest {

    private val deviceId = UUID.randomUUID()
    private val context = MockProcessorContext<UUID, Point>()
    private val processor = PointProcessor().apply { init(context) }

    @Test
    fun `forwards every field of a 3D fix`() {
        val point = process(position(FixType.FIX_3D))

        assertEquals(38.7369, point.latitude)
        assertEquals(-9.1386, point.longitude)
        assertTrue(point.hasAltitude())
        assertEquals(92.5f, point.altitude)
        assertEquals(270.5f, point.heading)
        assertEquals(FixType.FIX_3D, point.fixType)
    }

    @Test
    fun `converts the speed from knots to metres per second`() {
        // 36 knots are 36 * 1852 metres per hour
        val point = process(position(FixType.FIX_3D, speed = 36f))

        assertEquals(18.52f, point.speed, 0.0001f)
    }

    @Test
    fun `leaves the altitude of a 2D fix absent, even if the device sends one`() {
        val point = process(position(FixType.FIX_2D))

        assertFalse(point.hasAltitude())
        assertEquals(FixType.FIX_2D, point.fixType)
        assertEquals(38.7369, point.latitude)
    }

    @Test
    fun `keeps an altitude of zero of a 3D fix as present`() {
        val point = process(position(FixType.FIX_3D, altitude = 0f))

        assertTrue(point.hasAltitude())
        assertEquals(0f, point.altitude)
    }

    @Test
    fun `forwards nothing without a fix`() {
        processor.process(Record(deviceId, position(FixType.NO_FIX), 0L))

        assertTrue(context.forwarded().isEmpty())
    }

    @Test
    fun `forwards nothing for an unknown type of fix`() {
        val position = position(FixType.NO_FIX).toBuilder().setFixTypeValue(99).build()

        processor.process(Record(deviceId, position, 0L))

        assertTrue(context.forwarded().isEmpty())
    }

    @Test
    fun `keeps the key, timestamp and headers of the record`() {
        val record = Record(deviceId, position(FixType.FIX_3D), 1_700_000_000_000L)
        record.headers().add(ReservedHeaders.EVENT_ID, "event".toByteArray())

        processor.process(record)

        val forwarded = context.forwarded().single().record()
        assertEquals(deviceId, forwarded.key())
        assertEquals(1_700_000_000_000L, forwarded.timestamp())
        assertContentEquals("event".toByteArray(), forwarded.headers().lastHeader(ReservedHeaders.EVENT_ID).value())
    }

    /**
     * Processes a position and returns the single point forwarded for it.
     */
    private fun process(position: Position): Point {
        processor.process(Record(deviceId, position, 0L))
        return context.forwarded().single().record().value()
    }

    private fun position(fixType: FixType, speed: Float = 10f, altitude: Float = 92.5f): Position =
        Position.newBuilder()
            .setLatitude(38.7369)
            .setLongitude(-9.1386)
            .setAltitude(altitude)
            .setSpeed(speed)
            .setHeading(270.5f)
            .setFixType(fixType)
            .build()

}
