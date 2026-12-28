package com.github.diogocerqueiralima.processor.common

import org.apache.kafka.common.serialization.Serdes
import org.apache.kafka.streams.StreamsBuilder
import org.apache.kafka.streams.StreamsConfig
import org.apache.kafka.streams.TopologyTestDriver
import org.apache.kafka.streams.processor.api.Record
import org.apache.kafka.streams.state.StoreBuilder
import org.apache.kafka.streams.state.Stores
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Checks how the records of the source reach the pipelines.
 */
class TopologyBuilderTest {

    @Test
    fun `hands every record to each pipeline, each with its own store and sink`() {
        val strings = Serdes.String()
        val builder = StreamsBuilder()
        val topology = TopologyBuilder(
            source = TopologyBuilder.Source("input", strings, strings),
            pipelines = listOf(
                Pipeline({ CountingProcessor("first") }, Pipeline.Sink("first-output", strings, strings)),
                Pipeline({ CountingProcessor("second") }, Pipeline.Sink("second-output", strings, strings))
            )
        ).build(builder)
        val config = Properties().apply {
            put(StreamsConfig.APPLICATION_ID_CONFIG, "test")
            put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "unused:9092")
        }

        TopologyTestDriver(topology, config).use { driver ->
            val input = driver.createInputTopic("input", strings.serializer(), strings.serializer())
            input.pipeInput("device", "a")
            input.pipeInput("device", "b")

            for (name in listOf("first", "second")) {
                val output = driver.createOutputTopic("$name-output", strings.deserializer(), strings.deserializer())
                assertEquals(listOf("$name:1", "$name:2"), output.readValuesToList())
            }
        }
    }

    /**
     * Forwards how many records of a key it has seen.
     */
    private class CountingProcessor(private val name: String) : Processor<String, String, String, String>() {

        override fun stores(): List<StoreBuilder<*>> = listOf(
            Stores.keyValueStoreBuilder(Stores.inMemoryKeyValueStore(name), Serdes.String(), Serdes.Integer())
        )

        override fun process(record: Record<String, String>) {
            val counts = store<String, Int>(name)
            val count = (counts.get(record.key()) ?: 0) + 1
            counts.put(record.key(), count)
            context().forward(record.withValue("$name:$count"))
        }

    }

}
