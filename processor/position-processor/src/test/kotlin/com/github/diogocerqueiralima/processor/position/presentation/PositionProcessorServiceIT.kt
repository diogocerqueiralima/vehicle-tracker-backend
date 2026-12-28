package com.github.diogocerqueiralima.processor.position.presentation

import com.github.diogocerqueiralima.processor.position.PositionProcessorApplication
import com.github.diogocerqueiralima.schema.proto.FixType
import com.github.diogocerqueiralima.schema.proto.Point
import com.github.diogocerqueiralima.schema.proto.Position
import com.github.diogocerqueiralima.schema.serdes.PointSerde
import com.github.diogocerqueiralima.schema.utils.ReservedHeaders
import com.github.diogocerqueiralima.schema.utils.ReservedTopics
import org.apache.kafka.clients.admin.Admin
import org.apache.kafka.clients.admin.AdminClientConfig
import org.apache.kafka.clients.admin.NewTopic
import org.apache.kafka.clients.consumer.ConsumerConfig
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerConfig
import org.apache.kafka.clients.producer.ProducerRecord
import org.apache.kafka.common.serialization.ByteArraySerializer
import org.apache.kafka.common.serialization.UUIDDeserializer
import org.apache.kafka.common.serialization.UUIDSerializer
import org.apache.kafka.streams.KafkaStreams
import org.apache.kafka.streams.StreamsConfig
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.io.TempDir
import org.springframework.boot.runApplication
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.kafka.config.StreamsBuilderFactoryBean
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.kafka.KafkaContainer
import java.nio.file.Path
import java.time.Duration
import java.util.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Checks that the Position Processor application processes positions from a real Kafka broker.
 */
@Testcontainers
class PositionProcessorServiceIT {

    companion object {

        @Container
        @JvmStatic
        val kafka = KafkaContainer("apache/kafka:4.1.1")

        @BeforeAll
        @JvmStatic
        fun createTopics() {
            Admin.create(mapOf<String, Any>(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG to kafka.bootstrapServers)).use {
                val topics = listOf(ReservedTopics.RAW_POSITIONS_TOPIC, ReservedTopics.PROCESSED_POSITIONS_TOPIC)
                it.createTopics(topics.map { name -> NewTopic(name, 1, 1) }).all().get()
            }
        }

    }

    /** The application id followed by the process id that Kafka Streams generates, without any suffix. */
    private val streamThreadName = Regex("position-processor-[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}-StreamThread-1")

    @TempDir
    lateinit var stateDirectory: Path

    @Test
    fun `publishes a point for each position with a fix, in order, to the processed topic`() {
        val deviceId = UUID.randomUUID()

        // 1. The records to skip go in the middle, so the last point proves the processor went past them
        produce(
            deviceId,
            "first" to position(1.0, FixType.FIX_3D).toByteArray(),
            "no-fix" to position(2.0, FixType.NO_FIX).toByteArray(),
            "unreadable" to byteArrayOf(-1),
            "no-value" to null,
            "last" to position(3.0, FixType.FIX_2D).toByteArray()
        )

        // 2. Run the application until both points arrive
        val records = startApplication().use { consume(2) }

        // 3. The stream committed its offsets under its own consumer group
        assertFalse(committedOffsets("position-processor").isEmpty())

        assertEquals(listOf(deviceId, deviceId), records.map { it.key() })
        assertEquals(listOf("first", "last"), records.map { it.eventId() })
        assertEquals(listOf(1.0, 3.0), records.map { it.value()!!.latitude })
        assertEquals(92.5f, records[0].value()!!.altitude)
        assertFalse(records[1].value()!!.hasAltitude())
        assertEquals(18.52f, records[0].value()!!.speed, 0.0001f)
    }

