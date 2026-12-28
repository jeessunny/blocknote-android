# Keep Room entities & DAOs
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# Keep kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.blocknote.app.data.model.**$$serializer { *; }
-keepclassmembers class com.blocknote.app.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.blocknote.app.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
