# Keepix AI Handoff Notes

This document is a quick handoff for the next maintainer or AI assistant. It only records information that is safe to keep public, and it excludes signing keys, passwords, private paths, and real media.

## Current Version

- App name: Keepix / 看了么
- Package name: `com.futureape.kanleme`
- Version `2.3.6` with `versionCode` `62`
- Minimum OS: Android 11, `minSdk = 30`
- Target OS: `targetSdk = 36`

## Current Functional State

- Photos, Videos, and Me share a navigation rail on tablets and a bottom bar in narrow windows. Wide windows show filters beside the photo deck and settings categories beside their options.
- Photo cleanup supports year, month, and custom date ranges. The viewer opens from a photo card and returns to it with a transition based on the displayed image dimensions.
- Video cleanup uses staged keep behavior: swiping down confirms keep for the current item and advances, swiping back returns to the previous item for review, and leaving the flow commits remaining staged items as kept.
- The video tool strip is a draggable, single-piece control group with count, undo, sound, favorite, delete, and share actions.
- Trash is split into photo and video views, with preview actions that match the current scenario.
- Settings use a primary menu and secondary pages. Me > Advanced tools includes photo and video explorers and folder shuffle playback.

## Maintenance Priorities

1. Recheck Android 13+ `READ_MEDIA_IMAGES` and `READ_MEDIA_VIDEO` behavior, plus Android 14+ partial media access, on a real device.
2. Check both approval and cancellation of the MediaStore write request when moving media on target devices.
3. Stress-test similar-photo detection on large libraries, especially fingerprint cache reuse, candidate bucket count, background progress, and memory usage.
4. Verify photo and video edge actions, time filter animation, fullscreen and ratio switching, and predictive back on a real device.
5. Before release, confirm that all public docs, release text, and screenshots still match the actual app behavior.

## Must Follow

- Do not introduce accounts, memberships, VIP features, payments, subscriptions, ads, cloud sync, or remote authorization checks.
- Do not upload user photos or videos to a server.
- Permanent deletion of public media must go through Android's system authorization flow.
- Media should go to the in-app trash first, then the user confirms deletion.
- Do not commit `local.properties`, `local-private/`, signing keys, APK or AAB outputs, `app/build/`, or real media.
- If Room entities, DAOs, or the database version changes, update `app/schemas/` too.

## Public Doc Entry Points

- `README.md`: English project overview, feature summary, quick start, and release summary.
- `README.zh-CN.md`: Chinese project overview and Chinese doc links.
- `docs/en/technical_overview.md`: English technical overview, product scope, and boundaries.
- `docs/technical_overview.md`: Chinese technical overview.
- `docs/en/build.md`: English build guide.
- `docs/build.md`: Chinese build guide.
- `docs/en/release_notes.md`: English release draft.
- `docs/release_notes.md`: Chinese release draft.
- `docs/en/privacy.md`: English privacy notes.
- `docs/privacy.md`: Chinese privacy notes.

## Build and Release

Common verification commands:

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
.\gradlew.bat :app:assembleRelease --console=plain
```

See the [build guide](build.md) for output locations and signing, and the [2.3.4 validation record](../发布候选验证记录_2026-08-14.md) for the August 2026 signing and acceptance results.
