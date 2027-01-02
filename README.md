# Grove - Plant Diary

Grove - Plant Diary is a native Android app for indoor, outdoor, and patio plants. It identifies species, stores a local care guide, and reminds you when to water, repot, or bring tender outdoor plants inside on cold nights.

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

On Android 13+, allow notifications when prompted so the daily watering reminder, morning checklist, and cold alerts can appear.

Current app version: **1.3.0** (`versionCode` 5).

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

If no key is saved yet, the photo flow explains this and lets you enter the species manually or save the plant as Unknown. When the daily Pl@ntNet quota is low or exhausted, the app shows an in-app warning and keeps the manual and Unknown fallbacks available.

## Location and growing zone

Cold-weather checks start unset. Open **Settings** and enter your city and USDA hardiness zone before overnight alerts can run.

In **Settings** you can:

- Search a city or ZIP with Open-Meteo geocoding
- Edit the location name, latitude, and longitude by hand
- Choose a USDA zone from 3a through 13b

Until both a location and a zone are saved, Grove skips cold-weather lookups and does not use a built-in city or coordinates. After they are saved, overnight lows are fetched for those coordinates and compared with each active **outdoor** plant's minimum safe temperature and the selected zone. Indoor-tagged plants are left out of overnight freeze alerts.

## Features

- Identify a plant from the camera or gallery, then confirm a match
- Fall back to manual entry with iNaturalist autocomplete and a built-in offline plant catalog
- Save a plant as **Unknown** with a photo and/or nickname and default care, then identify it later from the plant detail screen
- Tag each plant **Indoor** or **Outdoor**; existing plants default to Outdoor
- Recalculate watering when the Indoor/Outdoor tag is chosen or flipped, while still allowing a manual interval edit afterwards
- Store sunlight, watering interval, fertilizer schedule, and cold tolerance in Room
- Keep optional nicknames, notes, watering history, photo timelines, and given-away/lost status
- Honor JPEG EXIF orientation when photos are saved, and rotate any stored photo 90 degrees in place
- Show a morning watering checklist with **Watered** and **Snooze 1 day** actions
- Filter the Plants screen by Active or Given away/lost, plus All, Indoor, Outdoor, Unknown, and Due, combined with search
- Warn when overnight lows threaten cold-sensitive outdoor plants
- Support light, dark, and system appearance
- Export and import a local zip backup of plants, notes, history, settings, photos, placement tags, and unknown plants
- Export a shareable **Grove - Plant Diary** PDF showcase of each plant's latest photo, name, species, and Indoor/Outdoor tag
- Check GitHub Releases for a newer APK from Settings
- Read the bundled changelog from **Changelog** next to **Check for Updates** in Settings
- Browse the offline **Pest Guide** for common plant pests, symptoms, treatments, and prevention
- See offline, plant-specific propagation instructions on each plant's detail screen
- See a reference picture for each pest in the offline Pest Guide, with photo credits
- Get a daily watering reminder, on by default at 9 AM (change it in Settings), that lists every plant needing water that day
- Scroll the My Plants list with the search bar and filter chips moving out of the way, and back when scrolling up

The PDF export is a personal photo, name, and species showcase. The app has no marketplace, share-to-sell, or listing features.

## Version 1.3

- **Pest pictures:** each entry in the offline **Pest Guide** shows a reference picture when expanded, with a short photo credit underneath. **Image credits**, linked from the Pest Guide and from Settings, lists each picture's title, author, source page, and license.
- **Daily watering reminder:** On by default at 9 AM, change it in Settings. Settings has a **Daily watering reminder** switch and time. When it is on, one notification a day lists every plant that needs water that day. Nothing is sent when no plant is due, and tapping the notification opens My Plants.
- **My Plants:** the search bar and filter chips scroll away with the plant list and come back when you scroll up.

Pest Guide pictures are third-party photos, each under its own license. See [CREDITS.md](CREDITS.md).

## Version 1.2

- **Changelog:** Settings has a **Changelog** button beside **Check for Updates**. It opens a scrollable screen of release notes for v1.2.0, v1.1.0, and v1.0.0, newest first, read from a changelog bundled in the app.
- **Scrollable update dialog:** the **Update available** dialog scrolls when release notes are long, so they are not cut off on smaller screens.
- **Pest Guide:** a searchable offline guide covering spider mites, fungus gnats, mealybugs, aphids, scale insects, whiteflies, thrips, slugs and snails, root rot, and caterpillars. Each entry lists symptoms, how to spot the problem, common hosts, organic and home treatments, and prevention tips. Open it from the **Pest Guide** button on My Plants or from Settings.
- **Propagation:** the plant detail screen shows a **Propagation** card for the plant's species, with the method, best season, step-by-step instructions, and what to expect. Unknown and custom plants show general propagation guidance.

See [CHANGELOG.md](CHANGELOG.md) for the full release history.

## Version 1.1

- **Photo orientation:** captured and imported JPEGs are decoded with their EXIF orientation applied before Grove re-encodes them, so photos no longer save sideways. A **Rotate 90°** button is available while adding a plant and on the plant detail cover photo and timeline.
- **Indoor / Outdoor:** each plant stores a placement tag. Choosing Indoor on add, or flipping an existing plant between Indoor and Outdoor, rewrites the watering interval because indoor plants generally need less frequent watering. Overnight cold alerts skip Indoor plants.
- **Unknown plants:** you can save a plant without Pl@ntNet or a species name. Unknown plants stay clearly marked and can be identified later from plant detail.
- **Snooze 1 day:** due or overdue plants on the Today checklist can be deferred until tomorrow without logging a watering.
- **Filter chips:** Plants can be filtered by All, Indoor, Outdoor, Unknown, and Due together with the existing search and Active / Given away or lost filters.
- **Database:** Room migrates from schema 1 to 2 and defaults existing plants to Outdoor. Local backups restore missing placement tags as Outdoor.

## Development

```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

Unit tests cover watering schedule math, indoor/outdoor watering recalculation, snooze, plant list filters, unknown-plant handling, photo EXIF orientation mapping, Room placement migration defaults, backup import of older plant records, repotting reminders, zone-aware cold flagging with indoor exclusion, location query building, hidden profile sections, version comparison, API-limit warning rules, bundled changelog loading and ordering, pest guide loading and search, and propagation lookup with a fallback for unknown plants.
