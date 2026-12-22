# Graph Report - sonde-finder  (2026-12-02)

## Corpus Check
- Corpus is ~19,012 words - fits in a single context window. You may not need a graph.

## Summary
- 488 nodes · 886 edges · 26 communities (10 shown, 16 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 27 edges (avg confidence: 0.9)
- Token cost: 117,139 input · 0 output

## Community Hubs (Navigation)
- Tela principal e dados
- Ciclo de vida das telas
- Documentação e backlog
- Mapa e ciclo de vida
- Lógica de voo e alarme
- Cliente SondeHub e modelos
- Workflows de CI
- Endereço e unidades
- Build e assinatura no CI
- Workflow de screenshots
- Atualização OTA do site
- Atualização pelo Google Play
- Bússola (CompassView)
- Controles deslizantes
- Script de screenshots
- Ícones de balão e paraquedas
- Atualização (versão do site)
- Página do backlog
- Idiomas do app
- Detector de proximidade

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 88 edges
2. `SondeMap` - 43 edges
3. `SondeHub` - 16 edges
4. `with` - 12 edges
5. `Point` - 10 edges
6. `UpdateManager` - 10 edges
7. `LandingTest` - 9 edges
8. `steps` - 7 edges
9. `CompassView` - 7 edges
10. `Phase` - 7 edges

## Surprising Connections (you probably didn't know these)
- `Upload key (alias sondefinder)` --semantically_similar_to--> `Permanent signing key (SHA-256 db5e19d5...121d)`  [INFERRED] [semantically similar]
  docs/play/PLAY-CONSOLE.md → README.md
- `Store listing (name, short/full descriptions pt-BR and en-US)` --conceptually_related_to--> `Radius and time-window filter`  [AMBIGUOUS]
  docs/play/PLAY-CONSOLE.md → README.md
- `Google Play release notes (pt-BR)` --conceptually_related_to--> `Bring 1.12.0 to Google Play (upload key reset)`  [INFERRED]
  docs/release-notes.md → BACKLOG.md
- `Store listing (name, short/full descriptions pt-BR and en-US)` --conceptually_related_to--> `PT2VHF Sonde Finder (Android app)`  [INFERRED]
  docs/play/PLAY-CONSOLE.md → README.md
- `Bring 1.12.0 to Google Play (upload key reset)` --references--> `Closed test track (Testadores, 12 testers x 14 days)`  [INFERRED]
  BACKLOG.md → docs/play/PLAY-CONSOLE.md

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Signed release distribution pipeline (Actions -> site OTA / Play)** — readme_build_apk_workflow, readme_permanent_signing_key, readme_sync_sonde_release_workflow, readme_site_ota_update, readme_play_in_app_updates, backlog_github_play_flavors [INFERRED 0.85]
- **Google Play store rollout (listing, data safety, closed test, upload key)** — docs_play_play_console_store_listing, docs_play_play_console_data_safety, docs_play_play_console_closed_test, docs_play_play_console_upload_key, backlog_play_1_12_0_rollout, docs_release_notes_google_play_notes [INFERRED 0.85]
- **Sonde recovery guidance features** — readme_adf_compass, readme_proximity_detector, readme_landing_field, readme_landing_alarm, backlog_navigate_to_landing [INFERRED 0.75]

## Communities (26 total, 16 thin omitted)

### Community 2 - "Documentação e backlog"
Cohesion: 0.06
Nodes (43): In-app notice for site APK users (become tester), Landing alarm with app closed (foreground service), github and play build flavors, GPS heading by default (gpsWhenMoving = true), Historical search fix via /sondes/summary (v1.7.0), Navigate to landing (Google Maps / Waze), Bring 1.12.0 to Google Play (upload key reset), Share the sonde (WhatsApp, SondeHub link) (+35 more)

### Community 3 - "Mapa e ciclo de vida"
Cohesion: 0.08
Nodes (6): SondeMap, Kind, LIVE, OLD, RECOVERED, Other

### Community 4 - "Lógica de voo e alarme"
Cohesion: 0.10
Nodes (9): FlightLogic, AlarmHit, Landing, Phase, DOWN, NONE, UP, FlightLogicTest (+1 more)

### Community 5 - "Cliente SondeHub e modelos"
Cohesion: 0.15
Nodes (6): Point, Prediction, Recovery, Sonde, SondeHub, Flight

### Community 7 - "Workflows de CI"
Cohesion: 0.08
Nodes (21): jobs, name, on, pull_request, push, workflow_dispatch, branches, lat (+13 more)

### Community 8 - "Endereço e unidades"
Cohesion: 0.14
Nodes (4): Places, Units, PlacesJoinTest, UnitsTest

### Community 9 - "Build e assinatura no CI"
Cohesion: 0.09
Nodes (22): env, permissions, runs-on, steps, ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD, ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD (+14 more)

### Community 10 - "Workflow de screenshots"
Cohesion: 0.11
Nodes (19): LAT, LON, steps, env, name, run, uses, with (+11 more)

### Community 11 - "Atualização OTA do site"
Cohesion: 0.24
Nodes (3): UpdateManager, Pkg, UsagePing

### Community 15 - "Script de screenshots"
Cohesion: 0.52
Nodes (6): fix(), prefs(), screenshots.sh script, shot(), start(), tap()

## Ambiguous Edges - Review These
- `Radius and time-window filter` → `Store listing (name, short/full descriptions pt-BR and en-US)`  [AMBIGUOUS]
  docs/play/PLAY-CONSOLE.md · relation: conceptually_related_to

## Knowledge Gaps
- **18 isolated node(s):** `UP`, `DOWN`, `NONE`, `LIVE`, `OLD` (+13 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 140 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **16 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `MainActivity` connect `Tela principal e dados` to `Ciclo de vida das telas`, `Mapa e ciclo de vida`, `Cliente SondeHub e modelos`, `Atualização OTA do site`, `Bússola (CompassView)`, `Salvar estado da tela`?**
  _High betweenness centrality (0.321) - this node is a cross-community bridge._
- **What connects `UP`, `DOWN`, `NONE` to the rest of the system?**
  _18 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Tela principal e dados` be split into smaller, more focused modules?**
  _Cohesion score 0.06342342342342343 - nodes in this community are weakly interconnected._
- **Why does `SondeMap` connect `Mapa e ciclo de vida` to `Tela principal e dados`, `Salvar estado da tela`, `Camadas do mapa (MapLibre)`?**
  _High betweenness centrality (0.138) - this node is a cross-community bridge._
- **Should `Ciclo de vida das telas` be split into smaller, more focused modules?**
  _Cohesion score 0.04591836734693878 - nodes in this community are weakly interconnected._
- **Why does `CompassView` connect `Bússola (CompassView)` to `Ícones de balão e paraquedas`, `Tela principal e dados`?**
  _High betweenness centrality (0.032) - this node is a cross-community bridge._

### Low-confidence Hints
_AMBIGUOUS edges — the extractor was unsure. Verify before acting on these._

- **What is the exact relationship between `Radius and time-window filter` and `Store listing (name, short/full descriptions pt-BR and en-US)`?**
  _Edge tagged AMBIGUOUS (relation: conceptually_related_to) - confidence is low._