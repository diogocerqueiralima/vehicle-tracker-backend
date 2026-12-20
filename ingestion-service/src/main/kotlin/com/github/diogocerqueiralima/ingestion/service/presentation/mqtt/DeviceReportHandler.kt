package com.github.diogocerqueiralima.ingestion.service.presentation.mqtt

import com.github.diogocerqueiralima.error.common.exceptions.OperationFailedException
import com.github.diogocerqueiralima.ingestion.service.application.commands.IngestDataCommand
import com.github.diogocerqueiralima.ingestion.service.application.commands.RejectMessageCommand
import com.github.diogocerqueiralima.schema.model.DataType
import com.github.diogocerqueiralima.ingestion.service.domain.ports.inbound.IngestionUseCase
import com.github.diogocerqueiralima.ingestion.service.presentation.mqtt.config.SubscriberConfig
import com.github.diogocerqueiralima.schema.proto.DeviceReport
import com.github.diogocerqueiralima.schema.utils.ReservedTopics
import com.google.protobuf.InvalidProtocolBufferException
import org.slf4j.LoggerFactory
import org.springframework.integration.IntegrationMessageHeaderAccessor
import org.springframework.integration.acks.SimpleAcknowledgment
import org.springframework.integration.annotation.ServiceActivator
import org.springframework.integration.mqtt.client.support.MqttHeaders
import org.springframework.messaging.Message
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.UUID

/**
 * Receives the reports that the devices publish over MQTT and passes them to the ingestion.
 *
 * @property useCase the ingestion of the device messages
 */
@Component
class DeviceReportHandler(
    private val useCase: IngestionUseCase
) {

    companion object {
        private val log = LoggerFactory.getLogger(DeviceReportHandler::class.java)
    }

    /**
     * Handles one message and acknowledges it once it is published.
     * No exception leaves this method: a failure is logged and the message is left unacknowledged.
     * A message from a topic without a valid device id or a known type of data is discarded.
     *
     * @param message the MQTT message, with the raw payload
     */
    @ServiceActivator(inputChannel = SubscriberConfig.MQTT_INBOUND_CHANNEL)
    fun handle(message: Message<ByteArray>) {
        try {
            val acknowledgment =
                message.headers[IntegrationMessageHeaderAccessor.ACKNOWLEDGMENT_CALLBACK] as SimpleAcknowledgment

            process(message)
            acknowledgment.acknowledge()
        } catch (e: Exception) {
            val topic = message.headers[MqttHeaders.RECEIVED_TOPIC]
            log.error("Could not handle a message of the topic {}, leaving it unacknowledged", topic, e)
        }
    }

    /**
     * Publishes the content of a message, or discards it if the topic is not expected.
     *
     * @param message the MQTT message, with the raw payload
     * @throws OperationFailedException if the message cannot be published
     */
    private fun process(message: Message<ByteArray>) {

        // 1. Extract the device id and the type of data from the topic
        val topic = message.headers[MqttHeaders.RECEIVED_TOPIC] as String
        val deviceTopic = ReservedTopics.extractDeviceTopic(topic)

        // 2. Discard messages of unexpected topics
        if (deviceTopic == null) {
            log.warn("Discarding a message of the unexpected topic {}", topic)
            return
        }

        // 3. Ingest the report or reject it if it cannot be decoded or ingested
        ingestOrReject(deviceTopic.deviceId, deviceTopic.dataType, message.payload)
    }

    /**
     * Ingests the report of a message. The message is rejected if it cannot be decoded or ingested,
     * unless the failure was in publishing it, which is propagated.
     *
     * @param deviceId the device that sent the message
     * @param type the kind of data, given by the topic the message came from
     * @param payload the raw payload of the message
     * @throws OperationFailedException if the message cannot be published
     */
    private fun ingestOrReject(deviceId: UUID, type: DataType, payload: ByteArray) {

        // 1. Decode the report
        val report = decode(type, payload)

        // 2. Reject the message if it is not a report of the expected type of data
        if (report == null) {
            useCase.reject(RejectMessageCommand(deviceId, type, payload))
            return
        }

        try {
            // 3. Ingest the report
            val timestamp = Instant.ofEpochMilli(report.timestamp)
            useCase.ingest(IngestDataCommand(deviceId, timestamp, type, dataOf(report)))
        } catch (e: OperationFailedException) {
            // 4. The report is fine but could not be published, so the broker has to keep it
            throw e
        } catch (e: Exception) {
            // 5. Reject the message if it cannot be ingested
            log.warn("Could not ingest a report of device {}, rejecting it", deviceId, e)
            useCase.reject(RejectMessageCommand(deviceId, type, payload))
        }
    }

    /**
     * Decodes a report, or returns null if it is not a report of the expected type of data.
     *
     * @param type the kind of data, given by the topic the message came from
     * @param payload the raw payload of the message
     * @return the decoded report, or null if it is not a report of the expected type of data
     */
    private fun decode(type: DataType, payload: ByteArray): DeviceReport? {

        val report = try {
            DeviceReport.parseFrom(payload)
        } catch (_: InvalidProtocolBufferException) {
            return null
        }

        return report.takeIf { it.dataCase == type.dataCase }
    }

    /**
     * The serialized data object of a decoded report.
     *
     * @param report the decoded report
     * @return the serialized data object of the report
     * @throws IllegalArgumentException if the report has no data
     */
    private fun dataOf(report: DeviceReport): ByteArray = when (report.dataCase) {
        DeviceReport.DataCase.POSITION -> report.position.toByteArray()
        DeviceReport.DataCase.DATA_NOT_SET -> error("The report has no data")
    }

}
