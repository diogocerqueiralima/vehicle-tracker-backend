package com.github.diogocerqueiralima.ingestion.service.infrastructure.adapters

import com.github.diogocerqueiralima.schema.utils.ReservedHeaders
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

    override fun publish(data: DeviceData) {

        // The value is the data object alone, so the event id goes in a header
        val record = ProducerRecord<Any, Any>(data.type.topic, data.deviceId.toString(), data.payload)
        record.headers().add(ReservedHeaders.EVENT_ID, data.eventId.toString().toByteArray())

        kafkaTemplate.sendAndWait(record)
    }

}
