package com.github.diogocerqueiralima.schema.utils

import com.github.diogocerqueiralima.schema.model.DataType
import com.github.diogocerqueiralima.schema.model.DeviceTopic
import java.util.UUID

/**
 * The topics that the services of the system share.
 */
object ReservedTopics {

    /**
     * Prefixes for Kafka topics used in the vehicle tracker application.
     */
    const val TOPIC_PREFIX = "vehicle_tracker"

    /**
     * Prefixes for Kafka topics related to positions in the vehicle tracker application.
     */
    const val POSITIONS_TOPIC_PREFIX = "$TOPIC_PREFIX.positions"

    /**
     * Kafka topic for raw positions in the vehicle tracker application.
     */
    const val RAW_POSITIONS_TOPIC = "$POSITIONS_TOPIC_PREFIX.raw"

    /**
     * Kafka topic for processed positions in the vehicle tracker application.
     */
    const val PROCESSED_POSITIONS_TOPIC = "$POSITIONS_TOPIC_PREFIX.processed"

    /** Kafka topic of the messages that cannot be processed. */
    const val DEAD_LETTER = "$TOPIC_PREFIX.dlq"

    /** MQTT topic filter of the position reports of every device. */
    val DEVICE_POSITIONS_FILTER = deviceTopic("+", "position")

    /** The MQTT topic of a device report, with the device id and the type of data. */
    private val DEVICE_TOPIC_PATTERN = Regex(deviceTopic("([^/]+)", "([^/]+)"))

    /**
     * Extracts the data of the MQTT topic of a device report.
     *
     * @param topic the topic the report was published to
     * @return the data of the topic, or null if this is not the topic of a report, the id is not a UUID or the
     * type of data is unknown
     */
    fun extractDeviceTopic(topic: String): DeviceTopic? {
        val (id, typeName) = DEVICE_TOPIC_PATTERN.matchEntire(topic)?.destructured ?: return null
        val dataType = DataType.entries.find { it.name.lowercase() == typeName } ?: return null

        return try {
            DeviceTopic(UUID.fromString(id), dataType)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /**
     * The MQTT topic of a device report, the single definition of its structure.
     */
    private fun deviceTopic(deviceId: String, dataType: String) = "/devices/$deviceId/data/$dataType"

}
