package com.github.diogocerqueiralima.ingestion.service.domain.ports.inbound

import com.github.diogocerqueiralima.error.common.exceptions.OperationFailedException
import com.github.diogocerqueiralima.ingestion.service.application.commands.IngestDataCommand
import com.github.diogocerqueiralima.ingestion.service.application.commands.RejectMessageCommand
import jakarta.validation.ConstraintViolationException
import jakarta.validation.Valid
import org.springframework.validation.annotation.Validated

/**
 * Inbound port for the ingestion of device messages, exposed to the presentation layer.
 */
@Validated
interface IngestionUseCase {

    /**
     * Ingests the data reported by a device.
     *
     * @param command the ingest data command.
     * @throws ConstraintViolationException if the command is not valid.
     * @throws OperationFailedException if the data cannot be published.
     */
    fun ingest(@Valid command: IngestDataCommand)

    /**
     * Rejects a message that cannot be processed, keeping it for later analysis.
     *
     * @param command the reject message command.
     * @throws OperationFailedException if the message cannot be published.
     */
    fun reject(command: RejectMessageCommand)

}
