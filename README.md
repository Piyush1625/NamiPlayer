# NamiPlayer v5.7.0

<p align="center">
  <strong>Flagship 120Hz Native Android Video, Audiophile Music, SMB/DLNA & TV/Auto Media Player</strong><br/>
  Pure Neutral Obsidian & Pure Black OLED Identity — built natively with Kotlin, Jetpack Compose & Pure Apache-2.0 AndroidX Media3 (ExoPlayer).<br/>
  100% Free • Zero Ads • Zero Tracking • Google Play Store Compliant
</p>

---

## What's New in v5.7.0 (Unified Nami Music Design System Across the Entire App)

### App-Wide Nami Music Design Unification
- **Consistent Music-Style Headers & Underline Tabs**: Unified **Videos**, **Playlists**, **Network**, **Private Vault**, and **Settings** with Nami Music's signature compact header (bold `19sp` title + inline item count + inline search + compact `34dp` icon actions) and slim `NamiUnderlineTabs` (`Folders | Series | Videos | Recent | Favorites`, `Playlists | Favorites | History`, `All | Playback | Audio | App`).
- **Inline Utility Bar & Inset-Hairline Rows**: Brought Nami Music's `Play all | Shuffle | Grid/List | Sort` inline utility strip and crisp high-density list rows (rounded obsidian thumbnail/icon wells, dot-separated metadata with amber quality micro-badges, inset `0.8px` hairline dividers, and circular `30dp` action buttons) to every library, playlist, SMB browser, and Private Vault list.
- **Unified Bottom Navigation Bar**: Removed the abrupt color jump between Music and other tabs and added sleek accent pill indicators on active bottom navigation items.

---

## What's New in v5.6.0 (Restored Top Circular Shortcut Tiles & High-Weight Settings Redesign)

### Fullscreen Player Layout Refinement
- **Restored Top-Left Circular Shortcut Tiles**: Moved the expandable circular quick-shortcut tiles (`ExpandableShortcutBar`) back below the top title bar alongside the compact top-right Cast/Audio/Subtitles/Decoder/Menu controls, keeping the bottom area clean with just the seekbar and the close-together centered transport capsule.
- **Audio Badge Sanitization**: Filtered invalid/undefined language codes (e.g. `und` or symbols) out of `activeAudioBadge`.

### Weighted Settings Page Redesign
- **Flagship Hero Status Card**: Added an elevated header card at the top of Settings with live quick-action tiles for **Theme**, **Decoder**, and **Display Refresh Rate**, plus a dismissible backup status banner.
- **Substantial Grouped Cards & Icon Wells**: Replaced flat borderless rows with elevated rounded Obsidian cards, accented section bars, `38dp` tinted icon wells that illuminate on active toggles, stronger `14.5sp` semibold typography, and crisp value pills with chevrons.

---

## What's New in v5.5.0 (Long-Playback 30+ Min Stability Fix, Auto-Recovery & Ergonomic Bottom Fullscreen HUD)

### Long-Playback (~30+ Min) Stability & Automatic Error Recovery
- **Eliminated 30-Minute Playback Stalls & Memory Pressure**: Added `C.WAKE_MODE_NETWORK` to `ExoPlayer`, capped `DefaultLoadControl` to a bounded 64 MB buffer with 10s back-buffer (`setPrioritizeTimeOverSizeThresholds(false)`), upgraded OkHttp timeouts/keep-alive pings (`20s/30s` + `retryOnConnectionFailure`), and configured 5-retry `DefaultLoadErrorHandlingPolicy`.
- **Smart Mid-Video Auto-Recovery (`PlaybackRecoveryPolicy`)**: Transient IO, timeout, or `AudioTrack` glitches now recover automatically at the exact playback timestamp (in-place re-prepare → clean player rebuild) instead of flashing a red Playback Error screen; decoder fallback to SW applies only to the current video without permanently overwriting the user's Hardware decoder setting.
- **SMB / DSP / AudioFX / Lifecycle Hardening**: Protected active `SmbConnectionPool` shares from 45s idle eviction and added transparent mid-stream SMB reconnect; fixed `NamiDspAudioProcessor` cross-thread delay buffer race and added NaN/denormal filter guards; made `AudioEffectsManager` attach `BassBoost`/`Virtualizer` lazily only when enabled; fixed `RefreshRateMatcher` `TextureView` `Surface` leak, `PlayerView` `onRelease` detachment, `NamiPlayerController.release()` final progress persistence, and volume-swipe auto-unmute.

