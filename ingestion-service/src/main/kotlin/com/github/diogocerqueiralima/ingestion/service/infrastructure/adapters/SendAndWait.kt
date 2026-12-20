package com.github.diogocerqueiralima.ingestion.service.infrastructure.adapters

import com.github.diogocerqueiralima.error.common.exceptions.OperationFailedException
import org.apache.kafka.clients.producer.ProducerRecord
import org.springframework.kafka.core.KafkaTemplate

/**
 * Sends a record and waits for the broker to acknowledge it, so that a failure reaches the caller.
 *
 * @param record the record to send
 * @throws OperationFailedException if the record cannot be sent
 */
internal fun KafkaTemplate<Any, Any>.sendAndWait(record: ProducerRecord<Any, Any>) {
    try {
        send(record).get()
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        throw OperationFailedException("Interrupted while publishing to ${record.topic()}", e)
    } catch (e: Exception) {
        throw OperationFailedException("Could not publish to ${record.topic()}", e)
    }
}
