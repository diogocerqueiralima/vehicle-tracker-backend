package com.github.diogocerqueiralima.ingestion.service.domain.ports.outbound

import com.github.diogocerqueiralima.error.common.exceptions.OperationFailedException
import com.github.diogocerqueiralima.ingestion.service.domain.model.DeviceData

/**
 * Outbound port that publishes ingested device data to be processed.
 * The destination depends on the kind of data.
 */
interface DeviceDataPublisher {

    /**
     * Publishes the data of a device.
     *
     * @param data the device data to publish.
     * @throws OperationFailedException if the publishing operation fails.
     */
    fun publish(data: DeviceData)

}
