package com.github.diogocerqueiralima.ingestion.service.infrastructure.adapters

import com.github.diogocerqueiralima.schema.utils.ReservedHeaders
import com.github.diogocerqueiralima.schema.utils.ReservedTopics
import com.github.diogocerqueiralima.ingestion.service.domain.model.RejectedData
import com.github.diogocerqueiralima.ingestion.service.domain.ports.outbound.RejectedDataPublisher
import org.apache.kafka.clients.producer.ProducerRecord
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Component

/**
 * Publishes rejected data to the Kafka dead-letter topic.
 * The key is the device id, the value is the payload exactly as received, and the type is a header.
 */
@Component
class RejectedDataPublisherImpl(
    private val kafkaTemplate: KafkaTemplate<Any, Any>
) : RejectedDataPublisher {

    override fun publish(rejectedData: RejectedData) {
        val record = ProducerRecord<Any, Any>(
            ReservedTopics.DEAD_LETTER, rejectedData.deviceId.toString(), rejectedData.data
        )

        record.headers().add(ReservedHeaders.TYPE, rejectedData.type.name.toByteArray())

        kafkaTemplate.sendAndWait(record)
    }

}
