package com.github.diogocerqueiralima.ingestion.service.application.usecases

import com.github.diogocerqueiralima.error.common.exceptions.OperationFailedException
import com.github.diogocerqueiralima.ingestion.service.application.commands.IngestDataCommand
import com.github.diogocerqueiralima.ingestion.service.application.commands.RejectMessageCommand
import com.github.diogocerqueiralima.schema.model.DataType
import com.github.diogocerqueiralima.ingestion.service.domain.model.DeviceData
import com.github.diogocerqueiralima.ingestion.service.domain.model.RejectedData
import com.github.diogocerqueiralima.ingestion.service.domain.ports.outbound.DeviceDataPublisher
import com.github.diogocerqueiralima.ingestion.service.domain.ports.outbound.RejectedDataPublisher
import com.github.diogocerqueiralima.schema.utils.UUIDv7
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class IngestionUseCaseImplTest {

    private val published = mutableListOf<DeviceData>()
    private val rejected = mutableListOf<RejectedData>()
    private val useCase = IngestionUseCaseImpl(
        object : DeviceDataPublisher {
            override fun publish(data: DeviceData) {
                published.add(data)
            }
        },
        object : RejectedDataPublisher {
            override fun publish(rejectedData: RejectedData) {
                rejected.add(rejectedData)
            }
        }
    )

    private val deviceId = UUID.randomUUID()
    private val timestamp = Instant.parse("2026-01-02T03:04:05.678Z")
    private val payload = byteArrayOf(1, 2, 3)

    @Test
    fun `ingest publishes the payload as it is, with an event id of the report time`() {
        useCase.ingest(IngestDataCommand(deviceId, timestamp, DataType.POSITION, payload))

        val data = published.single()
        assertEquals(deviceId, data.deviceId)
        assertEquals(DataType.POSITION, data.type)
        assertContentEquals(payload, data.payload)
        assertEquals(7, data.eventId.version())
        assertEquals(timestamp.toEpochMilli(), UUIDv7.extractTimestamp(data.eventId))
        assertTrue(rejected.isEmpty())
    }

    @Test
    fun `reject publishes the message as rejected data`() {
        useCase.reject(RejectMessageCommand(deviceId, DataType.POSITION, payload))

        val data = rejected.single()
        assertEquals(deviceId, data.deviceId)
        assertEquals(DataType.POSITION, data.type)
        assertContentEquals(payload, data.data)
        assertTrue(published.isEmpty())
    }

    @Test
    fun `ingest lets a publishing failure reach the caller`() {
        val failing = IngestionUseCaseImpl(
            object : DeviceDataPublisher {
                override fun publish(data: DeviceData) =
                    throw OperationFailedException("broker down", RuntimeException())
            },
            object : RejectedDataPublisher {
                override fun publish(rejectedData: RejectedData) = Unit
            }
        )

        assertFailsWith<OperationFailedException> {
            failing.ingest(IngestDataCommand(deviceId, timestamp, DataType.POSITION, payload))
        }
    }

}
