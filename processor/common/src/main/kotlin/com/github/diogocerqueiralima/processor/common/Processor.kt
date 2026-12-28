package com.github.diogocerqueiralima.processor.common

import org.apache.kafka.streams.processor.api.ContextualProcessor
import org.apache.kafka.streams.state.KeyValueStore
import org.apache.kafka.streams.state.StoreBuilder

/**
 * Base of the processors. An instance serves a single task, so it must not be shared.
 */
abstract class Processor<KIn, VIn, KOut, VOut> : ContextualProcessor<KIn, VIn, KOut, VOut>() {

    /**
     * The state stores this processor uses. Their names must be unique in the topology.
     */
    abstract fun stores(): List<StoreBuilder<*>>

    /**
     * The state store with the given name, which must be one of [stores].
     */
    protected fun <K, V> store(name: String): KeyValueStore<K, V> =
        context().getStateStore(name)

}
