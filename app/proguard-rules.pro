-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep class com.vexel.studio.domain.model.** { *; }
-keep class com.vexel.studio.data.model.** { *; }
