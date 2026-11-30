-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Kotlinx Serialization
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.focuslock.fl.**$$serializer { *; }
-keepclassmembers class com.focuslock.fl.** {
    *** Companion;
}
-keepclasseswithmembers class com.focuslock.fl.** {
    kotlinx.serialization.KSerializer serializer(...);
}
