# AC6000 BT protocol, as used here

Acetech does not publish this. It was worked out by two MIT-licensed projects, whose write-ups
hold far more detail. Test frames in `core/` come from their captures.

- [yhakamay/muzzlemeter](https://github.com/yhakamay/muzzlemeter), confirmed on an AC6000 MKIII BT
- [t1ckrate/ac6000-ble](https://github.com/t1ckrate/ac6000-ble), on an AC6000-BT with firmware 1.017

## Connection

- Found by advertised name, starting `AC6000`. The service is not advertised.
- Notifications: `3337e46e-f79e-4ff5-9a49-77c36d170c62` in service `5cde0c3d-7b1d-4352-94bb-02269c9f42b5`
- Writes, with response: `9c6aa1ee-b4b9-44a1-ba45-1558c9109b4c` in service `53c47fe1-6c22-4ea6-99c7-7b6325ec75b9`
- No Bluetooth bonding and no keep-alive.

> **Never write to `f7bf3564-fb6d-4e53-88a4-5e37e0326063`.** It starts a firmware update and can
> brick the unit.

## Frames

`AA | total length | command | payload | checksum`, with little-endian integers.

The checksum is the low byte of the sum of all earlier bytes plus both bytes of the unit's key.
The key is taken as zero for the hello (`4B`) exchange itself.

`ac6000-ble` describes the checksum as a constant `8B`. That is the same rule for one unit:
`AA` plus its key, `DF` + `02`, is `18B`.

| Command | Direction | Meaning |
|---|---|---|
| `4B k1 k2` | to unit | Hello with a known key. Answered by `41 4B` |
| `4B 00 00` | to unit | Hello without a key. Answered by `4B k1 k2`, perhaps only after a press of the power button |
| `52` | from unit | Shot: two unknown bytes, velocity in cm/s (u16), raw rate of fire (u16) |

The key is broadcast in the manufacturer data: the second and third bytes after the company id.

A lone `00` byte means the unit is switching off. Other frames arrive unasked and are ignored.

## Not known

- The unit of the rate-of-fire field. It is stored and exported raw.
