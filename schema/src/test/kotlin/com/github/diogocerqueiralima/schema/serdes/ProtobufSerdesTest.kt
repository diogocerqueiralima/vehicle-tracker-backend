package com.github.diogocerqueiralima.schema.serdes

import com.github.diogocerqueiralima.schema.proto.FixType
import com.github.diogocerqueiralima.schema.proto.Point
import com.github.diogocerqueiralima.schema.proto.Position
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * Checks that the messages survive the trip through their Serdes.
 */
class ProtobufSerdesTest {

    @Test
    fun `reads back the position it writes`() {
        val serde = PositionSerde()
        val position = Position.newBuilder().setLatitude(38.7).setLongitude(-9.1).setFixType(FixType.FIX_3D).build()

        val bytes = serde.serializer().serialize("topic", position)

        assertEquals(position, serde.deserializer().deserialize("topic", bytes))
    }

    @Test
    fun `reads back a point without altitude as having none`() {
        val serde = PointSerde()
        val point = Point.newBuilder().setLatitude(38.7).setLongitude(-9.1).setFixType(FixType.FIX_2D).build()

        val read = serde.deserializer().deserialize("topic", serde.serializer().serialize("topic", point))!!

        assertEquals(point, read)
        assertFalse(read.hasAltitude())
    }

    @Test
    fun `keeps a null value as null`() {
        assertNull(PointSerde().serializer().serialize("topic", null))
        assertNull(PointSerde().deserializer().deserialize("topic", null))
    }

}
