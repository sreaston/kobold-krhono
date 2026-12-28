# Kobold Krhono

An unofficial Android companion for the Acetech AC6000 MKIII **BT** airsoft chronograph, made
for the numbers the vendor app leaves out: sample standard deviation and time to target.

Not affiliated with Acetech.

Built, as far as anyone can tell, by kobolds, on a terminal, in a cave:

```text
 \\_____//    ^
<(  o o  )>   |
  \  "  /     |
   \vVv/      |
  /(===)\_____|
   d   b\_/>  |
```

- Live velocity and energy for each shot
- Sample SD (n − 1), average, extreme spread, low, high and energy for the session
- Estimated time to target and arrival speed at distances you choose
- A firing alley that plays each shot at its true speed
- Exclude misreads without deleting them, by feeding them to Grub
- Saved sessions, with CSV export

## Using it

Needs Android 8 or newer. Close or disconnect Acetech's app first, since the chronograph accepts
one connection at a time. Tap **Connect** and choose your unit; it is remembered after that.

Set the BB weight in this app. It is not read from the chronograph or written to it.

Keep the app open while shooting: shots fired while it is closed are not picked up.

The kobolds have a **leash** in Settings. Short keeps them still, Long lets them wander, and None lets
them steal letters from titles. They never touch a reading. Turning off animations in Android stills them.

## How time to target is worked out

The chronograph only measures muzzle velocity, so flight time is an estimate. The app steps a
5.95 mm smooth sphere through still air, using Morrison's sphere drag correlation and air density
from the temperature and altitude in Settings. It assumes hop-up exactly cancels gravity, and
ignores wind and spin drag. **Drag factor** in Settings scales the drag to match a timed shot.

## Building

Needs JDK 17 or newer and the Android SDK (platform 36).

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew test
```

| Path | Contents |
|---|---|
| `core/` | Protocol, statistics, ballistics and CSV: plain Kotlin, no Android |
| `app/` | Bluetooth, storage and screens |
| `docs/PROTOCOL.md` | What the app relies on in the chronograph's protocol |

App tests save pictures of the screens to `app/build/screens/`.

## Credits

The typeface is VT323 by Peter Hull, under the [SIL Open Font License](licenses/VT323-OFL.txt).
