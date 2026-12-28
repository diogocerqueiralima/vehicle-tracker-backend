# Position Ingestion

The position-ingestion module simulates a device reporting GPS position data over MQTT. It lets the backend be developed and tested without real hardware.

> **Warning**: This module is for **development and testing only**. It must **never run in production**. It publishes fake positions on the same topic a real device uses, so running it against a production broker would mix invented data with real vehicle data and could trigger false alerts or corrupt history.

## What it does

The module connects to an MQTT broker and publishes position reports for one simulated device. It supports two modes:

- **Replay**: unrelated positions read from a file that we produce. See [Modes](modes.md).
- **Route**: a vehicle moving along a route, from the first waypoint to the last. See [Modes](modes.md).

## Where it fits

```
position-ingestion -> MQTT broker -> backend
```

The backend cannot tell the simulated reports from real ones, because they use the same topic and format. See [Publishing](publishing.md).

## Documentation

- [Publishing](publishing.md): topic, data format and the metadata of each report
- [Modes](modes.md): how the simulated positions are produced
- [Configuration](configuration.md): the device, reporting frequency and broker settings
- [Errors](errors.md): how errors are reported

## How to run

The module is a Gradle module of this repository.

1. Start a local MQTT broker, for example Mosquitto. Never point the module at a production broker.
2. Set all required configuration through environment variables. See [Configuration](configuration.md).
3. With the required environment variables exported, from the repository root, run:

```
INGESTION_REPLAY_FILE=../docs/position-ingestion/examples/replay.json \
  ./gradlew :position-ingestion:bootRun
```

A relative path is resolved from the module directory, `position-ingestion/`.

The module runs until it is stopped, or until the replay file is exhausted or a route finishes when `INGESTION_LOOP` is `false`.

The module has a container image built from `position-ingestion/container/Containerfile`. It is in the build matrix of `.github/workflows/build-backend.yml` and its image is pushed by `.github/workflows/delivery.yml`, but it is not deployed to production. Its tests run with the other backend tests.

## Run a simulated trip with Podman Compose

The `position-ingestion` service of [compose.yml](../../compose/compose.yml) replays
[a route from Lisboa to Castelo Branco](../../compose/routes/lisboa-castelo-branco.json) over MQTT with mTLS. It has one
position every 10 seconds of driving, so with the configured interval the trip of 224 km takes about two and a half hours.

It reads three files, which are not in the repository:

| Variable             | File                                                       | Required |
|----------------------|------------------------------------------------------------|----------|
| `DEVICE_CERTIFICATE` | Certificate of the device. Its CN is the id of the device. | Yes      |
| `DEVICE_KEY`         | Private key of the certificate.                            | Yes      |
| `BROKER_CA`          | CA that signed the certificate of the broker, in PEM.      | Yes      |

The paths given in these variables are relative to the `compose` directory. The compose file has no fallback defaults:
copy `.env.example` to `.env` at the repository root and fill in the variables listed there, including `MQTT_URL`,
`INGESTION_REPORT_INTERVAL_SECONDS`, `INGESTION_LOOP` and `POSITION_INGESTION_IMAGE`.
The entrypoint script derives `MQTT_CLIENT_ID` from the common name (CN) of the device certificate and sets
`MQTT_TOPIC` to `/devices/{device_id}/data/position`.

From the repository root, run:

```
podman-compose -f compose/compose.yml --profile replay up position-ingestion
```

`POSITION_INGESTION_IMAGE` is the full image reference of the position-ingestion image built and pushed by the
delivery workflow. Pulling it may need the VPN, the CA of the registry and `podman login`.

The route follows the roads of [OpenStreetMap](https://www.openstreetmap.org/copyright), computed with OSRM. The speed
is the average of each road segment, and the altitude, satellite count and precision values are made up.
