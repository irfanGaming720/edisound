# Keep native methods for JNI Opus Decoder
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep support library models and components
-keep class android.support.v4.** { *; }
-keep interface android.support.v4.** { *; }
-keep class android.support.v7.** { *; }
-keep interface android.support.v7.** { *; }

-dontwarn android.support.**
