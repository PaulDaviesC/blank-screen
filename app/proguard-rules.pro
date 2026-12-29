# Blank Screen release builds enable R8 minify and resource shrinking.
# Keep serialization, Compose, and Android entry points so release APKs stay functional.

-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod, RuntimeVisibleAnnotations, AnnotationDefault
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlin / coroutines
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.**
-dontwarn kotlinx.coroutines.**

# kotlinx.serialization
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.blankscreen.**$$serializer { *; }
-keepclassmembers class com.blankscreen.** {
    *** Companion;
}
-keepclasseswithmembers class com.blankscreen.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.blankscreen.** { *; }
-keep class com.blankscreen.data.DayOfWeekSerializer { *; }
-keep class com.blankscreen.data.SettingsJson { *; }
-keep class com.blankscreen.data.FocusScheduleDto { *; }

# Android entry points declared in the manifest
-keep class com.blankscreen.BlankScreenApp { *; }
-keep class com.blankscreen.MainActivity { *; }
-keep class com.blankscreen.focus.FocusNotificationActionReceiver { *; }

# Jetpack Compose / Material 3
-keep class androidx.compose.** { *; }
-keep class androidx.compose.runtime.** { *; }
-dontwarn androidx.compose.**

# DataStore
-keep class androidx.datastore.** { *; }
-dontwarn androidx.datastore.**
