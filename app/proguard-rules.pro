# Zar Launcher R8 / ProGuard optimization and keep rules

# Keep Room entities, DAOs, and generated database implementation
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Keep Moshi @JsonClass models and KSP-generated adapters for JSON backup Export/Import
-keep class com.example.data.**JsonAdapter { *; }
-keep @com.squareup.moshi.JsonClass class * { *; }
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}

# Keep Kotlin Metadata & Coroutines intrinsics safe under aggressive R8 optimization
-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations

# Strip verbose/debug logs in release builds for lower CPU and battery overhead
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
