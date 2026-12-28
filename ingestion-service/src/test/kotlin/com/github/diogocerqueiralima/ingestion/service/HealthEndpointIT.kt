package com.github.diogocerqueiralima.ingestion.service

import org.springframework.boot.runApplication
import org.testcontainers.containers.GenericContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MQTT_PORT = 1883

/**
 * Checks the health endpoint that Kubernetes probes, over HTTP and without credentials.
 */
@Testcontainers
class HealthEndpointIT {

    companion object {

        // The application only finishes starting once it is connected to an MQTT broker
        @Container
        @JvmStatic
        val broker: GenericContainer<*> =
            GenericContainer("eclipse-mosquitto:2.0.23")
                .withCommand("mosquitto", "-c", "/mosquitto-no-auth.conf")
                .withExposedPorts(MQTT_PORT)

    }

    @Test
    fun `reports UP to a probe without credentials and exposes no other endpoint`() {
        runApplication<IngestionServiceApplication>(
            "--server.port=0",
            "--spring.kafka.bootstrap-servers=localhost:1",
            "--mqtt.url=tcp://${broker.host}:${broker.getMappedPort(MQTT_PORT)}",
            "--mqtt.client-id=ingestion-service-test"
        ).use {
            val port = it.environment.getRequiredProperty("local.server.port")

            HttpClient.newHttpClient().use { client ->
                fun get(path: String) = client.send(
                    HttpRequest.newBuilder(URI("http://localhost:$port$path")).build(),
                    HttpResponse.BodyHandlers.ofString()
                )

                val health = get("/actuator/health")

                assertEquals(200, health.statusCode())
                assertTrue(health.body().contains("\"status\":\"UP\""), health.body())
                assertEquals(404, get("/actuator/env").statusCode())
            }
        }
    }

}
