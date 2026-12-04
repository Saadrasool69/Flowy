# Flow — Master Product & Engineering Plan

**Repository:** `Saadrasool69/Flowy`  
**Reference:** `Saadrasool69/newtube` (technical reference only)  
**Package:** `com.saadrasool69.flow`  
**Target device:** Infinix Hot 50i-class Android hardware  
**Product direction:** Independent, lightweight Android video app with a familiar creator-video experience and Flow's own visual identity.

This is the source of truth for scope, sequencing and acceptance. A screen is not a feature until its data and actions work.

## Product scope

### Main navigation
- Home: paginated video feed with thumbnails, titles, channel identity and real watch actions.
- Subscriptions: signed-in user's subscriptions and their recent uploads.
- Shorts: vertical swipe feed, per-item actions and real playback.
- Music: music-oriented browse/search surfaces; do not claim a catalogue until a source is integrated.
- Live: live content discovery and playback where available.
- Downloads: queue, progress, pause/resume, cancel, completed files and offline playback.
- Library/Profile: history, playlists, liked/saved content, account details and settings.
- Search: query suggestions, results, filters and navigation to channel/watch pages.
- Watch: player, metadata, channel actions, related videos, comments only if a supported data source exists.

### Account and data
- Google sign-in only through an approved, tested authentication approach.
- Fetch account-bound subscriptions and playlists only after successful authorization.
- Store tokens securely; never commit client secrets, refresh tokens, keystores or API keys.
- Provide signed-out, loading, empty, offline, rate-limited and recoverable-error states.
- Never fabricate account data or present sample cards as live content.

### Playback and downloads
- Adopt AndroidX Media3 / ExoPlayer, following NewTube's verified 1.10.1 stack.
- Support common adaptive and progressive streams (DASH/HLS) when a valid source resolver provides them.
- Provide play/pause, seek, duration, orientation/fullscreen, audio and subtitle track selection.
- Background playback and notification/media controls via MediaSessionService after foreground playback is stable.
- Downloads: explicit queue, progress, cancellation, retry, storage checks, integrity checks and offline playback.
- Enforce a maximum selected source quality of 1080p; do not upscale.
- Local device video browsing and playback must work independently of any online provider.

## Technology decisions

