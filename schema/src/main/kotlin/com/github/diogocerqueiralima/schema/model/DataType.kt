package com.github.diogocerqueiralima.schema.model

import com.github.diogocerqueiralima.schema.proto.DeviceReport
import com.github.diogocerqueiralima.schema.utils.ReservedTopics

/**
 * The kind of data object in a device report.
 *
 * @property topic the topic where the data of this kind is published
 * @property dataCase the case of the report that holds the data of this kind
 */
enum class DataType(val topic: String, val dataCase: DeviceReport.DataCase) {

    POSITION(ReservedTopics.RAW_POSITIONS_TOPIC, DeviceReport.DataCase.POSITION);

}
