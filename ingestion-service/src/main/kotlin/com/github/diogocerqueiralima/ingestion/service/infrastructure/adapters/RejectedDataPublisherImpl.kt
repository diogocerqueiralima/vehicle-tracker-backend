package com.github.diogocerqueiralima.ingestion.service.infrastructure.adapters

import com.github.diogocerqueiralima.ingestion.service.domain.model.RejectedData
import com.github.diogocerqueiralima.ingestion.service.domain.ports.outbound.RejectedDataPublisher
import org.apache.kafka.clients.producer.ProducerRecord
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Component

private const val DEAD_LETTER_TOPIC = "vehicle_tracker.dlq"

/**
 * Publishes rejected data to the Kafka dead-letter topic.
 * The key is the device id, the value is the payload exactly as received, and the type is a header.
 */
@Component
class RejectedDataPublisherImpl(
    private val kafkaTemplate: KafkaTemplate<Any, Any>
) : RejectedDataPublisher {

    companion object {
        private const val TYPE_HEADER = "type"
    }

    override fun publish(rejectedData: RejectedData) {
        val record = ProducerRecord<Any, Any>(DEAD_LETTER_TOPIC, rejectedData.deviceId.toString(), rejectedData.data)

        record.headers().add(TYPE_HEADER, rejectedData.type.name.toByteArray())

        kafkaTemplate.sendAndWait(record)
    }

}