| Area | Decision |
|---|---|
| App UI | Kotlin + Jetpack Compose (retain Flow's current foundation) |
| Player | AndroidX Media3 ExoPlayer 1.10.1 |
| Streaming transports | Media3 OkHttp data source; assess Cronet integration from NewTube after dependency audit |
| Images | Glide or Coil; choose one after dependency/size comparison |
| Account/data | NewTube MediaServiceCore / SharedModules only after source, compatibility and license audit |
| Local media | Android MediaStore + scoped storage |
| Background playback | Media3 MediaSession + foreground service |
| Persistence | Room/DataStore only where required |
| CI | GitHub Actions, JDK 17 initially; pin compatible AGP/Gradle and SDK versions |

Do not import NewTube's entire application or its old root build blindly. Its repository uses Java/Android Views, custom modules and two submodules; Flow currently uses Kotlin/Compose. Reuse narrowly behind Flow-owned interfaces.

## Phased implementation

### Phase 0 — Audit and architecture (in progress)
- [x] Verify Flow's current files, package, Gradle setup and CI.
- [x] Verify NewTube's player stack and submodule references.
- [x] Record known YouTube API / unofficial resolver limitations.
- [x] Publish NewTube technology integration plan.
- [x] Inspect candidate service-module entry points and top-level licenses.
- [x] Confirm the current Flow/Compose foundation and Media3 dependency line.
- [ ] Audit every transitive dependency and source file before importing service modules.
- [ ] Lock architecture and dependency versions before service integration.

**Exit:** architecture document, dependency matrix and licensing notes reviewed.

### Phase 1 — Real app foundation (start now)
- [ ] Replace the static demo shell with complete functional navigation and screen state.
- [x] Add Media3 and implement local video discovery.
- [x] Implement a real watch/player screen with controls and lifecycle handling.
- [x] Add search over local library (Downloads/Library still need persistent foundations).
- [x] Add runtime media permission request and basic empty/error states.
- [x] Verify debug build in GitHub Actions (latest local-player commit succeeded; physical-device playback remains pending).

**Exit:** app lists actual device videos and plays a selected file; no fake content.

### Phase 2 — Flow UI parity
- [ ] Rebuild the supplied HTML prototype in Compose: home/feed, chips, tabs, Shorts grid/player, watch, channel, profile/library and mini-player.
- [ ] Use real models and navigation arguments; no hard-coded placeholder video cards.
- [ ] Add thumbnail loading, skeleton/loading/error states and responsive layouts.
- [ ] Validate visual parity against the supplied demo.

**Exit:** every visible navigation item opens a meaningful implemented screen.

### Phase 3 — Online catalogue and account
- [ ] Integrate a supported service/resolver behind repository interfaces.
- [ ] Implement search, metadata, channel pages, feeds and pagination.
- [ ] Implement account sign-in and secure token storage.
- [x] Add account adapter for subscriptions and playlists; expose playlist listing in Library (live account verification pending).
- [ ] Add graceful handling for service changes, rate limits and unavailable content.

**Exit:** real online results and authorized account data are visible and refresh correctly.

### Phase 4 — Streaming player
- [ ] Resolve real source formats and attach them to Media3.
- [x] Add audio/subtitle track selection dialogs (stream/device verification pending).
- [ ] Add orientation/fullscreen, PiP if stable, and background playback.
- [ ] Add MediaSession notification and headset/Bluetooth controls.
- [ ] Test network changes, stream expiry, retries and lifecycle transitions.

**Exit:** real online videos play reliably on target hardware.

### Phase 5 — Downloads
- [ ] Integrate supported stream fetching and storage handling.
- [ ] Add quality selection up to 1080p only when available.
- [x] Add background download queue, progress, cancellation, retry-on-network-failure and offline-file opening.
- [x] Add pause/resume controls using WorkManager cancellation and resumable partial files when the same source format remains available.
- [x] Add completed/failed/cancelled download deletion with app-private path validation.
- [ ] Add storage-space preflight and end-to-end file integrity verification.
- [ ] Verify downloaded media can be played offline.
- [ ] Document provider restrictions; do not promise downloads where not supported.

**Exit:** end-to-end download and offline playback tests pass.

### Phase 6 — Shorts, Music, Live and social surfaces
- [ ] Vertical Shorts playback and gesture navigation.
- [ ] Music browsing and audio/background playback.
- [ ] Live discovery and stream state.
- [ ] Like/save/subscribe actions only when backed by authenticated supported APIs.
- [ ] Comments only if an approved source supports them.

**Exit:** each feature has real data/actions, or is clearly marked unavailable rather than faked.

### Phase 7 — Quality, privacy and release
- [ ] Performance profiling on Infinix Hot 50i-class device.
- [ ] Memory, startup, scrolling, battery and network tests.
- [ ] Accessibility, dark theme, rotation and process-death tests.
- [ ] Dependency/license/security audit and secret scan.
- [ ] Release signing configured by user outside repository.
- [ ] CI debug/release builds and install/upgrade validation.

**Exit:** release candidate passes build, functional, device, privacy and license checks.

## Definition of done

A feature is done only when:
1. It is connected to real data or a real system API.
2. Its primary and failure paths work.
3. It survives navigation and lifecycle changes.
4. It has a test or repeatable device verification.
5. CI compiles the exact commit.
6. The user is told what was actually verified and what remains.

## Risks and honest constraints

- YouTube Data API v3 does not provide unrestricted playback stream URLs or a general-purpose media download endpoint.
- NewTube-style unofficial stream resolution can break when the upstream service changes and may be subject to service terms. Do not present this as guaranteed or official.
- Removing Flow-inserted ads is within Flow's control; removing advertisements served by an external service cannot be promised.
- NewTube and its submodules have separate code/dependency/license obligations. Audit each before copying or shipping.
- The user must supply any OAuth client configuration/secrets through secure configuration, never as committed repository files.

## Audit update — service module compatibility

- NewTube includes `SharedModules` and `MediaServiceCore` by applying their `core_settings.gradle` files from the NewTube root build. These are not simply drop-in Maven dependencies.
- The inspected top-level licenses for both submodules are MIT; their copyright/permission notices must be retained when code is reused. This is not a substitute for auditing their dependencies and any separately licensed integrations.
- The standalone `SharedModules/build.gradle` still declares AGP 3.1.0, and standalone `MediaServiceCore/build.gradle` declares AGP 3.3.1 / Gradle 5.4.1. NewTube's root build supplies a newer root toolchain and shared constants, so importing either submodule as an independent Gradle build into Flow would be the wrong approach.
- `MediaServiceCore` includes `:mediaserviceinterfaces` and `:youtubeapi`; it also expects `SharedModules`. A narrow source-module integration or compatibility port must be prepared and built under Flow's root toolchain.
- Phase 1 now contains a first real local-media path: MediaStore video discovery and Media3 ExoPlayer playback. This is independent of online YouTube service resolution and can be tested without account credentials.
- The current GitHub CI workflow run for the latest player commit has not yet been returned by the workflow-run lookup; therefore the new code is **not yet build-verified**. Physical-device playback is also pending.

### MediaServiceCore dependency audit (deeper inspection)

- `:youtubeapi` depends on `:mediaserviceinterfaces`, `:sharedutils`, Retrofit, Gson, JSONPath, RxJava 3, Cronet API/OkHttp bridge, AndroidX WebKit, NanoJSON, Commons IO and a custom `:j2v8` project.
- NewTube's current mobile configuration pulls `:j2v8` into the YouTube API module because signature / player-data extraction code uses the V8 JavaScript engine at compile time and runtime. This can materially increase native-library size and ABI complexity.
- Flow should not import `:youtubeapi` as a single isolated folder: its module graph expects `:mediaserviceinterfaces`, `:sharedutils`, `:j2v8` and shared version constants. The exact native ABIs, license notices, Gradle compatibility and APK size impact must be checked before enabling it.
- The MIT license files were confirmed at the root of both `SharedModules` and `MediaServiceCore`. Third-party dependency licenses remain a separate required audit.
- The current local Media3 implementation intentionally does not depend on the YouTube resolver. This keeps the first playback milestone independently testable and avoids shipping a half-integrated native resolver.


## Progress update — provider boundary

- Added provider-neutral `FlowVideo`, `VideoPage` and `VideoQuery` models.
- Added `ContentCatalogProvider`, `StreamResolver` and `FlowAccountProvider` contracts.
- Added `VideoCatalogRepository` so UI/application code can access catalogue operations without importing NewTube implementation classes.
- Added `docs/ONLINE_SERVICE_ADAPTER_DESIGN.md` with the adapter integration sequence and limitations.
- NewTube service source inspection confirms the online service manager is backed by a large Java service graph. The current `youtubeapi` module directly depends on `:sharedutils`, `:mediaserviceinterfaces`, Retrofit/Gson/JSONPath, Cronet, RxJava, WebKit, NanoJSON and `:j2v8`. This validates that importing only `youtubeapi` or copying a single service class would not compile.
- The provider-neutral contracts are committed, but no remote provider is wired yet. The CI run for the latest adapter commit is still running; wait for its final result before marking it build-verified.


## Progress update — playback controls and account library

- Added audio-track and subtitle-track selection dialogs to local playback, online watch playback and Shorts playback. Availability depends on tracks actually present in the selected stream; this has not yet been verified on a physical device.
- Exposed the connected account's playlist list in Library > Playlists, with loading, empty, error and retry states. Playlist item playback/navigation remains unfinished.
- Confirmed the existing download implementation includes a WorkManager background queue, progress reporting, cancellation, bounded chunk fetching with retry behavior, 1080p resolver cap, and opening completed files for offline playback. Pause/resume controls, storage checks, integrity verification and deletion/cleanup UI remain unfinished.
- Latest earlier CI run 47406452967 succeeded for commit 22a34b5fb4f79c45e5d36b69b151d853ac3ccfd1. Newer commits for track selection and playlist UI have been pushed; their CI result is not yet available at this update.


## Final completion-pass update

- Download library now exposes Pause, Resume/Retry, Cancel-equivalent pause, Delete, progress, completed-file opening and retry behavior. Resume relies on the existing range downloader and the stream resolver selecting the same format; if a provider changes the signed URL/format, the worker may need to restart or fail safely.
- Completed download deletion validates the target path is inside Flow's app-specific Movies directory before deleting; it also cancels work and prunes finished WorkManager records.
- Audio and subtitle selection dialogs are present on local, online and Shorts players.
- Library exposes device videos, downloads and connected-account playlist listings. Playlist detail playback, history and saved/favorites persistence are not yet implemented.
- Remaining major release blockers: MediaSessionService/background audio controls; persistent watch history and saved videos; playlist item navigation; full channel/creator screens and actions; robust Music/Live source validation; search filters/pagination; storage/integrity tests; physical-device playback and lifecycle tests; dependency/license/security review.
- Build status: the track-selection commit and playlist UI commit have passed CI. CI for the newer download management commits is still running; do not treat the current HEAD as build-verified until the latest run completes.
