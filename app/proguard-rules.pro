# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sahl.renew.**$$serializer { *; }
-keepclassmembers class com.sahl.renew.** {
    *** Companion;
}
-keepclasseswithmembers class com.sahl.renew.** {
    kotlinx.serialization.KSerializer serializer(...);
}
