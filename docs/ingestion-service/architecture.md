# Ingestion Service architecture

The Ingestion Service receives the data that devices publish over MQTT and publishes it to Kafka. It only forwards data: it does not check or process the values. That is the job of the Position Processor.

See the [backend architecture](../architecture.md) for how the service fits in the whole system.

## Flow

```mermaid
flowchart LR
    D[Device] -->|DeviceReport<br/>MQTT| H[MQTT handler]
    H -->|IngestDataCommand<br/>RejectMessageCommand| U[IngestionUseCase]
    U -->|DeviceData| P[DeviceDataPublisher]
    U -->|RejectedData| R[RejectedDataPublisher]
    P --> K[(vehicle_tracker.positions.raw)]
    R --> Q[(vehicle_tracker.dlq)]
```

1. A device publishes a `DeviceReport` to `/devices/{deviceId}/data/{data_type}`. The report holds its `timestamp` and one data object.
2. The MQTT handler decodes the report. The `deviceId` and the type of data come from the topic.
3. If the report is valid, the use case generates the `eventId` from the `timestamp` and publishes the data object.
4. If the message cannot be decoded or ingested, the use case publishes it as rejected data.

## Failures

The MQTT handler acknowledges a message only after it is published to Kafka, as data or as rejected data. A message that fails to be decoded or ingested goes to `vehicle_tracker.dlq`, except when publishing fails (to either topic). In that case the handler logs the error and leaves the message unacknowledged, so the broker keeps it. The service does not retry it: the broker redelivers it when the service reconnects, if the session has not expired (1 hour by default).

## Health

The service has a web server only for `GET /actuator/health`, on port 8080, which Kubernetes uses to probe it. It needs no authentication, and it is the only actuator endpoint exposed. It answers `200` with `{"status":"UP"}`, or `503` if a health indicator fails.

It uses the default indicators of Spring Boot Actuator, none of which checks MQTT or Kafka. The web server starts after the service connects to the MQTT broker, so the endpoint does not answer before that. Once started, the service stays `UP` if it loses the connection to the broker or cannot reach Kafka.

## Layers

The service follows a hexagonal architecture. The code is in `ingestion-service/`.

| Layer | Package | Content |
|---|---|---|
| Presentation | `presentation.mqtt` | The MQTT handler, with the subscription and its properties in `config`. Only the handler reads the protobuf messages of a device. |
| Application | `application.commands`, `application.usecases` | Commands and the use case that implements `IngestionUseCase`. |
| Domain | `domain.model`, `domain.ports` | `DeviceData`, `RejectedData` and the ports. |
| Infrastructure | `infrastructure.adapters` | Kafka publishers. |

The domain does not have a model for each kind of data. It carries the serialized data object as bytes, together with its `DataType` (defined in the `schema` module), so the service publishes what the device sent.

## Ports

| Port | Direction | Purpose | Implementation |
|---|---|---|---|
| `IngestionUseCase` | Inbound | `ingest` a report or `reject` a message. | `IngestionUseCaseImpl` |
| `DeviceDataPublisher` | Outbound | Publishes the data of a device. | `DeviceDataPublisherImpl` |
| `RejectedDataPublisher` | Outbound | Publishes the messages that cannot be processed. | `RejectedDataPublisherImpl` |

## Kafka messages

Every message is keyed by the `deviceId`, which keeps the messages of a device in order.

| Topic | Value | Headers |
|---|---|---|
| `vehicle_tracker.positions.raw` | Serialized `Position` | `eventId` |
| `vehicle_tracker.dlq` | Payload exactly as received | `type` |

The headers are UTF-8 text. The timestamp of the Kafka record tells when a message was rejected.

A publisher waits until all in-sync replicas have the message. If it cannot be sent, the publisher throws `OperationFailedException`.

## Configuration

| Variable | Description | Required |
|---|---|---|
| `KAFKA_BOOTSTRAP_SERVERS` | Addresses of the Kafka brokers. | Yes |
| `MQTT_URL` | Address of the MQTT broker, with a host and a port. | Yes |
| `MQTT_CLIENT_ID` | Unique MQTT client id of the service. | Yes |
| `MQTT_CERTIFICATE_PATH` | PKCS12 keystore used to connect to the broker. | Required for `ssl://` URLs |
| `MQTT_SESSION_EXPIRY_SECONDS` | How long the broker keeps messages while the service is disconnected. Defaults to `3600`. | No |

## Adding a kind of data

1. Add the data object to the `oneof` of `device_report.proto`, in the `schema` module.
2. Add a value to `DataType`, with its Kafka topic, in the `schema` module.
3. Decode it in the MQTT handler.
4. Subscribe to its MQTT topic in `SubscriberConfig`.

The ports do not change.
