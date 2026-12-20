package com.github.diogocerqueiralima.ingestion.service

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

/**
 * Entry point of the ingestion service.
 */
@SpringBootApplication
class IngestionServiceApplication

/**
 * Starts the ingestion service.
 */
fun main(args: Array<String>) {
    runApplication<IngestionServiceApplication>(*args)
}
