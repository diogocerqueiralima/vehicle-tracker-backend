package com.github.diogocerqueiralima.processor.position.presentation

import org.apache.kafka.streams.StreamsBuilder
import org.springframework.stereotype.Service

/**
 * Runs the Position Processor.
 *
 * Declares the topology on the builder managed by Spring, which starts it along with the application and closes it
 * on shutdown.
 *
 * @param streamsBuilder the builder that receives the topology
 */
@Service
class PositionProcessorService(streamsBuilder: StreamsBuilder) {

    init {
        PositionProcessorTopology().build(streamsBuilder)
    }

}
