# Graph Report - sonde-finder  (2026-12-31)

## Corpus Check
- 42 files · ~24,155 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 56 file(s) not represented in the graph (top: .xml 50, (none) 2, .properties 2)
- WARNING: 56 of 98 files seen (57%) have no supported extractor and are missing from this graph entirely. It may look complete while representing only part of the codebase.

## Summary
- 704 nodes · 1319 edges · 36 communities (18 shown, 18 thin omitted)
- Extraction: 97% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 32 edges (avg confidence: 0.88)
- Token cost: 117,139 input · 0 output

## Graph Freshness
- Built from commit: `0983f46c`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Tela principal e dados
- Ciclo de vida das telas
- Documentação e backlog
- Lógica de voo e alarme
- SondeHub
- with
- Endereço e unidades
- Build e assinatura no CI
- PlaceCache
- Atualização OTA do site
- HeadingTracker
- play_upload.py
- SondeMap
- Script de screenshots
- CompassView.kt
- Atualização (versão do site)
- play/java/com/pt2vhf/sondefinder/StoreUpdate.kt
- with
- Página do backlog
- Idiomas do app
- Detector de proximidade
- upload
- bundle
- steps
- Kind
- env
- env

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 84 edges
2. `SondeMap` - 43 edges
3. `SondeHub` - 24 edges
4. `with` - 16 edges
5. `HeadingTracker` - 13 edges
6. `Sonde` - 13 edges
7. `Point` - 12 edges
8. `with` - 12 edges
9. `Format` - 11 edges
10. `SondeHubParseTest` - 11 edges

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

## Communities (36 total, 18 thin omitted)

### Community 1 - "Ciclo de vida das telas"
Cohesion: 0.06
Nodes (6): Dialogs, OnSeekBarChangeListener, OnSeekBarChangeListener, Settings, SplashActivity, TesterInvite

### Community 2 - "Documentação e backlog"
Cohesion: 0.06
Nodes (43): In-app notice for site APK users (become tester), Landing alarm with app closed (foreground service), github and play build flavors, GPS heading by default (gpsWhenMoving = true), Historical search fix via /sondes/summary (v1.7.0), Navigate to landing (Google Maps / Waze), Bring 1.12.0 to Google Play (upload key reset), Share the sonde (WhatsApp, SondeHub link) (+35 more)

### Community 4 - "Lógica de voo e alarme"
Cohesion: 0.09
Nodes (10): FlightLogic, AlarmHit, Landing, Phase, DOWN, NONE, UP, LandingAlarm (+2 more)

### Community 5 - "SondeHub"
Cohesion: 0.07
Nodes (15): Bearing, SondeFeed, Detail, Query, Result, Point, Prediction, Recovery (+7 more)

### Community 7 - "with"
Cohesion: 0.06
Nodes (33): LAT, LON, lat, lon, jobs, shots, default, description (+25 more)

### Community 8 - "Endereço e unidades"
Cohesion: 0.06
Nodes (8): Format, Places, Units, LandingAlarmTest, SpeedAndHeightTest, FormatTest, PlacesJoinTest, UnitsTest

### Community 9 - "Build e assinatura no CI"
Cohesion: 0.07
Nodes (29): env, permissions, runs-on, steps, ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD, ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD (+21 more)

### Community 10 - "PlaceCache"
Cohesion: 0.11
Nodes (3): Detector, PlaceCache, ScreenAlarm

### Community 11 - "Atualização OTA do site"
Cohesion: 0.12
Nodes (3): UpdateManager, Pkg, UsagePing

### Community 13 - "play_upload.py"
Cohesion: 0.08
Nodes (22): expect(), gradle(), manifest(), check_bundle.sh script, call(), main(), play_notes(), concurrency (+14 more)

### Community 15 - "Script de screenshots"
Cohesion: 0.52
Nodes (6): fix(), prefs(), screenshots.sh script, shot(), start(), tap()

### Community 19 - "with"
Cohesion: 0.13
Nodes (15): with, access_token_lifetime, access_token_scopes, create_credentials_file, distribution, if-no-files-found, java-version, name (+7 more)

### Community 27 - "upload"
Cohesion: 0.20
Nodes (10): upload, permissions, contents, id-token, if, name, needs, permissions (+2 more)

### Community 28 - "bundle"
Cohesion: 0.29
Nodes (7): outputs, runs-on, timeout-minutes, jobs, bundle, code, version

### Community 29 - "steps"
Cohesion: 0.43
Nodes (7): steps, id, if, name, run, uses, steps

### Community 30 - "Kind"
Cohesion: 0.33
Nodes (5): Kind, LIVE, OLD, RECOVERED, Other

### Community 31 - "env"
Cohesion: 0.33
Nodes (6): ANDROID_KEYSTORE_BASE64, CODE, PLAY_TOKEN, TRACK, VERSION, env

### Community 32 - "env"
Cohesion: 0.40
Nodes (5): env, ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD, ANDROID_KEYSTORE_PASSWORD, EXPECTED_CERT_SHA256

## Ambiguous Edges - Review These
- `Store listing (name, short/full descriptions pt-BR and en-US)` → `Radius and time-window filter`  [AMBIGUOUS]
  docs/play/PLAY-CONSOLE.md · relation: conceptually_related_to

## Knowledge Gaps
- **18 isolated node(s):** `LIVE`, `OLD`, `RECOVERED`, `DOWN`, `NONE` (+13 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 188 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **18 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `MainActivity` connect `Tela principal e dados` to `Ciclo de vida das telas`, `.onLowMemory`, `.onStart`, `.onStop`, `SondeHub`, `PlaceCache`, `HeadingTracker`, `SondeMap`, `CompassView.kt`?**
  _High betweenness centrality (0.263) - this node is a cross-community bridge._
- **What connects `LIVE`, `OLD`, `RECOVERED` to the rest of the system?**
  _18 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Tela principal e dados` be split into smaller, more focused modules?**
  _Cohesion score 0.06807511737089202 - nodes in this community are weakly interconnected._
- **Why does `SondeMap` connect `SondeMap` to `Tela principal e dados`, `.onLowMemory`, `.onStart`, `.onStyle`, `.onStop`, `Ciclo de vida das telas`, `Camadas do mapa (MapLibre)`, `PlaceCache`, `HeadingTracker`, `.apply`, `Kind`?**
  _High betweenness centrality (0.090) - this node is a cross-community bridge._
- **Should `Ciclo de vida das telas` be split into smaller, more focused modules?**
  _Cohesion score 0.06038961038961039 - nodes in this community are weakly interconnected._
- **Why does `SondeHub` connect `SondeHub` to `Tela principal e dados`?**
  _High betweenness centrality (0.034) - this node is a cross-community bridge._

### Low-confidence Hints
_AMBIGUOUS edges — the extractor was unsure. Verify before acting on these._

- **What is the exact relationship between `Store listing (name, short/full descriptions pt-BR and en-US)` and `Radius and time-window filter`?**
  _Edge tagged AMBIGUOUS (relation: conceptually_related_to) - confidence is low._