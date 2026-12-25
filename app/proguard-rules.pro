# Preserve readable stack traces while keeping R8 shrinking and optimization enabled.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Android components declared in manifest / referenced by system.
-keep public class elfy.tipsy.muse.MainActivity { *; }
-keep public class elfy.tipsy.muse.TipsyMuseApp { *; }
-keep public class elfy.tipsy.muse.rotation.AlarmReceiver { *; }
-keep public class elfy.tipsy.muse.rotation.BootReceiver { *; }
-keep public class elfy.tipsy.muse.rotation.RotationJobService { *; }
-keep public class elfy.tipsy.muse.rotation.ScreenEventService { *; }
-keep public class elfy.tipsy.muse.ui.LauncherIconRotator { *; }

# Keep kotlinx.serialization models and generated serializers.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class elfy.tipsy.muse.model.** {
    *** Companion;
}
-keepclasseswithmembers class elfy.tipsy.muse.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class elfy.tipsy.muse.model.**$$serializer { *; }
-keepclassmembers class elfy.tipsy.muse.model.** {
    <fields>;
}

# Keep native methods if any transitive dependency declares JNI hooks.
-keepclasseswithmembers class * {
    native <methods>;
}

# Silence harmless optional compile-only warnings from Kotlin / Compose / Coroutines.
-dontwarn org.jetbrains.annotations.**
-dontwarn javax.annotation.**
-dontwarn kotlinx.coroutines.**
