package com.github.diogocerqueiralima.ingestion.service.domain.ports.outbound

import com.github.diogocerqueiralima.error.common.exceptions.OperationFailedException
import com.github.diogocerqueiralima.ingestion.service.domain.model.RejectedData

/**
 * Outbound port that publishes the messages that cannot be processed.
 */
interface RejectedDataPublisher {

    /**
     * Publishes rejected data to the dead-letter topic.
     *
     * @param rejectedData the rejected data to publish.
     * @throws OperationFailedException if the publishing operation fails.
     */
    fun publish(rejectedData: RejectedData)

}
