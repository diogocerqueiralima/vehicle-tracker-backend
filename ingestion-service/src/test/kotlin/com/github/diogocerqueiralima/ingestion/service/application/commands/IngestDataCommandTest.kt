package com.github.diogocerqueiralima.ingestion.service.application.commands

import com.github.diogocerqueiralima.schema.model.DataType
import jakarta.validation.Validation
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IngestDataCommandTest {

    private val validator = Validation.buildDefaultValidatorFactory().validator

    @Test
    fun `accepts a timestamp after the epoch`() {
        assertTrue(validator.validate(command(Instant.ofEpochMilli(1))).isEmpty())
    }

    @Test
    fun `rejects a timestamp that is not after the epoch`() {
        listOf(Instant.EPOCH, Instant.ofEpochMilli(-1)).forEach {
            val violation = validator.validate(command(it)).single()

            assertEquals("timestamp", violation.propertyPath.toString())
        }
    }

    private fun command(timestamp: Instant) =
        IngestDataCommand(UUID.randomUUID(), timestamp, DataType.POSITION, byteArrayOf(1))

}
