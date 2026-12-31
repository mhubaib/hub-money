# Preserve line numbers for readable crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Required for kotlinx.serialization & Firestore/Navigation annotations
-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keep class <1>$$serializer { *; }

# Keep Hub Money DTOs, domain models, and type-safe navigation routes
-keep class com.hubmoney.app.data.dto.** { *; }
-keep class com.hubmoney.app.domain.model.** { *; }
-keep class com.hubmoney.app.core.navigation.** { *; }

# Keep BroadcastReceiver for daily reminders
-keep class com.hubmoney.app.data.repository.DailyReminderReceiver { *; }
-keep class com.hubmoney.app.data.repository.DailyReminderBootReceiver { *; }

# Firebase & GitLive KMP Firebase SDK
-keep class dev.gitlive.firebase.** { *; }
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# AndroidX Credential Manager (Google Sign-In via KMPAuth)
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.mmk.kmpauth.** { *; }
-keep class com.mmk.kmpnotifier.** { *; }

# FileKit & Koin
-keep class io.github.vinceglb.filekit.** { *; }
-keep class org.koin.** { *; }

# Suppress harmless warnings from optional multiplatform/JVM references
-dontwarn java.lang.instrument.**
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
