# ProGuard / R8 rules for Andalus Ward (Compact Release Build)
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable

# 1. Room Entities, Database, Relations & TypeConverters
-keep class com.andalushospital.warddoctor.data.entity.** { *; }
-keep class com.andalushospital.warddoctor.data.db.** { *; }
-keep class com.andalushospital.warddoctor.data.model.PatientFullChart { *; }

# 2. All Enums persisted in Room / DataStore / AI JSON parsing (keep exact constant names!)
-keep enum com.andalushospital.warddoctor.data.model.** { *; }
-keepclassmembers enum com.andalushospital.warddoctor.data.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# 3. kotlinx.serialization (@Serializable AI extraction models & serializers)
-keep class com.andalushospital.warddoctor.ai.** { *; }
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.andalushospital.warddoctor.**$$serializer { *; }
-keepclassmembers class com.andalushospital.warddoctor.** {
    *** Companion;
}
-keepclasseswithmembers class com.andalushospital.warddoctor.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# 4. ViewModel / AndroidViewModel reflective construction
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(android.app.Application);
}
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# 5. OkHttp / Okio optional platform classes
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn java.lang.invoke.**
