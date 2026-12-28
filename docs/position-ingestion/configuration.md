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

## Mode and frequency

| Variable | Description | Required |
|---|---|---|
| `INGESTION_MODE` | `replay` or `route`, in lower or upper case. It sets the `ingestion.mode` property. Any other value stops the module at startup. See [Modes](modes.md). | No (defaults to `replay`) |
| `INGESTION_REPORT_INTERVAL_SECONDS` | Interval between two reports, in seconds. It must be positive. | Yes |

The interval matches the default reporting interval of a moving device when set to `30`. See
[Position Data](https://github.com/diogocerqueiralima/vehicle-tracker-firmware/blob/main/docs/data/position-data.md#position-data-reporting-frequency).

## Replay mode

| Variable | Description | Required |
|---|---|---|
| `INGESTION_REPLAY_FILE` | Path to the file with the positions to publish. It sets the `ingestion.replay.file` property. See [Modes](modes.md). | Yes in replay mode |
| `INGESTION_LOOP` | `true` to start again after the last position, `false` to stop. | Yes |

## Route mode

| Variable | Description | Required |
|---|---|---|
| `INGESTION_ROUTE_FILE` | Path to the file with the ordered waypoints. | Yes in route mode |
| `INGESTION_LOOP` | `true` to start again after the last waypoint, `false` to stop. Same variable as in replay mode. | Yes |

The speed and the events are not environment variables. They are defined in the route file, so each part of the route can be different:

- **Speed**: every waypoint except the first has a `speed_knots`, which is the speed on the segment from the previous waypoint to that one. It is required.
- **Events**: the route file can contain the events `stop`, `no_fix` and `silence`. The fields of an event are listed in [Event fields](modes.md#event-fields).

See [Modes](modes.md#route-events).
