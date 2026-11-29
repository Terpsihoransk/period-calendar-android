# Keep serializable models used for backup/import.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.periodcal.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.periodcal.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
