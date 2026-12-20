package com.github.diogocerqueiralima.ingestion.service.application.commands

import com.github.diogocerqueiralima.ingestion.service.application.validation.AfterEpoch
import com.github.diogocerqueiralima.ingestion.service.domain.model.DataType
import java.time.Instant
import java.util.UUID

/**
 * Command payload used by the presentation layer to request the ingestion of a device report.
 *
 * @property deviceId the device that published the report
 * @property timestamp the time of the device report
 * @property type the kind of data in the payload
 * @property payload the serialized data object of the report, forwarded as it is
 */
class IngestDataCommand(
    val deviceId: UUID,
    @field:AfterEpoch
    val timestamp: Instant,
    val type: DataType,
    val payload: ByteArray
)
