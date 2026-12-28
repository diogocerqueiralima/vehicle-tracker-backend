# Configuration

The module is configured through environment variables, like the other backend modules. All variables used by
`application.yml` are required unless the table marks them as optional; the application does not provide fallback
defaults for missing environment variables.

## Broker

| Variable | Description | Required |
|---|---|---|
| `MQTT_URL` | URL of the MQTT broker, such as `tcp://localhost:1883` or `ssl://localhost:8883`. | Yes |
| `MQTT_CLIENT_ID` | Id of the module on the broker. It must be unique, since the broker disconnects the client already using it. | Yes |
| `MQTT_TOPIC` | Topic to publish to, such as `/devices/{device_id}/data/position`, and the id of the simulated device. | Yes |
| `MQTT_CERTIFICATE_PATH` | Path to the client certificate (PKCS12, without password). | Required for `ssl://` URLs |

## Simulated device

The module simulates a single device, identified by the topic in `MQTT_TOPIC`. Over `ssl://`, the broker takes the common name (CN) of the client certificate as the username and only allows the topic of that device, so the id in the topic must be the CN.

## Frequency and replay

| Variable | Description | Required |
|---|---|---|
| `INGESTION_REPORT_INTERVAL_SECONDS` | Interval between two reports, in seconds. It must be positive. | Yes |
| `INGESTION_LOOP` | `true` to start again after the last position, `false` to stop. | Yes |
| `INGESTION_REPLAY_FILE` | Path to the file with the positions to publish. It sets the `ingestion.replay.file` property. See [Modes](modes.md). | Yes |

The interval matches the default reporting interval of a moving device when set to `30`. See
[Position Data](https://github.com/diogocerqueiralima/vehicle-tracker-firmware/blob/main/docs/data/position-data.md#position-data-reporting-frequency).

The module only supports replay mode; there is no route event or waypoint configuration. See [Modes](modes.md).
