package com.github.diogocerqueiralima.processor.position.presentation.config

import org.apache.kafka.streams.StreamsConfig
import org.apache.kafka.streams.errors.LogAndContinueExceptionHandler
import org.apache.kafka.streams.errors.LogAndContinueProcessingExceptionHandler
import org.springframework.boot.kafka.autoconfigure.KafkaConfigBuilder
import org.springframework.boot.kafka.autoconfigure.KafkaConnectionDetails
import org.springframework.boot.kafka.autoconfigure.KafkaProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.annotation.EnableKafkaStreams
import org.springframework.kafka.annotation.KafkaStreamsDefaultConfiguration
import org.springframework.kafka.config.KafkaStreamsConfiguration

/**
 * Enables Kafka Streams and configures how it handles records that fail.
 */
@Configuration
@EnableKafkaStreams
class KafkaStreamsConfig {

    /**
     * The streams configuration: the `spring.kafka` properties plus the exception handlers.
     *
     * @param kafkaProperties the `spring.kafka` properties
     * @param connectionDetails how to reach the broker
     */
    @Bean(name = [KafkaStreamsDefaultConfiguration.DEFAULT_STREAMS_CONFIG_BEAN_NAME])
    fun kafkaStreamsConfiguration(
        kafkaProperties: KafkaProperties,
        connectionDetails: KafkaConnectionDetails
    ): KafkaStreamsConfiguration {

        // 1. This bean replaces the one from Spring Boot, so it starts from the application properties
        val properties = KafkaConfigBuilder.of(kafkaProperties)
            .streams()
            .withConnectionDetails(connectionDetails)
            .build()

        // 2. The Ingestion Service does not check the values, so a payload that cannot be read is logged and skipped
        properties[StreamsConfig.DESERIALIZATION_EXCEPTION_HANDLER_CLASS_CONFIG] =
            LogAndContinueExceptionHandler::class.java.name

        // 3. A record that fails while being processed is logged and skipped instead of stopping the processor
        properties[StreamsConfig.PROCESSING_EXCEPTION_HANDLER_CLASS_CONFIG] =
            LogAndContinueProcessingExceptionHandler::class.java.name

        return KafkaStreamsConfiguration(properties)
    }

}
