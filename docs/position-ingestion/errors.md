# Errors

## Invalid configuration

The configuration is validated when the module starts. If a value is missing or invalid, for example a replay file that does not exist, a position with a latitude outside the range of -90 to 90, a non-positive reporting interval, or an MQTT URL without a host and port, the module logs which setting is wrong and exits with a non-zero code. No report is published.

## Broker errors

- If the module cannot connect to the broker at startup, it logs the error and keeps trying to connect. No report is published until it connects.
- If the connection is lost while running, the module logs the error and tries to reconnect. Reports are not queued during the outage.
- If publishing a report fails, the module logs the device id and the `timestamp` of that report and continues with the next one.

## Logs

Errors are written to the standard output. Each message includes the device id when it relates to a device. See [Publishing](publishing.md) for the `timestamp`.
