package com.github.diogocerqueiralima.processor.common

import org.apache.kafka.common.serialization.Serde
import org.apache.kafka.streams.StreamsBuilder
import org.apache.kafka.streams.Topology
import org.apache.kafka.streams.kstream.Consumed

/**
 * Builds a topology that reads a topic once and hands every record to each pipeline.
 *
 * @property source the topic to read
 * @property pipelines the pipelines that receive the records
 */
class TopologyBuilder<K, V>(
    private val source: Source<K, V>,
    private val pipelines: List<Pipeline<K, V, *, *>>
) {

    /**
     * Adds the source and the pipelines to the builder and returns the resulting topology.
     */
    fun build(streamsBuilder: StreamsBuilder): Topology {
        val input = streamsBuilder.stream(source.name, Consumed.with(source.keySerde, source.valueSerde))
        pipelines.forEach { it.attach(streamsBuilder, input) }
        return streamsBuilder.build()
    }

    /**
     * A topic to read from.
     */
    data class Source<K, V>(val name: String, val keySerde: Serde<K>, val valueSerde: Serde<V>)

}
