# --- kotlinx.serialization ---
# @Serializable sınıflarının ve üretilen serializer'ların R8 tarafından
# silinmesini/yeniden adlandırılmasını engeller (yoksa release'de JSON bozulur).
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.brusk.ehliyet.**$$serializer { *; }
-keep @kotlinx.serialization.Serializable class com.brusk.ehliyet.** { *; }
-keepclassmembers class com.brusk.ehliyet.** {
    *** Companion;
}

# --- Room ---
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# --- Hata ayıklama için kaynak/satır bilgisi ---
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
