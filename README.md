# Grove - Plant Diary

Grove - Plant Diary is a native Android app for outdoor and patio plants. It identifies species, stores a local care guide, and reminds you when to water, repot, or bring tender plants inside on cold nights.

Everything after the initial identification or weather lookup stays on the device. There are no accounts, no cloud sync, and no humidity tracking.

## Install

Android 8.0 (API 26) or newer is required.

1. Download the latest release APK, or build one:

   ```bash
   ./gradlew assembleRelease
   ```

2. The unsigned or locally signed APK is written under `app/build/outputs/apk/`.
3. Copy the APK to your phone, open it, and allow the install if Android asks.
4. Launch **Grove - Plant Diary**.

On Android 13+, allow notifications when prompted so the morning checklist and cold alerts can appear.

## Release signing

Public builds work without a keystore. If you have a release key, point Gradle at it with either:

- the `GROVE_KEYSTORE_PROPERTIES` environment variable, or
- a local `keystore.properties` file

Never commit keystores or `keystore.properties`.

## Add a free Pl@ntNet API key

Photo identification uses the Pl@ntNet API. The app never ships with a fake key.

1. Create a free account at [https://my.plantnet.org](https://my.plantnet.org).
2. Open your API key page and copy the key. The free tier includes 500 identifications per day.
3. Open **Settings**.
4. Paste the key into **Pl@ntNet API key** and tap **Save API key**.

If no key is saved yet, the photo flow explains this and lets you enter the species manually instead. When the daily Pl@ntNet quota is low or exhausted, the app shows an in-app warning and keeps the manual fallback available.

## Location and growing zone

Cold-weather checks start unset. Open **Settings** and enter your city and USDA hardiness zone before overnight alerts can run.

In **Settings** you can:

- Search a city or ZIP with Open-Meteo geocoding
- Edit the location name, latitude, and longitude by hand
- Choose a USDA zone from 3a through 13b

Until both a location and a zone are saved, Grove skips cold-weather lookups and does not use a built-in city or coordinates. After they are saved, overnight lows are fetched for those coordinates and compared with each active plant's minimum safe temperature and the selected zone.

## Features

- Identify a plant from the camera or gallery, then confirm a match
- Fall back to manual entry with iNaturalist autocomplete and a built-in offline plant catalog
- Store sunlight, watering interval, fertilizer schedule, and cold tolerance in Room
- Keep optional nicknames, notes, watering history, photo timelines, and given-away/lost status
- Show a morning watering checklist and optional repotting reminders
- Warn when overnight lows threaten cold-sensitive plants
- Support light, dark, and system appearance
- Export and import a local zip backup of plants, notes, history, settings, and photos
- Export a shareable **Grove - Plant Diary** PDF showcase of each plant's latest photo, name, and species
- Check GitHub Releases for a newer APK from Settings

The PDF export is a personal photo, name, and species showcase. The app has no marketplace, share-to-sell, or listing features.

## Development

```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

Unit tests cover watering schedule math, repotting reminders, zone-aware cold flagging, location query building, hidden profile sections, version comparison, and API-limit warning rules.
