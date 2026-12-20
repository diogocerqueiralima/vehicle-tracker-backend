package com.github.diogocerqueiralima.schema.model

import java.util.UUID

/**
 * The data that the MQTT topic of a device report carries.
 *
 * @property deviceId the device that sent the report
 * @property dataType the kind of data of the report
 */
data class DeviceTopic(
    val deviceId: UUID,
    val dataType: DataType
)
