package com.github.diogocerqueiralima.ingestion.service.domain.model

import com.github.diogocerqueiralima.schema.model.DataType
import java.util.UUID

/**
 * A message from a device that could not be decoded.
 *
 * @property type the kind of data, given by the topic the message came from
 * @property data the raw payload
 * @property deviceId the device the message came from
 */
class RejectedData(
    val type: DataType,
    val data: ByteArray,
    val deviceId: UUID
)
