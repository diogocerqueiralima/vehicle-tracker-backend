# Backend architecture

This document describes the architecture of the backend system for the vehicle tracker application.
The backend is responsible for receiving, processing, and storing data from the vehicle tracker devices, as well as providing APIs for clients to access this data.

## Processing Flow

1. **Data Ingestion**: Vehicle tracker devices send data to the backend via a secure communication channel.
2. **Data Processing**: The backend processes the incoming data, performing validation, transformation, and enrichment as needed.
3. **Data Storage**: Processed data is stored in a database for future retrieval and analysis.
4. **API Exposure**: The backend exposes RESTful APIs that allow clients to query and interact with the stored data.

## Dead-letter handling

Every message the Ingestion Service cannot process is published to `vehicle_tracker.dlq` with these fields:

- `type`: the message type, given by the MQTT topic it came from
- `data`: the raw payload
- `deviceId`: the device the message came from

The value of the Kafka message is `data`, exactly as received, and its key is the `deviceId`. `type` is sent in a header. The timestamp of the Kafka record tells when the message was rejected.

## Device data pattern

This pattern applies to all data published by a device:

- The Kafka key of every event is the `deviceId`. Kafka keeps the order of events within a partition, and events with the same key always go to the same partition. Keying by `deviceId` therefore keeps each device's events in the order they were produced.
- A device publishes a `DeviceReport`: the `timestamp` of the report and one data object, such as `Position`. The Kafka value is the data object alone.
- The `eventId` (UUIDv7) is sent in a Kafka header. Its time is the `timestamp` of the report, so the value does not repeat it. It correlates all the messages of the same event across the different topics.

## Position Data Handling

For the position data format, see [position-data.md](https://github.com/diogocerqueiralima/vehicle-tracker-firmware/blob/main/docs/data/position-data.md) in the embedded docs.

The devices report their position data in a Protobuf format over MQTT with mTLS for secure communication.
The backend receives this data through the Ingestion Service and publishes it to the Position Processor through Kafka.
The Ingestion Service forwards the data object as it receives it, without checking its values.
The Position Processor validates and processes the position data and publishes it to the Position Inserter, which inserts the processed data into the database.

```mermaid
flowchart LR
    D[Vehicle Device] -->|Protobuf position<br/>MQTT over mTLS| I[Ingestion Service]
    IS[Identity Service<br/>CA certificate] -.->|validates device certificate| I
    I -->|PositionEvent| LP[Position Processor]
    LP -->|Processed position| LI[Position Inserter]
```

### Topics

The backend uses the following Kafka topics for position data processing.


| Topic                               | Producer           | Consumer           | Description                                                                                                                                                             |
|-------------------------------------|--------------------|--------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| /devices/{deviceId}/data/position   | Device             | Ingestion Service  | The device publishes its position data to this topic.                                                                                                                   |
| vehicle_tracker.positions.raw       | Ingestion Service  | Position Processor | The Ingestion Service publishes the position data to this topic for processing.                                                                                         |
| vehicle_tracker.quality             | Position Processor | Position Inserter  | A 0 to 100 quality score per position.                                                                                                                                  |
| vehicle_tracker.positions.processed | Position Processor | Position Inserter  | One event per position. Carries latitude and longitude (signed decimal degrees), speed, heading, and altitude when the fix has it (nullable, since 2D fixes have none). |
| vehicle_tracker.trips               | Position Processor | Position Inserter  | Events for each trip.                                                                                                                                                   |

#### vehicle_tracker.positions.processed

One `Point` per valid position. Published by the Position Processor.

| Field       | Type            | Description                            |
|-------------|-----------------|----------------------------------------|
| `latitude`  | double          | Signed decimal degrees.                |
| `longitude` | double          | Signed decimal degrees.                |
| `altitude`  | float, nullable | Altitude in metres. Null for 2D fixes. |
| `speed`     | float           | Speed in m/s.                          |
| `heading`   | float           | Course in degrees.                     |
| `fix_type`  | enum            | `FIX_2D` or `FIX_3D`.                  |

#### vehicle_tracker.quality

One event per position. Published by the Position Processor.

| Field | Type | Description |
|---|---|---|
| `score` | integer | Quality score from 0 to 100. |

#### vehicle_tracker.trips

Trip events. Published by the Position Processor.

| Field | Type | Description |
|---|---|---|
| `trip_id` | UUIDv7 | Id of the trip. |
| `start_event_id` | UUIDv7 | Event id of the first position of the trip. |
| `end_event_id` | UUIDv7 | Event id of the last position of the trip. |
| `status` | enum | `OPEN` or `CLOSED`. |

Positions of a trip can be retrieved by their event ids, since UUIDv7 values are ordered by time.

## Open points

- Retention period of the raw position messages.