    @Test
    fun `runs a single stream with the application id and closes it on shutdown`() {
        val application = startApplication()
        val kafkaStreams: KafkaStreams

        application.use {
            // 1. Only one stream is declared, configured with the expected application id
            val factory = it.getBeansOfType(StreamsBuilderFactoryBean::class.java).values.single()
            assertEquals("position-processor", factory.streamsConfiguration!![StreamsConfig.APPLICATION_ID_CONFIG])

            kafkaStreams = factory.kafkaStreams!!
            awaitRunning(kafkaStreams)

            // 2. Only one stream is running in the process, and its thread is named after the application id
            val thread = streamThreads().single()
            assertTrue(thread.matches(streamThreadName), thread)
            assertEquals(listOf(thread), kafkaStreams.metadataForLocalThreads().map { metadata -> metadata.threadName() })
        }

        // 3. Closing the application closes that stream and leaves no other behind
        assertEquals(KafkaStreams.State.NOT_RUNNING, kafkaStreams.state())
        assertEquals(emptyList(), streamThreads())
    }

    /**
     * The names of the live Kafka Streams threads, from any instance in the process.
     */
    private fun streamThreads(): List<String> =
        Thread.getAllStackTraces().keys.filter { it.isAlive }.map { it.name }
            // The network threads of the clients also carry the name of their stream thread, but as a prefix
            .filter { it.matches(Regex(".*-StreamThread-\\d+")) }

    private fun awaitRunning(kafkaStreams: KafkaStreams) {
        val deadline = System.nanoTime() + Duration.ofSeconds(60).toNanos()
        while (kafkaStreams.state() != KafkaStreams.State.RUNNING && System.nanoTime() < deadline) {
            Thread.sleep(100)
        }
        assertEquals(KafkaStreams.State.RUNNING, kafkaStreams.state())
    }

    private fun committedOffsets(groupId: String) =
        Admin.create(mapOf<String, Any>(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG to kafka.bootstrapServers)).use {
            it.listConsumerGroupOffsets(groupId).partitionsToOffsetAndMetadata().get()
        }

    private fun startApplication(): ConfigurableApplicationContext =
        runApplication<PositionProcessorApplication>(
            "--spring.kafka.bootstrap-servers=${kafka.bootstrapServers}",
            "--spring.kafka.streams.state-dir=$stateDirectory"
        )

    private fun produce(deviceId: UUID, vararg values: Pair<String, ByteArray?>) {
        val properties = mapOf<String, Any>(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG to kafka.bootstrapServers)

        KafkaProducer(properties, UUIDSerializer(), ByteArraySerializer()).use { producer ->
            values.forEach { (eventId, value) ->
                val record = ProducerRecord(ReservedTopics.RAW_POSITIONS_TOPIC, deviceId, value)
                record.headers().add(ReservedHeaders.EVENT_ID, eventId.toByteArray())
                producer.send(record).get()
            }
        }
    }

    /**
     * Reads the processed topic until it has the expected number of records.
     */
    private fun consume(count: Int): List<ConsumerRecord<UUID, Point?>> {
        val properties = mapOf<String, Any>(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG to kafka.bootstrapServers,
            ConsumerConfig.GROUP_ID_CONFIG to UUID.randomUUID().toString(),
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG to "earliest"
        )
        val records = mutableListOf<ConsumerRecord<UUID, Point?>>()
        val deadline = System.nanoTime() + Duration.ofSeconds(60).toNanos()

        KafkaConsumer(properties, UUIDDeserializer(), PointSerde().deserializer()).use { consumer ->
            consumer.subscribe(listOf(ReservedTopics.PROCESSED_POSITIONS_TOPIC))
            while (records.size < count && System.nanoTime() < deadline) {
                consumer.poll(Duration.ofMillis(500)).forEach { records.add(it) }
            }
        }

        assertEquals(count, records.size, "records in the processed topic")
        return records
    }

    private fun ConsumerRecord<UUID, Point?>.eventId() =
        String(headers().lastHeader(ReservedHeaders.EVENT_ID).value())

    private fun position(latitude: Double, fixType: FixType): Position =
        Position.newBuilder()
            .setLatitude(latitude)
            .setLongitude(-9.1386)
            .setAltitude(92.5f)
            .setSpeed(36f)
            .setFixType(fixType)
            .build()

}
