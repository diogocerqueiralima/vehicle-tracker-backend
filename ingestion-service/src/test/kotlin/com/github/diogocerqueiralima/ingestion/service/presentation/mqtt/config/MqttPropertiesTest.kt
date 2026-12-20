package com.github.diogocerqueiralima.ingestion.service.presentation.mqtt.config

import jakarta.validation.Validation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MqttPropertiesTest {

    private val validator = Validation.buildDefaultValidatorFactory().validator

    @Test
    fun `accepts a url and a client id without a certificate`() {
        assertTrue(validator.validate(MqttProperties("tcp://localhost:1883", "ingestion-service")).isEmpty())
    }

    @Test
    fun `requires the url and the client id`() {
        val violations = validator.validate(MqttProperties("", " "))

        assertEquals(setOf("url", "clientId"), violations.map { it.propertyPath.toString() }.toSet())
    }

    @Test
    fun `requires a host and a port in the url`() {
        listOf("localhost:1883", "tcp://localhost", "not a url").forEach { url ->
            val violations = validator.validate(MqttProperties(url, "ingestion-service"))

            assertEquals("urlWithHostAndPort", violations.single().propertyPath.toString(), url)
        }
    }

    @Test
    fun `requires a certificate for an ssl url`() {
        val violations = validator.validate(MqttProperties("ssl://localhost:8883", "ingestion-service"))

        assertEquals("certificatePresentForSsl", violations.single().propertyPath.toString())
        assertTrue(validator.validate(MqttProperties("ssl://localhost:8883", "id", "client.p12")).isEmpty())
    }

}
