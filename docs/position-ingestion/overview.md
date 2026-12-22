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
2. Set the configuration through environment variables. See [Configuration](configuration.md).
3. From the repository root, run:

```
INGESTION_REPLAY_FILE=../docs/position-ingestion/examples/replay.json \
  ./gradlew :position-ingestion:bootRun
```

A relative path is resolved from the module directory, `position-ingestion/`.

The module runs until it is stopped, or until a route finishes when it is configured to stop at the end.

The module has no container image and is not in the build matrix of `.github/workflows/build-backend.yml`, so it is not part of a deployment. Its tests run with the other backend tests.

## Run a simulated trip with Compose

The `position-ingestion` service of [compose.yml](../../compose/compose.yml) replays
[a route from Lisboa to Castelo Branco](../../compose/routes/lisboa-castelo-branco.json) over MQTT with mTLS. It has one
position every 10 seconds of driving, so with the default interval the trip of 224 km takes about two and a half hours.

It reads three files, which are not in the repository:

| Variable | File | Default |
|---|---|---|
| `DEVICE_CERTIFICATE` | Certificate of the device. Its CN is the id of the device. | `compose/certs/device-test.pem` |
| `DEVICE_KEY` | Private key of the certificate. | `compose/certs/device-test.key` |
| `BROKER_CA` | CA that signed the certificate of the broker, in PEM. | `compose/certs/homelab.crt` |

The paths given in these variables are relative to the `compose` directory. The default broker is
`ssl://tracker.homelab:8883`, set `MQTT_URL` to use another one.

The command needs `podman-compose` 1.6.0 or newer. Version 1.3.0, the one Debian 13 packages, does not find the file
given to `-f` and does not expand the defaults of the variables. `pipx install podman-compose` installs a newer one.

```
podman-compose -f compose/compose.yml --profile replay up position-ingestion
```

The image is `registry.homelab/vehicle-tracker/position-ingestion`, which the delivery workflow builds and
pushes. Pulling it needs the VPN, the CA of the registry and `podman login registry.homelab`. The `latest`
tag is used unless `POSITION_INGESTION_TAG` names another one.

The route follows the roads of [OpenStreetMap](https://www.openstreetmap.org/copyright), computed with OSRM. The speed
is the average of each road segment, and the altitude, satellite count and precision values are made up.
