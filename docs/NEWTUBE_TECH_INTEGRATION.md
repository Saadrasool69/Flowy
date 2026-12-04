# Flow — NewTube technology adoption plan

## Objective

Build Flow as an independent Android video application in `Saadrasool69/Flowy`. The NewTube repository is the technical reference. Do not replace Flow's identity or blindly copy the entire NewTube application.

## Reference stack verified in NewTube

- AndroidX Media3 1.10.1 for ExoPlayer playback, DASH, HLS, OkHttp data source and player UI.
- Embedded Cronet transport for media requests, with OkHttp fallback.
- AndroidX lifecycle, activity, RecyclerView and ConstraintLayout.
- Material Components for Android touch UI.
- Glide for image loading.
- NewTube's `MediaServiceCore` and `SharedModules` Git submodules for YouTube API/client, stream resolution, account and shared service logic.
- NewTube's mobile download implementation (`com.newtube.mobile.downloads.StreamFetcher`) as the reference for chunked media downloads and stream-route recovery.

The reference app uses Java/Android Views for its phone UI. Flow currently uses Kotlin + Jetpack Compose. Keep Flow's Compose UI unless a specific NewTube view component is materially better; use Media3 and the required service modules behind stable Kotlin interfaces.

## Integration rules

1. Pin compatible dependency versions and align compile SDK, Gradle and Android Gradle Plugin before importing modules.
2. Inspect the licenses and notices of NewTube, `MediaServiceCore`, `SharedModules`, and every transitive dependency before copying or shipping code.
3. Do not copy private credentials, signing keys, package IDs, app branding, updater, or NewTube-specific settings.
4. Do not claim YouTube playback or downloads work merely because Media3 is present. A real source resolver, request headers/tokens, player integration and device tests are required.
5. Treat YouTube's unofficial stream routes as fragile and subject to service changes and terms. Official YouTube Data API alone does not provide unrestricted playback URLs or a general download API.
6. Keep downloads capped at 1080p when the selected source actually offers that quality; never upscale or claim a quality the source does not contain.
7. Keep third-party advertisements out of Flow's own UI/SDK stack. Do not promise removal of ads served by external video services.

## Delivery milestones

### A. Foundation and dependency integration
- Audit Flow's current Gradle configuration and NewTube's exact dependency/version constants.
- Decide which NewTube modules can be consumed as source modules and which require a narrow port.
- Integrate Media3 playback dependencies and a Cronet/OkHttp transport strategy without adding unnecessary ABIs or native libraries.
- Produce a clean debug build.

### B. Working local-media player
- Implement a real Media3 player screen with play/pause, seek, duration, orientation, audio/subtitle track selection, and lifecycle-safe release.
- Browse device media using Android's media APIs and permission model.
- Verify local playback on an Android device before proceeding.

### C. YouTube data and account
- Integrate the appropriate NewTube/MediaServiceCore service path for feed, search, video metadata, channels and subscriptions.
- Implement sign-in only through a supported, tested flow; persist account state securely.
- Add loading, pagination, empty, offline and recoverable-error states.

### D. Streaming and downloads
- Connect resolved video/audio formats to Media3; enforce the 1080p ceiling.
- Implement download queue, progress, cancellation, storage handling and completed-file playback.
- Verify route refresh/retry behavior and ensure failures are reported honestly.

### E. Flow experience and quality
- Rebuild the supplied Flow prototype as real screens and navigation, not static cards.
- Implement Home, Subscriptions, Music, Live, Shorts, Watch, Channels, Downloads, Library and Profile.
- Test on the target low/mid-range Android device, including memory use, startup, background playback and rotation.

## Acceptance criteria

A feature is not complete because its screen exists or the APK compiles. Each milestone must include a successful build plus a functional test (automated where possible and on-device for playback, sign-in, streaming and downloads). Placeholder/demo content must be clearly identified and must not be presented as live service data.
