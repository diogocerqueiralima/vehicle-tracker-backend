package com.github.diogocerqueiralima.ingestion.service.domain.model

import com.github.diogocerqueiralima.schema.model.DataType
import java.util.UUID

/**
 * Data received from a device, ready to be published.
 *
 * @property eventId UUIDv7 whose time is the timestamp of the device report
 * @property deviceId the device that reported the data
 * @property type the kind of data in the payload
 * @property payload the serialized data object
 */
class DeviceData(
    val eventId: UUID,
    val deviceId: UUID,
    val type: DataType,
    val payload: ByteArray
)
