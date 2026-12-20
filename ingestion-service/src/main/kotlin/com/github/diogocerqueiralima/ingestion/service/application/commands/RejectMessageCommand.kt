package com.github.diogocerqueiralima.ingestion.service.application.commands

import com.github.diogocerqueiralima.ingestion.service.domain.model.DataType
import java.util.UUID

/**
 * Command payload used by the presentation layer to reject a message that it cannot decode.
 *
 * @property deviceId the device the message came from
 * @property type the kind of data, given by the topic the message came from
 * @property data the raw payload
 */
class RejectMessageCommand(
    val deviceId: UUID,
    val type: DataType,
    val data: ByteArray
)
