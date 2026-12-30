<h1 align="center">Step</h1>

<p align="center">
  <strong>A step counter and walk tracker for Android</strong><br />
  Counts your steps all day with the phone's own step sensor, tracks walks with GPS, and learns your real step length from them. No account, no ads, no internet permission.
</p>

<p align="center">
  <a href="#screenshots">Screenshots</a> &nbsp;·&nbsp;
  <a href="#features">Features</a> &nbsp;·&nbsp;
  <a href="#how-it-counts">How it counts</a> &nbsp;·&nbsp;
  <a href="#build-from-source">Build</a> &nbsp;·&nbsp;
  <a href="#privacy">Privacy</a>
</p>

---

## Screenshots

<div align="center">
<table>
  <tr>
    <td align="center" valign="top">
      <img src="docs/images/today.png" width="190" alt="Today: goal ring, distance, calories, active time and steps by hour" /><br />
      <sub><strong>Today</strong></sub>
    </td>
    <td align="center" valign="top">
      <img src="docs/images/history.png" width="190" alt="History: daily average, bar chart with goal line, totals and best streak" /><br />
      <sub><strong>History</strong></sub>
    </td>
    <td align="center" valign="top">
      <img src="docs/images/walk.png" width="190" alt="Live walk: route, distance, pace and time per km" /><br />
      <sub><strong>Live walk</strong></sub>
    </td>
    <td align="center" valign="top">
      <img src="docs/images/widgets.png" width="190" alt="Home screen widgets in several sizes" /><br />
      <sub><strong>Widgets</strong></sub>
    </td>
  </tr>
</table>
</div>

<p align="center"><sub>Shown with sample data.</sub></p>

---

## Features

- **Today:** steps against your goal, distance, calories, active time, steps by hour and time per km.
- **History:** weeks and months as bars or a calendar, with averages, best day, goal days and streaks.
- **Walks:** live route, distance, pace and time per km, with auto-pause and optional targets. A walk cut short by the system is recovered.
- **Widgets and notification:** the live count on your home screen, in several sizes, and in the notification shade.
- **Import:** past steps from Health Connect, and from the built-in step history on Xiaomi phones. Step only reads them.
- **Look:** Material 3 Expressive, light and dark themes, four colors.

---

## How it counts

- **Steps** come from the phone's hardware step counter, which keeps counting while the app is closed.
- **Distance** through the day is steps × your step length. It starts from your height and is tuned by your GPS walks.
- **Unusual walks**, where the step length is far from your normal one, are not used for tuning.
- **Finished days stay as they were.** A new step length changes only today and later days.
- **Tracked walks** use the distance measured by GPS.

---

## Requirements

- Android 10 or newer, with a step counter sensor
- GPS, only for tracked walks

Some phones stop background apps to save battery. **Settings → Keep the live count running** shows what to allow, with extra steps for Xiaomi, Redmi, POCO and realme.

---

## Build from source

You need JDK 17 and Android SDK 37.1.

```bash
# Build and install the debug app, which sits next to the release app as "Step Debug"
./gradlew :app:installDebug

# Tests and lint
./gradlew :app:testDebugUnitTest :app:lintDebug
```

Written in Kotlin with Jetpack Compose, Room, DataStore, WorkManager and Glance.

```text
app/src/main/kotlin/com/step/
├── domain/         # Pure Kotlin: stride, calories, splits, history
├── data/           # Room database and settings
├── sensor/         # Step sensor
├── tracking/       # Turns sensor readings into saved steps
├── walk/           # GPS walks and step length tuning
├── service/        # Background counting and walk services
├── healthconnect/  # Health Connect import
├── miui/           # Xiaomi step history import
├── notification/   # Step and walk notifications
├── widget/         # Home screen widgets
└── ui/             # Compose screens and theme
```

---

## Privacy

- Step has **no internet permission**. Your steps, walks and routes stay on the phone.
- Android cloud backup is turned off, so uninstalling Step deletes its data.
- Location is used only while you track a walk. The pop-up that turns location on belongs to Google Play services.

---

The bundled Roboto Flex font is under the [SIL Open Font License](app/src/main/assets/licenses/roboto_flex_OFL.txt).
