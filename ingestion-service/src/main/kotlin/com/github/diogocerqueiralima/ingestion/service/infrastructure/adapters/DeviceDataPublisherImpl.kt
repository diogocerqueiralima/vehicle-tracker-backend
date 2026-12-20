package com.github.diogocerqueiralima.ingestion.service.infrastructure.adapters

import com.github.diogocerqueiralima.ingestion.service.domain.model.DataType
import com.github.diogocerqueiralima.ingestion.service.domain.model.DeviceData
import com.github.diogocerqueiralima.ingestion.service.domain.ports.outbound.DeviceDataPublisher
import org.apache.kafka.clients.producer.ProducerRecord
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Component

/**
 * Publishes device data to Kafka, keyed by the device id so that the data of a device keeps its order.
 */
@Component
class DeviceDataPublisherImpl(
    private val kafkaTemplate: KafkaTemplate<Any, Any>
) : DeviceDataPublisher {

    companion object {
        private const val RAW_POSITIONS_TOPIC = "vehicle_tracker.raw_positions"
        private const val EVENT_ID_HEADER = "eventId"
    }

    override fun publish(data: DeviceData) {

        // 1. Each kind of data has its own topic
        val topic = when (data.type) {
            DataType.POSITION -> RAW_POSITIONS_TOPIC
        }

        // 2. The value is the data object alone, so the event id goes in a header
        val record = ProducerRecord<Any, Any>(topic, data.deviceId.toString(), data.payload)
        record.headers().add(EVENT_ID_HEADER, data.eventId.toString().toByteArray())

        kafkaTemplate.sendAndWait(record)
    }

}
