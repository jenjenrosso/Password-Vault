# Add project specific ProGuard rules here.

# Keep SQLCipher
-keep class net.sqlcipher.** { *; }
-keep class net.sqlcipher.database.** { *; }

# Keep Room entities
-keep class com.mskaraoglu.passwordvault.data.database.** { *; }
-keep @androidx.room.Entity class * { *; }

# Keep Hilt
-dontwarn dagger.internal.codegen.**
-keepclassmembers,allowobfuscation class * {
    @dagger.* <fields>;
    @javax.inject.* <fields>;
}

# Keep Kotlin Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.mskaraoglu.passwordvault.**$$serializer { *; }
-keepclassmembers class com.mskaraoglu.passwordvault.** {
    *** Companion;
}
-keepclasseswithmembers class com.mskaraoglu.passwordvault.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# Keep WorkManager
-keep class * extends androidx.work.Worker { *; }
-keep class * extends androidx.work.ListenableWorker { *; }
-keepclassmembers class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep Glance Widget
-keep class androidx.glance.** { *; }

# Keep Biometric classes
-keep class androidx.biometric.** { *; }

# Keep Security classes
-keep class com.mskaraoglu.passwordvault.security.** { *; }
-keep class com.mskaraoglu.passwordvault.autofill.** { *; }
-keep class com.mskaraoglu.passwordvault.backup.** { *; }

# Keep data models for serialization
-keep class com.mskaraoglu.passwordvault.data.model.** { *; }
-keep class com.mskaraoglu.passwordvault.domain.model.** { *; }

# Vico Charts
-keep class com.patrykandpatrick.vico.** { *; }

# General Android rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
