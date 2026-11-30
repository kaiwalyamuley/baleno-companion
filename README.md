# Baleno Companion

A car home screen and trip logger for an aftermarket Android head unit in a Maruti Suzuki Baleno.
It uses only the head unit's own GPS and screen, so no OBD dongle is needed. JioMotive stays in the
OBD port and provides the internet (Wi-Fi hotspot).

## What it does

| Tab | Features |
|---|---|
| **Home** | Big speedometer (GPS), beep above your speed limit, live trip stats, clock, online/offline, odometer, next 3 service items, Navigate / Music / All apps buttons |
| **Trips** | Automatic trip logging (starts at 10 km/h, ends after 5 min stopped), route drawing (works offline), distance, time, avg/max speed, idle time, harsh braking/acceleration, overspeed count, driving score, estimated fuel and cost, 7-day summary |
| **Service** | Reminders by km and/or date (oil, filters, tyres, insurance, PUC…), "Mark done today", add your own |
| **Fuel** | Log fills, real mileage (km/l) from full-tank to full-tank, total spend. Logging a fill also corrects the odometer. |
| **Apps** | App drawer, so this can replace the head unit's launcher |
| **Settings** | Speed alert, break reminder, petrol price, odometer, auto-start, permission and launcher setup |

### Built for head units
- **Power cuts:** the database uses WAL mode and trips are saved every 5 s, so switching off the ignition loses almost nothing. Trips left open are closed on the next start.
- **No Google Play Services needed:** uses Android's built-in `LocationManager`.
- **Auto-start:** on boot, after app updates, and whenever the app opens. Most reliable when set as the home screen.
- **Crash-safe logging:** a bad GPS fix is logged and skipped, never kills the service. Fixes worse than 30 m accuracy and jumps over 500 m are ignored.
- **Driver-friendly UI:** dark theme, large text, 64 dp+ buttons, landscape-only, screen kept on.

## Build and install

1. Install **Android Studio** (it includes the JDK and Android SDK): https://developer.android.com/studio
2. **File → Open** → choose this `BalenoCompanion` folder. Let the Gradle sync finish (first time downloads ~1 GB).
   If it asks about the Gradle wrapper, accept. It uses Gradle 8.9 from `gradle/wrapper/gradle-wrapper.properties`.
3. On the head unit, turn on **Developer options** (Settings → About → tap *Build number* 7 times, some units need a factory password such as `8888`, `1234` or `0000`), then turn on **USB debugging** or **Wireless debugging**.
4. Connect:
   - USB: a laptop-to-head-unit USB cable (the unit's USB port must support device mode, which not all do), or
   - Wi-Fi: put the PC and head unit on the same network (e.g. the JioMotive hotspot), then run
     `adb connect <head-unit-ip>:5555` (from Android Studio's Terminal).
5. Press **Run ▶** in Android Studio. Or build an APK with **Build → Build APK(s)**, copy it to a USB stick and install it on the unit.

## First-time setup on the head unit

1. Open the app and allow **Location** (and Notifications if asked).
2. **Settings tab:**
   - Enter your **current odometer reading** → Save.
   - Tap **Open app permissions** → Location → **Allow all the time**. This lets logging start on boot.
   - Tap **Stop Android from killing logging** → Allow.
   - (Optional) **Make this the home screen** → choose Baleno Companion. Use the **Apps** tab to reach other apps.
3. **Service tab:** tap **Mark done today** on items you've recently had done. Edit the intervals to match your owner's manual (the defaults are generic).
4. Connect the head unit's Wi-Fi to the **JioMotive hotspot**.

## Project layout

```
app/src/main/java/com/baleno/companion/
  BalenoApp.kt              app start: database, settings, notification channels
  data/                     Room entities + DAOs, settings (Prefs), Repository, due-date logic
  tracking/
    TrackingService.kt      foreground GPS service (one event queue, no Play Services)
    TripTracker.kt          trip start/stop, distance, harsh events, overspeed, break reminder
    BootReceiver.kt         auto-start on boot / update
    Live.kt                 live status for the home screen
  ui/                       Jetpack Compose screens (Home, Trips, Service, Fuel, Apps, Settings)
  util/                     formatting, permissions, notifications
```

Tuning values (start speed, stop time, harsh-braking threshold…) are constants at the bottom of
`TripTracker.kt`.

## Later: live engine data (OBD)

The app is designed so an OBD module can be added without touching trips or UI:
add an OBD Y-splitter + a good ELM327 Bluetooth dongle (Vgate iCar Pro / OBDLink), then a
`obd/` package that reads RPM, coolant temp, battery voltage and fault codes and publishes them
into `LiveStatus`.

## Known limits
- Speed and distance come from GPS: expect ±2–3 % vs the car's own odometer, and no data in tunnels or basements.
- Some head units block background apps aggressively or don't send `BOOT_COMPLETED` (they "sleep" instead of rebooting). Setting this app as the home screen gets around both.
- APKs are built by GitHub Actions on every push and published at https://kaiwalyamuley.github.io/baleno-companion/
