# Flow implementation milestones

## Foundation
- [x] Independent Android application identity and native Compose shell.
- [x] Establish debug APK CI workflow.
- [ ] Verify CI build and install the APK on a physical Android device.

## Product UI
- [ ] Recreate the supplied prototype's real screen structure in native Compose.
- [ ] Add navigation for Home, Subscriptions, Music, Live, Shorts, Watch, Channel, Downloads, and Library.
- [ ] Replace all sample/demo cards with repository-backed UI state.

## Data and account
- [ ] Select and document a permitted YouTube data/account integration.
- [ ] Implement sign-in without embedding client secrets or user credentials in source.
- [ ] Implement subscriptions, history, playlists, search, and channel metadata where the selected API permits.

## Playback and downloads
- [ ] Implement a playback service and quality selector capped at 1080p.
- [ ] Implement playback lifecycle, audio focus, background playback, and supported system media controls.
- [ ] Implement offline downloads only through a lawful, technically supported source and document its limitations.

## Release quality
- [ ] Add unit tests for data and playback state.
- [ ] Add UI smoke tests.
- [ ] Verify install/launch on target Android versions and a physical device.
- [ ] Produce a signed release build only after signing configuration is supplied securely.
