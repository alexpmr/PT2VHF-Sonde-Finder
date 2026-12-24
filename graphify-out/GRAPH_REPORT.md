# Graph Report - sf-raio  (2026-12-24)

## Corpus Check
- 49 files · ~31,308 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 57 file(s) not represented in the graph (top: .xml 50, (none) 3, .properties 2)
- WARNING: 57 of 106 files seen (54%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 866 nodes · 1738 edges · 48 communities (31 shown, 17 thin omitted)
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 42 edges (avg confidence: 0.88)
- Token cost: 117,139 input · 0 output

## Graph Freshness
- Built from commit: `36d95053`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Tela principal e dados
- MainActivity.kt
- Documentação e backlog
- SondeMap
- Lógica de voo e alarme
- SondeHub
- inputs
- Test
- Build e assinatura no CI
- PlaceCache
- UpdateManager.kt
- HeadingTracker
- RadiusScaleTest
- with
- Script de screenshots
- CompassView.kt
- Atualização (versão do site)
- PredictionFeed
- MqttTest
- Página do backlog
- Idiomas do app
- Detector de proximidade
- Kind
- with
- PeaksAndVerticalSpeedTest
- screenshots.yml
- play_upload.py
- env
- track
- steps
- lat
- units
- window
- upload
- bundle
- play-bundle.yml
- check_bundle.sh script
- env

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 90 edges
2. `SondeMap` - 43 edges
3. `SondeHub` - 31 edges
4. `Sonde` - 26 edges
5. `PredictionFeed` - 24 edges
6. `QuietSondeHubTest` - 21 edges
7. `Point` - 19 edges
8. `SondeFeed` - 18 edges
9. `with` - 15 edges
10. `MqttTest` - 14 edges

## Surprising Connections (you probably didn't know these)
- `Upload key (alias sondefinder)` --semantically_similar_to--> `Permanent signing key (SHA-256 db5e19d5...121d)`  [INFERRED] [semantically similar]
  docs/play/PLAY-CONSOLE.md → README.md
- `Google Play release notes (pt-BR)` --conceptually_related_to--> `Bring 1.12.0 to Google Play (upload key reset)`  [INFERRED]
  docs/release-notes.md → BACKLOG.md
- `Store listing (name, short/full descriptions pt-BR and en-US)` --conceptually_related_to--> `Radius and time-window filter`  [AMBIGUOUS]
  docs/play/PLAY-CONSOLE.md → README.md
- `In-app notice for site APK users (become tester)` --conceptually_related_to--> `Closed test track (Testadores, 12 testers x 14 days)`  [INFERRED]
  BACKLOG.md → docs/play/PLAY-CONSOLE.md
- `github and play build flavors` --conceptually_related_to--> `Sensitive permissions (foreground location; no REQUEST_INSTALL_PACKAGES on Play)`  [INFERRED]
  BACKLOG.md → docs/play/PLAY-CONSOLE.md

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Sonde recovery guidance features** — readme_adf_compass, readme_proximity_detector, readme_landing_field, readme_landing_alarm, backlog_navigate_to_landing [INFERRED 0.75]
- **Google Play store rollout (listing, data safety, closed test, upload key)** — docs_play_play_console_store_listing, docs_play_play_console_data_safety, docs_play_play_console_closed_test, docs_play_play_console_upload_key, backlog_play_1_12_0_rollout, docs_release_notes_google_play_notes [INFERRED 0.85]
- **Signed release distribution pipeline (Actions -> site OTA / Play)** — readme_build_apk_workflow, readme_permanent_signing_key, readme_sync_sonde_release_workflow, readme_site_ota_update, readme_play_in_app_updates, backlog_github_play_flavors [INFERRED 0.85]

## Communities (48 total, 17 thin omitted)

### Community 1 - "MainActivity.kt"
Cohesion: 0.07
Nodes (4): Dialogs, Settings, SplashActivity, TesterInvite

### Community 2 - "Documentação e backlog"
Cohesion: 0.06
Nodes (43): In-app notice for site APK users (become tester), Landing alarm with app closed (foreground service), github and play build flavors, GPS heading by default (gpsWhenMoving = true), Historical search fix via /sondes/summary (v1.7.0), Navigate to landing (Google Maps / Waze), Bring 1.12.0 to Google Play (upload key reset), Share the sonde (WhatsApp, SondeHub link) (+35 more)

### Community 4 - "Lógica de voo e alarme"
Cohesion: 0.08
Nodes (11): FlightLogic, AlarmHit, Landing, Peaks, Phase, DOWN, NONE, UP (+3 more)

### Community 5 - "SondeHub"
Cohesion: 0.05
Nodes (15): SondeFeed, Detail, Query, Result, Point, Prediction, Recovery, Sonde (+7 more)

### Community 7 - "inputs"
Cohesion: 0.18
Nodes (11): lon, radius, wait, default, description, workflow_dispatch, default, description (+3 more)

### Community 8 - "Test"
Cohesion: 0.17
Nodes (4): Places, Units, PlacesJoinTest, UnitsTest

### Community 9 - "Build e assinatura no CI"
Cohesion: 0.07
Nodes (29): env, permissions, runs-on, steps, ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD, ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD (+21 more)

### Community 10 - "PlaceCache"
Cohesion: 0.10
Nodes (4): Detector, PlaceCache, ScreenAlarm, DetectorTest

### Community 11 - "UpdateManager.kt"
Cohesion: 0.07
Nodes (5): UpdateManager, Pkg, UsagePing, StoreUpdate, InstallStateUpdatedListener

### Community 12 - "HeadingTracker"
Cohesion: 0.11
Nodes (3): Bearing, HeadingTracker, BearingTest

### Community 13 - "RadiusScaleTest"
Cohesion: 0.15
Nodes (4): OnSeekBarChangeListener, OnSeekBarChangeListener, RadiusScale, RadiusScaleTest

### Community 14 - "with"
Cohesion: 0.09
Nodes (26): steps, ANDROID_KEYSTORE_BASE64, CODE, PLAY_TOKEN, TRACK, VERSION, env, id (+18 more)

### Community 15 - "Script de screenshots"
Cohesion: 0.50
Nodes (7): anr(), fix(), prefs(), screenshots.sh script, shot(), start(), tap()

### Community 16 - "CompassView.kt"
Cohesion: 0.08
Nodes (4): CompassView, Format, SondeIcons, FormatTest

### Community 19 - "MqttTest"
Cohesion: 0.17
Nodes (4): Mqtt, Packet, Reader, MqttTest

### Community 28 - "Kind"
Cohesion: 0.33
Nodes (5): Kind, LIVE, OLD, RECOVERED, Other

### Community 31 - "with"
Cohesion: 0.17
Nodes (12): with, api-level, arch, disable-animations, distribution, emulator-options, java-version, name (+4 more)

### Community 32 - "PeaksAndVerticalSpeedTest"
Cohesion: 0.11
Nodes (3): LandingAlarmTest, PeaksAndVerticalSpeedTest, SpeedAndHeightTest

### Community 33 - "screenshots.yml"
Cohesion: 0.29
Nodes (6): jobs, shots, name, on, runs-on, timeout-minutes

### Community 34 - "play_upload.py"
Cohesion: 0.26
Nodes (3): call(), main(), play_notes()

### Community 35 - "env"
Cohesion: 0.29
Nodes (7): LAT, LON, RADIUS, UNITS, WAIT, WINDOW, env

### Community 36 - "track"
Cohesion: 0.25
Nodes (8): track, on, workflow_dispatch, default, description, options, type, inputs

### Community 37 - "steps"
Cohesion: 0.50
Nodes (4): steps, name, run, uses

### Community 39 - "lat"
Cohesion: 0.67
Nodes (3): lat, default, description

### Community 40 - "units"
Cohesion: 0.67
Nodes (3): units, default, description

### Community 41 - "window"
Cohesion: 0.67
Nodes (3): window, default, description

### Community 42 - "upload"
Cohesion: 0.25
Nodes (8): upload, id-token, if, name, needs, permissions, runs-on, timeout-minutes

### Community 43 - "bundle"
Cohesion: 0.29
Nodes (7): outputs, runs-on, timeout-minutes, jobs, bundle, code, version

### Community 44 - "play-bundle.yml"
Cohesion: 0.33
Nodes (5): concurrency, group, name, permissions, contents

### Community 45 - "check_bundle.sh script"
Cohesion: 0.70
Nodes (4): expect(), gradle(), manifest(), check_bundle.sh script

### Community 46 - "env"
Cohesion: 0.40
Nodes (5): env, ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD, ANDROID_KEYSTORE_PASSWORD, EXPECTED_CERT_SHA256

## Ambiguous Edges - Review These
- `Store listing (name, short/full descriptions pt-BR and en-US)` → `Radius and time-window filter`  [AMBIGUOUS]
  docs/play/PLAY-CONSOLE.md · relation: conceptually_related_to

## Knowledge Gaps
- **18 isolated node(s):** `LIVE`, `OLD`, `RECOVERED`, `DOWN`, `NONE` (+13 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 206 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **17 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `MainActivity` connect `Tela principal e dados` to `MainActivity.kt`, `SondeMap`, `SondeHub`, `PlaceCache`, `HeadingTracker`, `.onLowMemory`, `CompassView.kt`, `PredictionFeed`, `.onStart`, `.onStop`?**
  _High betweenness centrality (0.289) - this node is a cross-community bridge._
- **Are the 4 inferred relationships involving `Sonde` (e.g. with `.sonde()` and `.partialFramesKeepWhatWasKnown()`) actually correct?**
  _`Sonde` has 4 INFERRED edges - model-reasoned connections that need verification._
- **What connects `LIVE`, `OLD`, `RECOVERED` to the rest of the system?**
  _18 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Tela principal e dados` be split into smaller, more focused modules?**
  _Cohesion score 0.058416139716952725 - nodes in this community are weakly interconnected._
- **Why does `SondeMap` connect `SondeMap` to `Tela principal e dados`, `MainActivity.kt`, `Camadas do mapa (MapLibre)`, `PlaceCache`, `.onLowMemory`, `.apply`, `.onStyle`, `Kind`, `.onStart`, `.onStop`?**
  _High betweenness centrality (0.082) - this node is a cross-community bridge._
- **Should `MainActivity.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.06914893617021277 - nodes in this community are weakly interconnected._

### Low-confidence Hints
_AMBIGUOUS edges — the extractor was unsure. Verify before acting on these._

- **What is the exact relationship between `Store listing (name, short/full descriptions pt-BR and en-US)` and `Radius and time-window filter`?**
  _Edge tagged AMBIGUOUS (relation: conceptually_related_to) - confidence is low._