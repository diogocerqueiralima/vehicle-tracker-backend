package com.github.diogocerqueiralima.schema.serdes

import com.github.diogocerqueiralima.schema.proto.Point
import org.apache.kafka.common.serialization.Deserializer
import org.apache.kafka.common.serialization.Serde
import org.apache.kafka.common.serialization.Serializer

/**
 * A Serde for the Point Protobuf message.
 */
class PointSerde : Serde<Point> {

    override fun serializer(): Serializer<Point?> {
        return Serializer { _, data -> data?.toByteArray() }
    }

    override fun deserializer(): Deserializer<Point?> {
        return Deserializer { _, data -> data?.let { Point.parseFrom(it) } }
    }

}
