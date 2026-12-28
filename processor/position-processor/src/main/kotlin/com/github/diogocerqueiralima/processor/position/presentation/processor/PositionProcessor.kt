package com.github.diogocerqueiralima.processor.position.presentation.processor

import com.github.diogocerqueiralima.processor.common.Processor
import com.github.diogocerqueiralima.schema.proto.Point
import com.github.diogocerqueiralima.schema.proto.Position
import org.apache.kafka.streams.processor.api.Record
import org.apache.kafka.streams.state.StoreBuilder
import java.util.UUID

/**
 * Processes the positions reported by the devices, producing points.
 */
class PositionProcessor : Processor<UUID, Position, UUID, Point>() {

    override fun stores(): List<StoreBuilder<*>> = emptyList()

    override fun process(record: Record<UUID, Position>) {
        TODO("Not yet implemented")
    }

}