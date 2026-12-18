# MealPlanner R8 / ProGuard Rules

# Preserve generic signatures, annotations, and inner classes for Serialization, Firestore & Reflection
-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, RuntimeInvisibleAnnotations, AnnotationDefault

# Preserve @Keep annotated classes and members
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Domain & Firestore / Local Cache Models
-keep class com.mealplanner.app.domain.model.** { *; }
-keep class com.mealplanner.app.data.local.** { *; }
-keep class com.mealplanner.app.data.firestore.** { *; }
-keep class com.mealplanner.app.data.media.** { *; }

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.mealplanner.app.data.local.**$$serializer { *; }
-keepclassmembers class com.mealplanner.app.data.local.** {
    *** Companion;
}
-keepclasseswithmembers class com.mealplanner.app.data.local.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1>$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}

# Gson (transitive compatibility)
-keep class com.google.gson.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Firebase Auth & Cloud Firestore
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# Android Credential Manager & Google ID
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**

# Jetpack Glance & MealPlanner Widget / WorkManager
-keep class androidx.glance.** { *; }
-keep class com.mealplanner.app.widget.** { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
