# DFA Slots PH

[![Android CI](https://github.com/ixynrs/dfa-slots-ph/actions/workflows/android.yml/badge.svg)](https://github.com/ixynrs/dfa-slots-ph/actions/workflows/android.yml)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Contributor Covenant 2.1](https://img.shields.io/badge/Contributor%20Covenant-2.1-4baaaa.svg)](CODE_OF_CONDUCT.md)

An unofficial Android app that shows **live passport appointment slot availability across all DFA
(Department of Foreign Affairs, Philippines) consular offices** - Metro Manila, Luzon, Visayas and
Mindanao - in one clean, fast dashboard.

Pick the locations you care about (or select them **all** with one tap), and the app checks the same
schedule data the official booking site uses, highlights which offices have open dates, shows the
earliest opening per office, lists bookable time slots per date, and can notify you when new slots
appear.

> **Beta download:** **[dfa-slots-ph-0.1.0-beta.apk](https://github.com/ixynrs/dfa-slots-ph/releases/download/v0.1.0-beta/dfa-slots-ph-0.1.0-beta.apk)** -
> the signed release build (1.9 MB). Prefer the
> [debug build](https://github.com/ixynrs/dfa-slots-ph/releases/download/v0.1.0-beta/dfa-slots-ph-0.1.0-beta-debug.apk)
> (18.6 MB) for diagnostics; both are listed on the
> [v0.1.0-beta release](https://github.com/ixynrs/dfa-slots-ph/releases/tag/v0.1.0-beta).

<p align="center">
  <img src="docs/screenshots/01-dashboard.png" width="320" alt="DFA Slots PH dashboard showing live slot availability per office">
</p>

## Screenshots

<table>
  <tr>
    <td align="center" valign="top"><img src="docs/screenshots/02-locations.png" width="240" alt="Locations tab with offices grouped by region"><br><sub>Choose offices per region, or all at once</sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/03-office-slots.png" width="240" alt="Office detail with an open date expanded into time slots"><br><sub>Open dates expand into bookable times</sub></td>
    <td align="center" valign="top"><img src="docs/screenshots/04-settings.png" width="240" alt="Settings tab with engine mode, applicant count and refresh options"><br><sub>Engines, applicant count, refresh options</sub></td>
  </tr>
</table>

Captured in Demo mode, so the dates and times above are sample data rather than live availability.

## Features

- **All-DFA coverage** - 45 offices in the bundled catalog (the official *Where to Apply*
  list plus the Aseana courtesy lane and the legacy Cotabato site), grouped by region,
  searchable by office or mall.
- **Select all / select per region** - watch the whole country or just your area.
- **Live availability dashboard** - pulsing status per office, earliest open date, open-date counts,
  progressive results (offices fill in as they are checked), pull-to-refresh, optional
  auto-refresh with a countdown.
- **Per-date time slots** - tap an open date to expand the actual bookable times with
  Available / Fully Booked chips.
- **Slot notifications** - a background check (WorkManager) alerts you the moment new dates appear
  at any of your selected offices.
- **Cloudflare-aware networking** - the DFA site sits behind Cloudflare, so the app ships with two
  engines: a fast direct API client, and a real in-app WebView engine that executes the slot queries
  *inside* the actual passport.gov.ph page (same cookies, same fingerprint, same anti-forgery
  token). If the site ever shows a security check, you complete it once on a friendly screen and
  the app continues automatically.
- **Demo mode** - deterministic sample data so you can explore the full experience offline.
- **Modern UX** - Jetpack Compose + Material 3, dynamic dark/light schemes, shimmer loading,
  empty/error states, haptic-friendly status pills.

## How it works

The DFA Online Passport Appointment System (`passport.gov.ph`) exposes the schedule data its own
booking flow uses:

| Endpoint | Request | Response |
|---|---|---|
| `POST /appointment/timeslot/available` | `fromDate, toDate, siteId, requestedSlots` (form) | JSON array of `{AppointmentDate: <ms>, IsAvailable: <bool>}` |
| `POST /appointment/timeslot` | `preferredDate, siteId, requiredSlots` (form) | HTML with per-timeslot `Available` / `Fully Booked` labels |

The app calls these through three interchangeable engines (`data/engine/`):

1. **DirectEngine** - OkHttp with browser-like headers; bootstraps the anti-forgery token and
   cookies from `/appointment`. Fastest path when the site's edge lets it through.
2. **WebViewEngine** - a hidden WebView loads the real `passport.gov.ph/appointment` page; slot
   queries then run as same-origin `fetch()` calls injected into that page via
   `evaluateJavascript`, so Cloudflare sees a genuine browser session. Handles the (rare)
   interactive challenge via a dedicated unlock screen; cookies persist afterward.
3. **DemoEngine** - deterministic sample data.

**Auto mode** tries Direct first and falls back to the WebView engine (with a cooldown after a
block). The bundled office catalog carries the known site IDs; **Settings → "Sync site IDs from
DFA site"** walks the live booking wizard once and learns the IDs of newly opened offices.

> The user-facing flow mirrors the official site: this is a *monitor*. Booking always happens on
> https://www.passport.gov.ph - the app deep-links you there from every office screen.

## Build

Requirements: JDK 17, Android SDK 35 (build-tools 35.0.0), Gradle 8.9+.

```bash
# Android Studio: File > Open this folder, then Run
# CLI:
./gradlew assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease   # app/build/outputs/apk/release/app-release.apk (signed, R8 minified)
```

Release signing is read from the environment - `DFA_KEYSTORE_PATH`, `DFA_KEYSTORE_PASSWORD`,
`DFA_KEY_ALIAS`, `DFA_KEY_PASSWORD`. CI decodes the keystore from repository secrets; with no keystore
the release variant still builds, it just stays unsigned. No signing material is committed.

minSdk 26 (Android 8.0), targetSdk 35.

## Project layout

```
app/src/main/java/ph/dfaslots/app/
├── DfaSlotsApp.kt            # Application + manual DI container
├── MainActivity.kt           # Edge-to-edge + deep links
├── data/
│   ├── Models.kt            # Office, DateAvailability, Timeslot, states
│   ├── DfaEndpoints.kt      # passport.gov.ph endpoints
│   ├── DfaParsing.kt        # tolerant JSON/HTML parsers + snapshots
│   ├── OfficeCatalog.kt     # bundled catalog + live-synced site IDs
│   ├── SlotRepository.kt    # concurrency, transitions, notifications
│   ├── settings/AppSettings.kt   # DataStore preferences
│   └── engine/              # Direct / WebView / Demo engines + coordinator
├── notify/Notifier.kt       # high-priority channel + deep-linked alerts
├── work/SlotMonitorWorker.kt# periodic background check
└── ui/                      # Compose Material 3 (dashboard, locations, detail, settings, unlock)
```

## Disclaimers

- Unofficial project, not affiliated with the DFA. Data is read from the public appointment system
  exactly as the official site presents it.
- **Passport appointments are free and can only be made via https://www.passport.gov.ph.** Never
  use fixers or paid booking services (per the DFA's own warning).
- Slot data changes minute-to-minute on a first-come-first-served basis; the app shows the live
  state at check time.

## Contributing

Contributions are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for the development setup, code
guidelines, and pull-request process, and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) for community
expectations.

This is a **read-only monitor**: changes that automate bookings, resell or assist appointments, or
bypass the site's anti-bot measures beyond the existing in-app browser session will not be merged.
The project also adds no analytics, trackers, or ads.

## Security

Please report vulnerabilities privately - see [SECURITY.md](SECURITY.md). Do not open a public issue
for a security report.

## License

Licensed under the **[Apache License, Version 2.0](LICENSE)**; third-party attributions are listed in
[NOTICE](NOTICE). Contributing is governed by the same license (see
[CONTRIBUTING.md](CONTRIBUTING.md#licensing-of-contributions)).

```text
SPDX-License-Identifier: Apache-2.0
Copyright 2026 The DFA Slots PH Project Contributors
```

The license covers the source code in this repository only. It does not grant rights to the
Department of Foreign Affairs' name, marks, website, or appointment data; this is an unofficial
client, and appointments can only be booked at <https://www.passport.gov.ph>.
