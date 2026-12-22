package com.github.diogocerqueiralima.identity.service

import org.springframework.boot.SpringBootConfiguration
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.runApplication
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Checks the health endpoint that Kubernetes probes, over HTTP and without credentials.
 *
 * Only the auto-configuration is started, with the real `application.yml`: the whole service needs a TPM
 * backed keystore, which is not available in the tests.
 */
class HealthEndpointIT {

    @SpringBootConfiguration
    @EnableAutoConfiguration(
        excludeName = [
            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
            "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
            "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration"
        ]
    )
    class WebOnlyApplication

    @Test
    fun `reports UP to a probe without credentials and exposes no other endpoint`() {
        runApplication<WebOnlyApplication>("--server.port=0").use {
            val port = it.environment.getRequiredProperty("local.server.port")

            HttpClient.newHttpClient().use { client ->
                fun get(path: String) = client.send(
                    HttpRequest.newBuilder(URI("http://localhost:$port$path")).build(),
                    HttpResponse.BodyHandlers.ofString()
                )

                val health = get("/identity/actuator/health")

                assertEquals(200, health.statusCode())
                assertTrue(health.body().contains("\"status\":\"UP\""), health.body())
                assertEquals(404, get("/identity/actuator/env").statusCode())
            }
        }
    }

}
