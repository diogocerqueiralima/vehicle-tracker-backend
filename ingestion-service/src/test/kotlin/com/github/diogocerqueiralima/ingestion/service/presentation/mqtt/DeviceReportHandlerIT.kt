package com.github.diogocerqueiralima.ingestion.service.presentation.mqtt

import com.github.diogocerqueiralima.ingestion.service.IngestionServiceApplication
import com.github.diogocerqueiralima.schema.utils.ReservedTopics
import com.github.diogocerqueiralima.schema.proto.DeviceReport
import com.github.diogocerqueiralima.schema.proto.Position
import com.hivemq.client.mqtt.datatypes.MqttQos
import com.hivemq.client.mqtt.mqtt5.Mqtt5Client
import org.apache.kafka.clients.consumer.ConsumerConfig
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.common.serialization.ByteArrayDeserializer
import org.apache.kafka.common.serialization.StringDeserializer
import org.springframework.boot.runApplication
import org.testcontainers.containers.GenericContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.kafka.KafkaContainer
import org.testcontainers.utility.DockerImageName
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

private const val MQTT_PORT = 1883

@Testcontainers
class DeviceReportHandlerIT {

    companion object {

        @Container
        @JvmStatic
        val kafka = KafkaContainer("apache/kafka:4.1.1")

        @Container
        @JvmStatic
        val broker: GenericContainer<*> =
            GenericContainer(DockerImageName.parse("docker.io/library/eclipse-mosquitto:2.0.23"))
                .withCommand("mosquitto", "-c", "/mosquitto-no-auth.conf")
                .withExposedPorts(MQTT_PORT)

    }

    @Test
    fun `publishes to Kafka the position a device reports over MQTT`() {
        val deviceId = UUID.randomUUID()
        val position = Position.newBuilder().setLatitude(38.7).setLongitude(-9.1).build()
        val report = DeviceReport.newBuilder().setTimestamp(1000).setPosition(position).build()

        val device = Mqtt5Client.builder()
            .serverHost(broker.host)
            .serverPort(broker.getMappedPort(MQTT_PORT))
            .buildBlocking()

        runApplication<IngestionServiceApplication>(
            "--server.port=0",
            "--mqtt.url=tcp://${broker.host}:${broker.getMappedPort(MQTT_PORT)}",
            "--spring.kafka.bootstrap-servers=${kafka.bootstrapServers}"
        ).use {
            device.connect()

            try {
                consumer().use { consumer ->
                    consumer.subscribe(listOf(ReservedTopics.RAW_POSITIONS_TOPIC))

                    // The subscription of the service is asynchronous, so publish until a record arrives
                    val record = (1..20).firstNotNullOf {
                        device.publishWith()
                            .topic("/devices/$deviceId/data/position")
                            .qos(MqttQos.AT_LEAST_ONCE)
                            .payload(report.toByteArray())
                            .send()
                        consumer.poll(Duration.ofSeconds(1)).firstOrNull()
                    }

                    assertEquals(deviceId.toString(), record.key())
                    assertContentEquals(position.toByteArray(), record.value())

                    // A report without timestamp fails the validation of the use case, so it is rejected
                    val invalid = report.toBuilder().clearTimestamp().build().toByteArray()
                    consumer.subscribe(listOf(ReservedTopics.DEAD_LETTER))
                    device.publishWith()
                        .topic("/devices/$deviceId/data/position")
                        .qos(MqttQos.AT_LEAST_ONCE)
                        .payload(invalid)
                        .send()

                    val rejected = (1..20).firstNotNullOf { consumer.poll(Duration.ofSeconds(1)).firstOrNull() }
                    assertContentEquals(invalid, rejected.value())
                }
            } finally {
                device.disconnect()
            }
        }
    }

    private fun consumer() = KafkaConsumer(
        mapOf<String, Any>(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG to kafka.bootstrapServers,
            ConsumerConfig.GROUP_ID_CONFIG to UUID.randomUUID().toString(),
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG to "earliest"
        ),
        StringDeserializer(),
        ByteArrayDeserializer()
    )

}
