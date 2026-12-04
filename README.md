# Flow

Flow is an independent Android video discovery and playback app. This repository is the new Flow codebase; it does not modify the older `Saadrasool69/Flow` repository.

## Product direction

- Native Android application with a dark, mobile-first interface based on the supplied Flow UI prototype.
- Home feed, subscriptions, music, live content, channel pages, a standard landscape/portrait watch screen, downloads, and library surfaces. There is no Shorts tab; short-form items opened from other feeds use the standard watch screen.
- Playback quality capped at 1080p.
- No third-party advertising SDK or app-inserted advertisements.
- Keep account credentials and OAuth secrets out of source control.
- Treat the user's NewTube repository as a technical reference, not as Flow's app identity or a wholesale code import.

## Important integration boundaries

The supplied HTML is a visual/interaction prototype. Its sample cards, simulated player, toast actions, and local demo state are not production data or working video services. Production screens must be connected to real repositories and playback services.

YouTube Data API access does not itself provide unrestricted video stream URLs or a general video-download API. Playback, sign-in, subscriptions, and offline functionality must be implemented only through permitted and clearly documented integrations. No guarantee is made that unofficial YouTube endpoints will remain stable.

## Build

Open this project in Android Studio with JDK 17 and Android SDK 35 or newer. The GitHub Actions workflow builds the debug APK and publishes it as an artifact.

## Project status

The app includes a Media3 playback path with local-file DASH manifest support, MediaSession background playback, a mini-player, paginated catalogue feeds, channel and playlist detail screens, local watch history and saved videos, authenticated like/subscribe actions, and a WorkManager download library. Android Back now returns from player/detail screens instead of closing the app. Public Home browsing no longer requires account sign-in; subscriptions still do. GitHub Actions verifies compilation, but provider behavior, stream availability and device-specific playback still require physical-device testing. Unofficial stream resolution may change or become unavailable; no unrestricted download or ad-free guarantee is made.
