package com.github.diogocerqueiralima.processor.position.presentation

import com.github.diogocerqueiralima.processor.common.Pipeline
import com.github.diogocerqueiralima.processor.common.TopologyBuilder
import com.github.diogocerqueiralima.processor.position.presentation.processor.PointProcessor
import com.github.diogocerqueiralima.schema.serdes.PointSerde
import com.github.diogocerqueiralima.schema.serdes.PositionSerde
import com.github.diogocerqueiralima.schema.utils.ReservedTopics.PROCESSED_POSITIONS_TOPIC
import com.github.diogocerqueiralima.schema.utils.ReservedTopics.RAW_POSITIONS_TOPIC
import org.apache.kafka.common.serialization.Serdes
import org.apache.kafka.streams.StreamsBuilder
import org.apache.kafka.streams.Topology

/**
 * The topology of the Position Processor.
 */
class PositionProcessorTopology {

    /**
     * Adds the topology to the builder and returns it.
     */
    fun build(streamsBuilder: StreamsBuilder): Topology {

        return TopologyBuilder(
            source = TopologyBuilder.Source(
                name = RAW_POSITIONS_TOPIC,
                keySerde = Serdes.UUID(),
                valueSerde = PositionSerde()
            ),
            pipelines = listOf(
                Pipeline(
                    processor = { PointProcessor() },
                    sink = Pipeline.Sink(
                        name = PROCESSED_POSITIONS_TOPIC,
                        keySerde = Serdes.UUID(),
                        valueSerde = PointSerde()
                    )
                )
            )
        ).build(streamsBuilder)
    }

}
