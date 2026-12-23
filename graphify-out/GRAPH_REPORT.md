# Graph Report - sf-raio  (2026-12-23)

## Corpus Check
- 45 files · ~27,505 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 57 file(s) not represented in the graph (top: .xml 50, (none) 3, .properties 2)
- WARNING: 57 of 102 files seen (56%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 745 nodes · 1524 edges · 42 communities (21 shown, 21 thin omitted)
- Extraction: 97% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 38 edges (avg confidence: 0.89)
- Token cost: 117,139 input · 0 output

## Graph Freshness
- Built from commit: `1a5ac885`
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
- Atualização OTA do site
- HeadingTracker
- RadiusScaleTest
- play/java/com/pt2vhf/sondefinder/StoreUpdate.kt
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
- screenshots.yml
- Test
- env
- steps
- lat
- units
- window

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 86 edges
2. `SondeMap` - 43 edges
3. `PredictionFeed` - 24 edges
4. `SondeHub` - 24 edges
5. `Point` - 17 edges
6. `Sonde` - 17 edges
7. `MqttTest` - 14 edges
8. `SondeHubParseTest` - 14 edges
9. `HeadingTracker` - 13 edges
10. `Format` - 12 edges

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

## Communities (42 total, 21 thin omitted)

### Community 1 - "MainActivity.kt"
Cohesion: 0.06
Nodes (6): Dialogs, OnSeekBarChangeListener, OnSeekBarChangeListener, Settings, SplashActivity, TesterInvite

### Community 2 - "Documentação e backlog"
Cohesion: 0.06
Nodes (43): In-app notice for site APK users (become tester), Landing alarm with app closed (foreground service), github and play build flavors, GPS heading by default (gpsWhenMoving = true), Historical search fix via /sondes/summary (v1.7.0), Navigate to landing (Google Maps / Waze), Bring 1.12.0 to Google Play (upload key reset), Share the sonde (WhatsApp, SondeHub link) (+35 more)

### Community 4 - "Lógica de voo e alarme"
Cohesion: 0.09
Nodes (10): FlightLogic, AlarmHit, Landing, Phase, DOWN, NONE, UP, LandingAlarm (+2 more)

### Community 5 - "SondeHub"
Cohesion: 0.09
Nodes (12): Peaks, SondeFeed, Detail, Query, Result, Point, Prediction, Recovery (+4 more)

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
Cohesion: 0.12
Nodes (3): Detector, PlaceCache, ScreenAlarm

### Community 11 - "Atualização OTA do site"
Cohesion: 0.12
Nodes (3): UpdateManager, Pkg, UsagePing

### Community 13 - "RadiusScaleTest"
Cohesion: 0.09
Nodes (4): RadiusScale, LandingAlarmTest, RadiusScaleTest, SpeedAndHeightTest

### Community 15 - "Script de screenshots"
Cohesion: 0.50
Nodes (7): anr(), fix(), prefs(), screenshots.sh script, shot(), start(), tap()

### Community 19 - "MqttTest"
Cohesion: 0.17
Nodes (4): Mqtt, Packet, Reader, MqttTest

### Community 28 - "Kind"
Cohesion: 0.29
Nodes (5): Kind, LIVE, OLD, RECOVERED, Other

### Community 31 - "with"
Cohesion: 0.17
Nodes (12): with, api-level, arch, disable-animations, distribution, emulator-options, java-version, name (+4 more)

### Community 33 - "screenshots.yml"
Cohesion: 0.29
Nodes (6): jobs, shots, name, on, runs-on, timeout-minutes

### Community 34 - "Test"
Cohesion: 0.07
Nodes (7): Bearing, Format, PeaksAndVerticalSpeedTest, BearingTest, DetectorTest, FormatTest, SondeFeedTest

### Community 35 - "env"
Cohesion: 0.29
Nodes (7): LAT, LON, RADIUS, UNITS, WAIT, WINDOW, env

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

## Ambiguous Edges - Review These
- `Store listing (name, short/full descriptions pt-BR and en-US)` → `Radius and time-window filter`  [AMBIGUOUS]
  docs/play/PLAY-CONSOLE.md · relation: conceptually_related_to

## Knowledge Gaps
- **18 isolated node(s):** `LIVE`, `OLD`, `RECOVERED`, `DOWN`, `NONE` (+13 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 161 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **21 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `MainActivity` connect `Tela principal e dados` to `.onLowMemory`, `MainActivity.kt`, `SondeMap`, `SondeHub`, `PlaceCache`, `HeadingTracker`, `CompassView.kt`, `PredictionFeed`, `Kind`, `.onStart`, `.onStop`?**
  _High betweenness centrality (0.335) - this node is a cross-community bridge._
- **What connects `LIVE`, `OLD`, `RECOVERED` to the rest of the system?**
  _18 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Tela principal e dados` be split into smaller, more focused modules?**
  _Cohesion score 0.06832298136645963 - nodes in this community are weakly interconnected._
- **Why does `SondeMap` connect `SondeMap` to `Tela principal e dados`, `.onLowMemory`, `MainActivity.kt`, `.applyBrightness`, `Camadas do mapa (MapLibre)`, `PlaceCache`, `HeadingTracker`, `.apply`, `.symbols`, `Kind`, `.onStart`, `.onStop`?**
  _High betweenness centrality (0.101) - this node is a cross-community bridge._
- **Should `MainActivity.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.06038961038961039 - nodes in this community are weakly interconnected._
- **Why does `PredictionFeed` connect `PredictionFeed` to `Tela principal e dados`, `PlaceCache`, `Lógica de voo e alarme`, `SondeHub`?**
  _High betweenness centrality (0.071) - this node is a cross-community bridge._

### Low-confidence Hints
_AMBIGUOUS edges — the extractor was unsure. Verify before acting on these._

- **What is the exact relationship between `Store listing (name, short/full descriptions pt-BR and en-US)` and `Radius and time-window filter`?**
  _Edge tagged AMBIGUOUS (relation: conceptually_related_to) - confidence is low._