### Redesigned Ergonomic Fullscreen View Mode
- **Close-Together Bottom Transport Capsule**: Centered all primary controls (`Lock`, `Prev`, `-10s`, `Play/Pause`, `+10s`, `Next`, `Aspect`, `Rotate`, `PiP`) tightly together inside a sleek bottom obsidian glass dock within effortless thumb reach.
- **Compact Bottom Quick-Toggles Strip**: Moved quick controls from the top bar into a tightly spaced bottom toggle bar (`Mute`, `CC` instant toggle, `Subs`, `Audio`, `Speed`, `Night`, `Loop`, `AutoSkip`, `Episodes`, `HW/SW`, `EQ`, `Shuffle`, `Shot`, `BG`, `A–B`, `Sleep`, `Chapters`, `Scenes`, `Tools`) with crisp illuminated ON/OFF indicators.

---

## What's New in v5.4.0 (Scoped Storage Delete/Rename/Vault, Near-EOF Source Error Fix, True Zero-Recomposition 120fps Music & Compact Popups)

### Android 11+ Scoped Storage Delete, Rename & Private Vault
- **Official System Consent Dialog (`MediaStore.createDeleteRequest` / `MediaStore.createWriteRequest`)**: Deleting, renaming, or moving downloaded videos owned by other apps to the Private Vault now automatically triggers Android's native Play-Store-compliant permission prompt instead of failing with *"This file is protected by Android Scoped Storage"*.

### Near-EOF "Source error" Recovery at End of Episodes
- **Graceful Episode Completion**: Downloaded MKV/MP4 episodes with truncated or corrupt trailing bytes in the final 25 seconds (or ≥96% watched) now finish cleanly and advance to the next episode instead of displaying a stuck red *"Playback Error: Source error"* overlay over closing credits.
- **Smarter Decoder Fallback & Actionable Error Banner**: Restricted automatic HW→SW fallback strictly to decoder errors (`4000–4999`) so source/IO errors never stall in retry loops, and upgraded the error banner into a compact card with **Retry**, **Next Episode**, and **Dismiss** actions.

### True Zero-Lag 120fps Music Library Architecture
- **Zero-Recomposition Scroll Overlay**: Isolated `MusicFastScrollOverlay` as a sibling composable from `LazyColumn` so scrolling and thumb fade animations run purely in the graphics/offset layer — **zero recompositions** of `LazyColumn` or track rows while flinging.
- **Synchronous Frame-0 RAM `AlbumArtCache` + Fling Debounce**: Replaced Coil `AsyncImage` inside scrolling track & album rows with a synchronous O(1) `LruCache<String, ImageBitmap>(360)` backed by a persistent 112×112 JPEG disk cache, negative missing-art cache, and 40ms fling debounce — zero coroutine/painter allocation per row.
- **Eliminated Background List Reallocation**: Stopped `listeningStatDao` updates from rebuilding all tracks/albums/artists/folders mid-scroll.

### Compact, Minimal Popups Across the App
- **Unified Sleek Controls**: Replaced bulky Material3 checkboxes, radio buttons, oversized sheets, and tall action tiles across Player Tools, Side Drawer, Queue, Chapters, Cast, A–B Repeat, Video Actions, Music Stats, and Settings with crisp compact rows (`NamiCheckBoxMini`, `NamiRadioDot`, `NamiCompactButton`).

---

## Push v5.4.0 to GitHub from Termux

After downloading `NamiPlayer.zip` into your Android `Download` folder, run in **Termux**:

```bash
LATEST_ZIP=$(ls -t ~/storage/downloads/NamiPlayer*.zip | head -n 1)
rm -rf ~/NamiPlayer && unzip -o "$LATEST_ZIP" -d ~
cd ~/NamiPlayer
chmod +x gradlew
git init -b main
git config user.name "Piyush1625"
git config user.email "Piyush1625@users.noreply.github.com"
git remote add origin https://github.com/Piyush1625/NamiPlayer.git
git add -A
git commit -m "NamiPlayer v5.4.0: Fix Scoped Storage Delete/Rename, Near-EOF Source Error, Zero-Lag 120fps Music & Compact Popups"
git push -u origin main --force
```

Then open **Actions → Build NamiPlayer APK** on GitHub to build and download the APK artifacts automatically.

---

## Building Locally

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease
```

## License

MIT License — see [LICENSE](LICENSE).
