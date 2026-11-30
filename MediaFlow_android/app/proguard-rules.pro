# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# MediaFlow specific rules
-keep class com.mediaflow.** { *; }
-keep interface com.mediaflow.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class * implements androidx.room.Dao { *; }
-keepclassmembers class * {
    @androidx.room.* *;
}

# Hilt/Dagger
-keep class dagger.** { *; }
-keep class * extends dagger.hilt.android.HiltAndroidApp { *; }

# Kotlin serialization
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.* *;
}

# OkHttp
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**

# Retrofit
-keep class retrofit2.** { *; }
-keep interface retrofit2.** { *; }
-dontwarn retrofit2.**

# Moshi
-keep class com.squareup.moshi.** { *; }
-keep interface com.squareup.moshi.** { *; }
-dontwarn com.squareup.moshi.**

# Coroutines
-keep class kotlinx.coroutines.** { *; }

# WorkManager
-keep class androidx.work.** { *; }

# Media3/ExoPlayer
-keep class androidx.media3.** { *; }

# Coil
-keep class coil3.** { *; }
-keep class io.coil.** { *; }

# DataStore
-keep class androidx.datastore.** { *; }

# Koin
-keep class org.koin.** { *; }