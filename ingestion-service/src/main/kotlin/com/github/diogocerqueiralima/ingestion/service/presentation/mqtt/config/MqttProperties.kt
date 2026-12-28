package com.github.diogocerqueiralima.ingestion.service.presentation.mqtt.config

import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.net.URI

/**
 * The connection to the MQTT broker, read from the `mqtt` properties.
 *
 * @property url URL of the broker, such as `tcp://localhost:1883` or `ssl://localhost:8883`
 * @property clientId id of this client on the broker, unique among the connected clients
 * @property certificatePath path to the PKCS12 client certificate, without password, only needed for `ssl` URLs
 * @property sessionExpirySeconds how long the broker keeps the messages for this service while it is disconnected
 */
@Validated
@ConfigurationProperties("mqtt")
data class MqttProperties(
    @field:NotBlank(message = "MQTT_URL is required")
    val url: String,
    @field:NotBlank(message = "MQTT_CLIENT_ID is required")
    val clientId: String,
    val certificatePath: String = "",
    @field:Positive(message = "MQTT_SESSION_EXPIRY_SECONDS must be positive")
    val sessionExpirySeconds: Long = 3600
) {

    /** Whether the URL has a host and a port. A blank URL is reported as missing instead. */
    @get:AssertTrue(message = "MQTT_URL must have a host and a port")
    val isUrlWithHostAndPort: Boolean
        get() {
            if (url.isBlank()) return true
            val uri = runCatching { URI(url) }.getOrNull() ?: return false
            return uri.host != null && uri.port > 0
        }

    /** Whether there is a certificate when the URL needs one. */
    @get:AssertTrue(message = "MQTT_CERTIFICATE_PATH is required for an ssl:// broker")
    val isCertificatePresentForSsl: Boolean
        get() = !url.startsWith("ssl:") || certificatePath.isNotBlank()

}
