# Modes

The module has a single mode, replay, configured through the [configuration](configuration.md) environment variables.

## Replay

The module does not generate positions. It publishes the positions listed in a file that we produce ourselves.

- The file is a JSON array of positions. Each position has the attributes in [Position Data](https://github.com/diogocerqueiralima/vehicle-tracker-firmware/blob/main/docs/data/position-data.md), such as `latitude`, `longitude`, `altitude`, `speed`, `heading` and `fix_type`.
- The module publishes one position per reporting interval, in the order of the file. The report `timestamp` is set by the module from the simulated clock, as described in [Publishing](publishing.md).
- When the last position is published, the module stops, or starts again from the first position, depending on `INGESTION_LOOP`.

The positions have no relation to each other, so this mode is not for tracking a vehicle. It is for publishing known values, for example to test one specific position, the edges of the valid ranges, or a large number of reports. Because the file is fixed, every run publishes the same data.

See [replay.json](examples/replay.json) for an example. It has a normal position, a moving one, a weak 2D fix and a `NO_FIX` position. The `timestamp` is not in the file, because the module sets it.
