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
