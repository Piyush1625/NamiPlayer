# NamiPlayer v5.4.0

<p align="center">
  <strong>Flagship 120Hz Native Android Video, Audiophile Music, SMB/DLNA & TV/Auto Media Player</strong><br/>
  Pure Neutral Obsidian & Pure Black OLED Identity — built natively with Kotlin, Jetpack Compose & Pure Apache-2.0 AndroidX Media3 (ExoPlayer).<br/>
  100% Free • Zero Ads • Zero Tracking • Google Play Store Compliant
</p>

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
