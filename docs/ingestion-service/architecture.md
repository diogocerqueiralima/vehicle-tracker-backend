# Ingestion Service architecture

The Ingestion Service receives the data that devices publish over MQTT and publishes it to Kafka. It only forwards data: it does not check or process the values. That is the job of the Position Processor.

See the [backend architecture](../architecture.md) for how the service fits in the whole system.

> **Status**: the use case and the Kafka publishers are implemented. The MQTT handler is not, so the service does not receive any data yet.

## Flow

```mermaid
flowchart LR
    D[Device] -->|DeviceReport<br/>MQTT| H[MQTT handler]
    H -->|IngestDataCommand<br/>RejectMessageCommand| U[IngestionUseCase]
    U -->|DeviceData| P[DeviceDataPublisher]
    U -->|RejectedData| R[RejectedDataPublisher]
    P --> K[(vehicle_tracker.raw_positions)]
    R --> Q[(vehicle_tracker.dlq)]
```

1. A device publishes a `DeviceReport` to `/devices/{deviceId}/data/{data_type}`. The report holds its `timestamp` and one data object.
2. The MQTT handler decodes the report. The `deviceId` and the type of data come from the topic.
3. If the report is valid, the use case generates the `eventId` from the `timestamp` and publishes the data object.
4. If the message cannot be decoded, has no data or has no `timestamp`, the use case publishes it as rejected data.

## Layers

The service follows a hexagonal architecture. The code is in `ingestion-service/`.

| Layer | Package | Content |
|---|---|---|
| Presentation | `presentation.mqtt` | MQTT handler. It is the only part that reads the protobuf messages of a device. |
| Application | `application.commands`, `application.usecases` | Commands and the use case that implements `IngestionUseCase`. |
| Domain | `domain.model`, `domain.ports` | `DeviceData`, `RejectedData`, `DataType` and the ports. |
| Infrastructure | `infrastructure.adapters`, `infrastructure.config` | Kafka publishers and configuration. |

The domain does not have a model for each kind of data. It carries the serialized data object as bytes, together with its `DataType`, so the service publishes what the device sent.

## Ports

| Port | Direction | Purpose | Implementation |
|---|---|---|---|
| `IngestionUseCase` | Inbound | `ingest` a report or `reject` a message. | `IngestionUseCaseImpl` |
| `DeviceDataPublisher` | Outbound | Publishes the data of a device. | `DeviceDataPublisherImpl` |
| `RejectedDataPublisher` | Outbound | Publishes the messages that cannot be decoded. | `RejectedDataPublisherImpl` |

## Kafka messages

Every message is keyed by the `deviceId`, which keeps the messages of a device in order.

| Topic | Value | Headers |
|---|---|---|
| `vehicle_tracker.raw_positions` | Serialized `Position` | `eventId` |
| `vehicle_tracker.dlq` | Payload exactly as received | `type` |

The headers are UTF-8 text. The timestamp of the Kafka record tells when a message was rejected.

A publisher waits until all in-sync replicas have the message. If it cannot be sent, the publisher throws `OperationFailedException`.

## Configuration

| Variable | Description | Default |
|---|---|---|
| `KAFKA_BOOTSTRAP_SERVERS` | Addresses of the Kafka brokers. | `localhost:9092` |

## Adding a kind of data

1. Add the data object to the `oneof` of `device_report.proto`, in the `schema` module.
2. Add a value to `DataType`.
3. Decode it in the MQTT handler.
4. Choose its topic in `DeviceDataPublisherImpl`.

The ports do not change.
