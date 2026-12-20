package com.github.diogocerqueiralima.ingestion.service.presentation.mqtt

import com.github.diogocerqueiralima.error.common.exceptions.OperationFailedException
import com.github.diogocerqueiralima.ingestion.service.application.commands.IngestDataCommand
import com.github.diogocerqueiralima.ingestion.service.application.commands.RejectMessageCommand
import com.github.diogocerqueiralima.schema.model.DataType
import com.github.diogocerqueiralima.ingestion.service.domain.ports.inbound.IngestionUseCase
import com.github.diogocerqueiralima.schema.proto.DeviceReport
import com.github.diogocerqueiralima.schema.proto.Position
import jakarta.validation.ConstraintViolationException
import org.springframework.integration.IntegrationMessageHeaderAccessor
import org.springframework.integration.acks.SimpleAcknowledgment
import org.springframework.integration.mqtt.client.support.MqttHeaders
import org.springframework.messaging.support.MessageBuilder
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DeviceReportHandlerTest {

    private val ingested = mutableListOf<IngestDataCommand>()
    private val rejected = mutableListOf<RejectMessageCommand>()
    private var brokerDown = false
    private var ingestionFails = false
    private var publishingFails = false
    private var acknowledgments = 0

    private val handler = DeviceReportHandler(object : IngestionUseCase {
        override fun ingest(command: IngestDataCommand) {
            if (brokerDown) throw OperationFailedException("broker down", RuntimeException())
            if (publishingFails) throw OperationFailedException("cannot publish", RuntimeException())
            if (ingestionFails) error("cannot ingest")
            // The real use case validates the command before running
            if (command.timestamp == Instant.EPOCH) throw ConstraintViolationException(emptySet())
            ingested.add(command)
        }

        override fun reject(command: RejectMessageCommand) {
            if (brokerDown) throw OperationFailedException("broker down", RuntimeException())
            rejected.add(command)
        }
    })

    private val deviceId = UUID.randomUUID()
    private val topic = "/devices/$deviceId/data/position"
    private val position = Position.newBuilder().setLatitude(38.7).setLongitude(-9.1).build()
    private val report = DeviceReport.newBuilder().setTimestamp(1000).setPosition(position).build()

    @Test
    fun `ingests the data of a report and acknowledges it`() {
        handle(topic, report.toByteArray())

        val command = ingested.single()
        assertEquals(deviceId, command.deviceId)
        assertEquals(DataType.POSITION, command.type)
        assertEquals(Instant.ofEpochMilli(1000), command.timestamp)
        assertContentEquals(position.toByteArray(), command.payload)
        assertEquals(1, acknowledgments)
    }

    @Test
    fun `rejects the messages that cannot be decoded`() {
        val payloads = listOf(
            byteArrayOf(-1, -1, -1),
            report.toBuilder().clearTimestamp().build().toByteArray(),
            report.toBuilder().clearPosition().build().toByteArray()
        )

        payloads.forEach { handle(topic, it) }

        assertEquals(payloads.size, rejected.size)
        rejected.zip(payloads).forEach { (command, payload) -> assertContentEquals(payload, command.data) }
        assertTrue(ingested.isEmpty())
        assertEquals(payloads.size, acknowledgments)
    }

    @Test
    fun `discards the messages of unexpected topics`() {
        handle("/devices/not-a-uuid/data/position", report.toByteArray())
        handle("/devices/$deviceId/data/unknown", report.toByteArray())

        assertTrue(ingested.isEmpty())
        assertTrue(rejected.isEmpty())
        assertEquals(2, acknowledgments)
    }

    @Test
    fun `rejects a report that fails to be ingested`() {
        ingestionFails = true

        handle(topic, report.toByteArray())

        assertContentEquals(report.toByteArray(), rejected.single().data)
        assertEquals(1, acknowledgments)
    }

    @Test
    fun `does not acknowledge a message that cannot be published nor rejected`() {
        brokerDown = true

        handle(topic, report.toByteArray())

        assertEquals(0, acknowledgments)
    }

    @Test
    fun `does not propagate the failure of a message without the expected headers`() {
        handler.handle(MessageBuilder.withPayload(report.toByteArray()).build())

        assertTrue(ingested.isEmpty())
        assertTrue(rejected.isEmpty())
    }

    @Test
    fun `keeps a report that cannot be published out of the dead-letter topic`() {
        publishingFails = true

        handle(topic, report.toByteArray())

        assertTrue(rejected.isEmpty())
        assertEquals(0, acknowledgments)
    }

    private fun handle(topic: String, payload: ByteArray) {
        val acknowledgment = SimpleAcknowledgment { acknowledgments++ }

        handler.handle(
            MessageBuilder.withPayload(payload)
                .setHeader(MqttHeaders.RECEIVED_TOPIC, topic)
                .setHeader(IntegrationMessageHeaderAccessor.ACKNOWLEDGMENT_CALLBACK, acknowledgment)
                .build()
        )
    }

}
