package com.github.diogocerqueiralima.processor.position.presentation.processor

import com.github.diogocerqueiralima.processor.common.Processor
import com.github.diogocerqueiralima.schema.proto.FixType
import com.github.diogocerqueiralima.schema.proto.Point
import com.github.diogocerqueiralima.schema.proto.Position
import org.apache.kafka.streams.processor.api.Record
import org.apache.kafka.streams.state.StoreBuilder
import org.slf4j.LoggerFactory
import java.util.*

/**
 * Processes the positions reported by the devices, producing points.
 */
class PointProcessor : Processor<UUID, Position, UUID, Point>() {

    private companion object {
        const val KNOTS_TO_METERS_PER_SECOND = 1852f / 3600f
    }

    private val logger = LoggerFactory.getLogger(PointProcessor::class.java)

    override fun stores(): List<StoreBuilder<*>> = emptyList()

    override fun process(record: Record<UUID, Position>) {

        logger.debug("Processing position record: {}", record)

        // 1. Skip records with null values, which should not happen because the ingestion service validates them
        val position = record.value() ?: run {
            logger.error("Position record has null value, skipping: {}", record)
            return
        }

        // 2. Without a 2D or 3D fix there is no position to report
        if (position.fixType != FixType.FIX_2D && position.fixType != FixType.FIX_3D) {
            logger.debug("Position record has no 2D or 3D fix, skipping: {}", record)
            return
        }

        val point = Point.newBuilder()
            .setLatitude(position.latitude)
            .setLongitude(position.longitude)
            .setSpeed(position.speed * KNOTS_TO_METERS_PER_SECOND)
            .setHeading(position.heading)
            .setFixType(position.fixType)

        // 3. Only a 3D fix has an altitude
        if (position.fixType == FixType.FIX_3D) {
            point.setAltitude(position.altitude)
        }

        val pointRecord = record.withValue(point.build())

        context().forward(pointRecord)
        logger.debug("Forwarded point record: {}", pointRecord)
    }

}