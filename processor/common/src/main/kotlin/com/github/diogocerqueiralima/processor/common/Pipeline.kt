package com.github.diogocerqueiralima.processor.common

import org.apache.kafka.common.serialization.Serde
import org.apache.kafka.streams.StreamsBuilder
import org.apache.kafka.streams.kstream.KStream
import org.apache.kafka.streams.kstream.Produced
import org.apache.kafka.streams.processor.api.ProcessorSupplier

/**
 * A processor and the topic that receives what it forwards.
 *
 * @property processor creates a new processor on each call
 * @property sink where the output of the processor is published
 */
class Pipeline<KIn, VIn, KOut, VOut>(
    private val processor: () -> Processor<KIn, VIn, KOut, VOut>,
    private val sink: Sink<KOut, VOut>
) {

    /**
     * Adds this pipeline to the topology, reading from the given stream.
     */
    fun attach(builder: StreamsBuilder, input: KStream<KIn, VIn>) {

        // 1. Register the stores of the processor
        val stores = processor().stores()
        stores.forEach { builder.addStateStore(it) }

        // 2. Give each task its own processor, connected to those stores
        input
            .process(
                ProcessorSupplier { processor() },
                *stores.map { it.name() }.toTypedArray()
            )
            .to(sink.name, Produced.with(sink.keySerde, sink.valueSerde))
    }

    /**
     * A topic to publish to.
     */
    data class Sink<K, V>(val name: String, val keySerde: Serde<K>, val valueSerde: Serde<V>)

}
