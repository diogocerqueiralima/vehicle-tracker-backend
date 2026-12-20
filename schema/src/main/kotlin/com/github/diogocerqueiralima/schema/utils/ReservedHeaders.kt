package com.github.diogocerqueiralima.schema.utils

/**
 * The names of the Kafka headers that the services of the system share. Their values are UTF-8 text.
 */
object ReservedHeaders {

    /** The UUIDv7 that identifies an event across topics. */
    const val EVENT_ID = "eventId"

    /** The kind of data of a message in the dead-letter topic. */
    const val TYPE = "type"

}
