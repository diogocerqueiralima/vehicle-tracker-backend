package com.github.diogocerqueiralima.schema.utils

import com.github.diogocerqueiralima.schema.model.DataType
import com.github.diogocerqueiralima.schema.model.DeviceTopic
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.UUID

class ReservedTopicsTest {

    private val deviceId = UUID.randomUUID()

    @Test
    fun `parses the topic of a report`() {
        val topic = "/devices/$deviceId/data/position"

        assertEquals(DeviceTopic(deviceId, DataType.POSITION), ReservedTopics.extractDeviceTopic(topic))
    }

    @Test
    fun `returns null for another topic, an id that is not a UUID or an unknown type`() {
        assertNull(ReservedTopics.extractDeviceTopic("/devices/$deviceId/status"))
        assertNull(ReservedTopics.extractDeviceTopic("/devices/abc/data/position"))
        assertNull(ReservedTopics.extractDeviceTopic("/devices/$deviceId/data/unknown"))
    }

}
