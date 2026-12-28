package com.github.diogocerqueiralima.position.ingestion.infrastructure.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.nio.file.Path
import java.time.Duration

/**
 * The configuration of the ingestion, read from the `ingestion` properties.
 *
 * @property reportInterval the time between two reports
 * @property loop whether to start again when the positions end
 * @property replay the configuration of the replay file
 */
@ConfigurationProperties("ingestion")
data class IngestionProperties(
    val reportInterval: Duration = Duration.ofSeconds(30),
    val loop: Boolean = false,
    val replay: Replay? = null
) {

    /**
     * The configuration of the replay mode.
     *
     * @property file path to the file with the positions
     */
    data class Replay(val file: Path)

}
