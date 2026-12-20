-keepattributes Signature,*Annotation*
-keep class androidx.media3.** { *; }
-keep class com.goldeniptv.player.data.model.** { *; }
-dontwarn org.xmlpull.v1.**

# LibVLC uses JNI callbacks.
-keep class org.videolan.libvlc.** { *; }
