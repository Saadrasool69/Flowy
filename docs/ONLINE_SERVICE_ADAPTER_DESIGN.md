# Flow online service adapter design

## Purpose

Flow must not couple Compose screens or its player directly to NewTube implementation
classes. This adapter boundary allows the online catalogue, account and stream resolver
to be audited and integrated independently.

## Boundaries added

- `FlowVideo` and `VideoPage`: provider-neutral metadata and pagination.
- `ContentCatalogProvider`: home, search, channel, related, Shorts and live catalogue.
- `StreamResolver`: converts a selected catalogue item into a time-limited playable source.
- `FlowAccountProvider`: sign-in, account state, subscriptions, playlists and subscribe actions.
- `VideoCatalogRepository`: application-facing access; fails clearly when no provider is configured.

## Integration sequence

1. Keep local MediaStore browsing and Media3 playback independent.
2. Port only the minimum NewTube service interfaces and their required shared utilities.
3. Audit the complete dependency graph, J2V8 native ABIs, notices and APK size before adding
   the YouTube resolver. Do not import NewTube's root application or legacy Gradle build.
4. Implement a catalogue adapter and map provider results into `FlowVideo`.
5. Implement a stream resolver adapter and pass resolved sources to Media3.
6. Add authenticated account operations only after OAuth client type, scopes, token storage
   and account lifecycle are verified.
7. Add downloads only after source authorization, format selection, expiry and storage
   behavior are tested.

## Important limitations

- YouTube Data API v3 is a metadata/account API; it does not supply unrestricted playback
  stream URLs or a general-purpose video download endpoint.
- A third-party/unofficial resolver can break when upstream behavior changes and may be
  restricted by service terms. It must be isolated, replaceable and clearly documented.
- Do not claim online playback, account actions or downloads are implemented until a real
  provider is connected and end-to-end tests pass.
- Never commit OAuth secrets, API keys, refresh tokens or signing material.

## Current status

The provider-neutral contracts are in place. No online provider is wired yet. Local device
video playback remains the only verified playback path; the latest local-player commit passed
GitHub Actions, but physical-device validation remains outstanding.


## Service-core integration progress

- Pinned `SharedModules` at `252138054d130b19de9826e45592cfb893f44f86`.
- Pinned `MediaServiceCore` at `52fecea0b697987739813cc747148671bed3f49e`.
- CI checkout now initializes submodules recursively.
- Gradle settings now include the upstream `:sharedutils`, `:j2v8`, `:mediaserviceinterfaces` and `:youtubeapi` project graph.
- The app now declares the upstream `:youtubeapi` module as a dependency.
- Added `NewTubeRuntime` to initialize NewTube's required `GlobalPreferences` before creating its service manager.
- Added `NewTubeCatalogProvider` to map real home, search, channel, Shorts and live catalogue responses into Flow models.
- Added `NewTubeStreamResolver` for directly playable HLS, DASH and URL formats. SABR-only formats are explicitly rejected until the dedicated NewTube SABR Media3 data source is ported.
- NewTube's content catalogue currently requires an authenticated account; Flow must show the device-code sign-in flow before requesting these endpoints.
- Related-video retrieval and complete SABR playback remain unimplemented. The new source integration must pass CI before any runtime claim is made.
