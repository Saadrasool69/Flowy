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
- [x] Replace the static demo shell with native navigation and real screen state for the implemented sections.
- [x] Add Media3 and implement local video discovery.
- [x] Implement a real watch/player screen with controls and lifecycle handling.
- [x] Add local video discovery plus online search and paginated feed loading.
- [x] Add runtime media permission request and basic empty/error states.
- [x] Verify debug build in GitHub Actions (latest local-player commit succeeded; physical-device playback remains pending).

**Exit:** app lists actual device videos and plays a selected file; no fake content.

### Phase 2 — Flow UI parity
- [x] Implement native home/feed, category tabs, watch, channel, library and mini-player foundations.
- [ ] Complete visual parity: Shorts grid, richer channel/profile surfaces and final responsive polish.
- [x] Use real video models for feeds, watch, channel and library navigation; no hard-coded sample online cards.
- [ ] Add thumbnail loading, skeleton/loading/error states and responsive layouts.
- [ ] Validate visual parity against the supplied demo.

**Exit:** every visible navigation item opens a meaningful implemented screen.

### Phase 3 — Online catalogue and account
- [ ] Integrate a supported service/resolver behind repository interfaces.
- [x] Implement search, watch metadata, channel pages, feeds and pagination (provider/device verification pending).
- [ ] Implement account sign-in and secure token storage.
- [x] Add account adapter for subscriptions and playlists; expose playlist listing in Library (live account verification pending).
- [x] Add loading, empty, retry and unavailable-content states; broader rate-limit and upstream-change testing remains.

**Exit:** real online results and authorized account data are visible and refresh correctly.

### Phase 4 — Streaming player
- [ ] Resolve real source formats and attach them to Media3.
- [x] Add audio/subtitle track selection dialogs (stream/device verification pending).
- [x] Add MediaSessionService-backed background playback and a mini-player bar; orientation/fullscreen and PiP remain.
- [x] Add MediaSession notification, lock-screen and headset/Bluetooth control integration (physical-device verification pending).
- [ ] Test network changes, stream expiry, retries and lifecycle transitions.

**Exit:** real online videos play reliably on target hardware.

### Phase 5 — Downloads
- [ ] Integrate supported stream fetching and storage handling.
- [ ] Add quality selection up to 1080p only when available.
- [x] Add background download queue, progress, cancellation, retry-on-network-failure and offline-file opening.
- [x] Add pause/resume controls using WorkManager cancellation and resumable partial files when the same source format remains available.
- [x] Add completed/failed/cancelled download deletion with app-private path validation.
- [x] Add storage-space preflight and expected-length/non-empty file checks; full hash-based integrity verification remains.
- [ ] Verify downloaded media can be played offline on the target phone.
- [ ] Document provider restrictions; do not promise downloads where not supported.

**Exit:** end-to-end download and offline playback tests pass.

### Phase 6 — Shorts, Music, Live and social surfaces
- [x] Add vertical Shorts playback and swipe gesture navigation (source availability/device verification pending).
- [x] Add Music catalogue browsing and background-capable MediaSession playback; dedicated audio-only mode and device verification remain.
- [x] Add Live catalogue discovery and playback routing (live stream availability varies by provider).
- [x] Add local saved videos and authenticated like/subscribe/unsubscribe actions where NewTube exposes supported account operations.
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
- Exposed connected playlists in Library > Playlists and added playlist detail loading with video playback navigation.
- Download implementation includes WorkManager queue, progress, pause/resume using partial range files, retry, 1080p cap, storage preflight, expected-length checks, completed-file playback and safe deletion of completed/partial files.
- Latest earlier CI run 47406452967 succeeded for commit 22a34b5fb4f79c45e5d36b69b151d853ac3ccfd1. Newer commits for track selection and playlist UI have been pushed; their CI result is not yet available at this update.


## Final completion-pass update

- Download library now exposes Pause, Resume/Retry, Cancel-equivalent pause, Delete, progress, completed-file opening and retry behavior. Resume relies on the existing range downloader and the stream resolver selecting the same format; if a provider changes the signed URL/format, the worker may need to restart or fail safely.
- Completed download deletion validates the target path is inside Flow's app-specific Movies directory before deleting; it also cancels work and prunes finished WorkManager records.
- Audio and subtitle selection dialogs are present on local, online and Shorts players.
- Library exposes device videos, downloads and connected-account playlist listings. Playlist detail playback, history and saved/favorites persistence are not yet implemented.
- Remaining major release blockers: physical-device playback and MediaSession notification verification; orientation/fullscreen/PiP; richer channel/profile screens; playlist pagination and management; search filters/suggestions; audio-only Music mode; comments (no supported endpoint integrated); robust Music/Live source validation; hash-based download integrity; dependency/license/security review and target-device performance profiling.
- Implemented in code since the previous update: persistent on-device watch history and saved videos; playlist detail pages; channel pages; paginated feed/search loading; MediaSessionService-backed background playback and mini-player; authenticated like/unlike and subscribe/unsubscribe actions; download storage preflight, file checks and partial-file cleanup.
- CI: commits 05b02d4 and d7b714f have passed GitHub Actions, confirming the MediaSession and download metadata/storage changes compile. Later playlist, pagination, channel and mini-player commits have individual successful CI runs where noted in Actions; the latest HEAD still needs its own completed run before it is called build-verified.
- Physical-device playback, account operations, background notification behavior, and offline download tests remain unverified until installed and exercised on the Infinix Hot 50i.
