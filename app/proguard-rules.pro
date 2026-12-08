# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.awracyber.play.data.remote.youtube.dto.**$$serializer { *; }
-keepclassmembers class com.awracyber.play.data.remote.youtube.dto.** {
    *** Companion;
}
-keepclasseswithmembers class com.awracyber.play.data.remote.youtube.dto.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Jsoup
-keeppackagenames org.jsoup.nodes

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Media3
-keep class androidx.media3.** { *; }

# NewPipeExtractor
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**

# R8 missing desktop-JDK classes referenced by Rhino (NewPipeExtractor) & youtubedl-android
-dontwarn org.mozilla.javascript.**
-dontwarn java.beans.**
-dontwarn javax.script.**
-dontwarn jdk.dynalink.**
-dontwarn org.schabi.newpipe.**
-dontwarn com.yausername.**
-keep class com.yausername.** { *; }

# Prevent R8 from breaking Apache Commons Compress ZipExtraField used by YoutubeDL.init()
-keep class org.apache.commons.compress.** { *; }
-dontwarn org.apache.commons.compress.**
