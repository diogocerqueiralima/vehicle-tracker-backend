package com.github.diogocerqueiralima.ingestion.service.infrastructure.adapters

import com.github.diogocerqueiralima.error.common.exceptions.OperationFailedException
import com.github.diogocerqueiralima.ingestion.service.IngestionServiceApplication
import com.github.diogocerqueiralima.schema.utils.ReservedHeaders
import com.github.diogocerqueiralima.schema.utils.ReservedTopics
import com.github.diogocerqueiralima.schema.model.DataType
import com.github.diogocerqueiralima.ingestion.service.domain.model.DeviceData
import com.github.diogocerqueiralima.ingestion.service.domain.model.RejectedData
import com.github.diogocerqueiralima.ingestion.service.domain.ports.outbound.DeviceDataPublisher
import com.github.diogocerqueiralima.ingestion.service.domain.ports.outbound.RejectedDataPublisher
import org.apache.kafka.clients.consumer.ConsumerConfig
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.common.serialization.ByteArrayDeserializer
import org.apache.kafka.common.serialization.StringDeserializer
import org.springframework.boot.runApplication
import org.testcontainers.containers.GenericContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.kafka.KafkaContainer
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@Testcontainers
class PublishersIT {

    companion object {

        @Container
        @JvmStatic
        val kafka = KafkaContainer("apache/kafka:4.1.1")

        // The application only finishes starting once it is connected to an MQTT broker
        @Container
        @JvmStatic
        val broker: GenericContainer<*> =
            GenericContainer("eclipse-mosquitto:2.0.23")
                .withCommand("mosquitto", "-c", "/mosquitto-no-auth.conf")
                .withExposedPorts(1883)

    }

    private val deviceId = UUID.randomUUID()
    private val payload = byteArrayOf(1, 2, 3)

    @Test
    fun `publishes device data to the topic of its type`() {
        val eventId = UUID.randomUUID()

        application(kafka.bootstrapServers).use {
            it.getBean(DeviceDataPublisher::class.java)
                .publish(DeviceData(eventId, deviceId, DataType.POSITION, payload))
        }

        val record = consume(ReservedTopics.RAW_POSITIONS_TOPIC)
        assertEquals(deviceId.toString(), record.key())
        assertContentEquals(payload, record.value())
        assertEquals(eventId.toString(), record.header(ReservedHeaders.EVENT_ID))
    }

    @Test
    fun `publishes rejected data to the dead-letter topic`() {
        application(kafka.bootstrapServers).use {
            it.getBean(RejectedDataPublisher::class.java)
                .publish(RejectedData(DataType.POSITION, payload, deviceId))
        }

        val record = consume(ReservedTopics.DEAD_LETTER)
        assertEquals(deviceId.toString(), record.key())
        assertContentEquals(payload, record.value())
        assertEquals("POSITION", record.header(ReservedHeaders.TYPE))
    }

    @Test
    fun `fails when the broker cannot be reached`() {
        application("localhost:1", "--spring.kafka.producer.properties[max.block.ms]=500").use {
            val publisher = it.getBean(DeviceDataPublisher::class.java)

            assertFailsWith<OperationFailedException> {
                publisher.publish(DeviceData(UUID.randomUUID(), deviceId, DataType.POSITION, payload))
            }
        }
    }

    private fun application(bootstrapServers: String, vararg args: String) =
        runApplication<IngestionServiceApplication>(
            "--server.port=0",
            "--spring.kafka.bootstrap-servers=$bootstrapServers",
            "--mqtt.url=tcp://${broker.host}:${broker.getMappedPort(1883)}",
            "--mqtt.client-id=ingestion-service-test",
            *args
        )

    private fun consume(topic: String): ConsumerRecord<String, ByteArray> {
        val properties = mapOf<String, Any>(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG to kafka.bootstrapServers,
            ConsumerConfig.GROUP_ID_CONFIG to UUID.randomUUID().toString(),
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG to "earliest"
        )

        KafkaConsumer(properties, StringDeserializer(), ByteArrayDeserializer()).use {
            it.subscribe(listOf(topic))
            return it.poll(Duration.ofSeconds(10)).single()
        }
    }

    private fun ConsumerRecord<String, ByteArray>.header(name: String) = String(headers().lastHeader(name).value())

}
