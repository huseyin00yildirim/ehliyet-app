# kotlinx.serialization: @Serializable sınıflarının serializer'larını koru
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.brusk.ehliyet.**$$serializer { *; }
