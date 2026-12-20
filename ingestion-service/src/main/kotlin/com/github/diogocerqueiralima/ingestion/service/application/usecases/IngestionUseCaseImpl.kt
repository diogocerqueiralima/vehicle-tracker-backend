package com.github.diogocerqueiralima.ingestion.service.application.usecases

import com.github.diogocerqueiralima.ingestion.service.application.commands.IngestDataCommand
import com.github.diogocerqueiralima.ingestion.service.application.commands.RejectMessageCommand
import com.github.diogocerqueiralima.ingestion.service.domain.model.DeviceData
import com.github.diogocerqueiralima.ingestion.service.domain.model.RejectedData
import com.github.diogocerqueiralima.ingestion.service.domain.ports.inbound.IngestionUseCase
import com.github.diogocerqueiralima.ingestion.service.domain.ports.outbound.DeviceDataPublisher
import com.github.diogocerqueiralima.ingestion.service.domain.ports.outbound.RejectedDataPublisher
import com.github.diogocerqueiralima.schema.utils.UUIDv7
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

private val log = LoggerFactory.getLogger(IngestionUseCaseImpl::class.java)

/**
 * The implementation of [IngestionUseCase].
 *
 * @property deviceDataPublisher where the data of the devices is published
 * @property rejectedDataPublisher where the messages that cannot be processed are published
 */
@Service
class IngestionUseCaseImpl(
    private val deviceDataPublisher: DeviceDataPublisher,
    private val rejectedDataPublisher: RejectedDataPublisher
) : IngestionUseCase {

    override fun ingest(command: IngestDataCommand) {

        // 1. The event id carries the time of the report, which is not part of the published payload
        val eventId = UUIDv7.from(command.timestamp.toEpochMilli())

        // 2. The payload is forwarded as it is
        deviceDataPublisher.publish(DeviceData(eventId, command.deviceId, command.type, command.payload))
    }

    override fun reject(command: RejectMessageCommand) {
        log.warn("Rejecting a {} message of device {} that cannot be processed", command.type, command.deviceId)

        rejectedDataPublisher.publish(
            RejectedData(command.type, command.data, command.deviceId)
        )
    }

}
