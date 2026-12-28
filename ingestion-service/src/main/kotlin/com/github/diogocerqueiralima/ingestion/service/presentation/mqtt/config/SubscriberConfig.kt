package com.github.diogocerqueiralima.ingestion.service.presentation.mqtt.config

import com.github.diogocerqueiralima.schema.utils.ReservedTopics
import com.hivemq.client.mqtt.lifecycle.MqttDisconnectSource
import com.hivemq.client.mqtt.mqtt5.Mqtt5Client
import com.hivemq.client.mqtt.mqtt5.message.connect.Mqtt5Connect
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.integration.channel.DirectChannel
import org.springframework.integration.config.EnableIntegration
import org.springframework.integration.mqtt.client.core.Mqtt5ClientManager
import org.springframework.integration.mqtt.client.inbound.Mqtt5MessageDrivenChannelAdapter
import org.springframework.messaging.MessageChannel
import java.io.FileInputStream
import java.net.URI
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory

/**
 * Creates the subscription to the device reports and its connection to the MQTT broker.
 */
@Configuration
@EnableIntegration
@EnableConfigurationProperties(MqttProperties::class)
class SubscriberConfig {

    companion object {

        /** The channel of the messages received over MQTT. */
        const val MQTT_INBOUND_CHANNEL = "mqttInboundChannel"

        private val log = LoggerFactory.getLogger(SubscriberConfig::class.java)

    }

    /**
     * The owner of the MQTT client. It connects when the application starts and disconnects when it stops,
     * and the client reconnects by itself if the connection is lost.
     *
     * @param mqtt the connection to the broker
     * @return the client manager
     */
    @Bean
    fun mqttClientManager(mqtt: MqttProperties): Mqtt5ClientManager {

        val url = URI(mqtt.url)

        val builder = Mqtt5Client.builder()
            .identifier(mqtt.clientId)
            .serverHost(url.host)
            .serverPort(url.port)
            .automaticReconnectWithDefaultConfig()
            .addDisconnectedListener { context ->
                if (context.source != MqttDisconnectSource.USER) {
                    log.error("Not connected to the broker", context.cause)
                }
            }

        if (url.scheme == "ssl") {
            builder.sslConfig().keyManagerFactory(keyManagerFactory(mqtt)).applySslConfig()
        }

        return Mqtt5ClientManager(builder.buildBlocking().config).apply {
            setMqttConnect(
                Mqtt5Connect.builder()
                    .cleanStart(false)
                    .sessionExpiryInterval(mqtt.sessionExpirySeconds)
                    .build()
            )
        }
    }

    /**
     * The channel of the received messages. It is direct, so they are handled on the thread that receives them.
     *
     * @return the message channel
     */
    @Bean(MQTT_INBOUND_CHANNEL)
    fun mqttInboundChannel(): MessageChannel = DirectChannel()

    /**
     * The inbound adapter that receives the reports. The messages are acknowledged by their handler.
     *
     * @param clientManager the owner of the MQTT client
     * @param inboundChannel where the received messages go
     * @return the inbound adapter
     */
    @Bean
    @Suppress("UsePropertyAccessSyntax") // The getters are protected, so the property syntax does not compile
    fun mqttInboundAdapter(
        clientManager: Mqtt5ClientManager,
        @Qualifier(MQTT_INBOUND_CHANNEL) inboundChannel: MessageChannel
    ): Mqtt5MessageDrivenChannelAdapter =
        Mqtt5MessageDrivenChannelAdapter(clientManager, ReservedTopics.DEVICE_POSITIONS_FILTER).apply {
            setManualAck(true)
            setOutputChannel(inboundChannel)
        }

    /**
     * The key manager that presents the client certificate.
     *
     * @param mqtt the MQTT properties
     * @param mqtt the connection to the broker
     * @return the key manager factory
     */
    private fun keyManagerFactory(mqtt: MqttProperties): KeyManagerFactory {

        val password = CharArray(0)
        val keyStore = KeyStore.getInstance("PKCS12")
        FileInputStream(mqtt.certificatePath).use { keyStore.load(it, password) }

        return KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            .apply { init(keyStore, password) }
    }

}
