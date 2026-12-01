# Jackson (used by the Anthropic SDK) reads Kotlin metadata and generic signatures.
-keep class kotlin.Metadata { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations
-keep class com.anthropic.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**
-keepclassmembers class com.smokelog.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
# Referenced by optional parts of the Anthropic SDK's dependencies; not used on Android.
-dontwarn com.google.auto.value.**
-dontwarn java.lang.reflect.AnnotatedType
-dontwarn java.lang.reflect.AnnotatedParameterizedType
