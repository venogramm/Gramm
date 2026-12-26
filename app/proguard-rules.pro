# Gramm Release R8 / ProGuard Rules

# Preserve annotations, generics, and Kotlin metadata
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod

# Preserve kotlinx.serialization models used for local JSON backup/export
-keep,includedescriptorclasses class com.gramm.app.data.export.** { *; }
-keep,includedescriptorclasses class com.gramm.app.data.remote.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-dontwarn kotlinx.serialization.**

# Preserve Room entities, DAOs, and TypeConverters
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *
-keepclassmembers class * {
    @androidx.room.TypeConverter <methods>;
}

# Preserve enum values used in Room TypeConverters and serialization
-keepclassmembers enum com.gramm.app.domain.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**

# CameraX & ML Kit Barcode Scanning
-keep class androidx.camera.** { *; }
-keep class com.google.mlkit.vision.barcode.** { *; }
-dontwarn com.google.mlkit.**
