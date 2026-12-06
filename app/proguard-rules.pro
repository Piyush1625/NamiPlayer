# Keep Media3 / ExoPlayer & Jellyfin FFmpeg Audio Decoder classes
-keep class androidx.media3.** { *; }
-keep class org.jellyfin.media3.** { *; }
-dontwarn androidx.media3.**
-dontwarn org.jellyfin.media3.**

# Keep Room entities & generated classes
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Keep OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# Keep SMBJ / BouncyCastle / MBassador / SLF4J for SMBv2/v3 LAN browsing & streaming
-keep class com.hierynomus.** { *; }
-keep class net.engio.** { *; }
-dontwarn com.hierynomus.**
-dontwarn org.bouncycastle.**
-dontwarn org.slf4j.**
-dontwarn net.engio.**
-dontwarn javax.naming.**
-dontwarn javax.security.**
-dontwarn java.lang.management.**

# Keep Jetpack Glance Widget receivers & actions
-keep class com.namiplayer.app.widget.** { *; }
-dontwarn androidx.glance.**
