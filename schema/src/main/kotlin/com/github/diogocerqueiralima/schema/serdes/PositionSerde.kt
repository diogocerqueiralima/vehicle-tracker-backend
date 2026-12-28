package com.github.diogocerqueiralima.schema.serdes

import com.github.diogocerqueiralima.schema.proto.Position
import org.apache.kafka.common.serialization.Deserializer
import org.apache.kafka.common.serialization.Serde
import org.apache.kafka.common.serialization.Serializer

/**
 * A Serde for the Position Protobuf message.
 */
class PositionSerde : Serde<Position> {

    override fun serializer(): Serializer<Position?> {
        return Serializer { _, data -> data?.toByteArray() }
    }

    override fun deserializer(): Deserializer<Position?> {
        return Deserializer { _, data -> data?.let { Position.parseFrom(it) } }
    }

}
