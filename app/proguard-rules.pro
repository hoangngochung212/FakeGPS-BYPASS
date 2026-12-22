-keepattributes *Annotation*
-keep,allowobfuscation,allowshrinking class kotlinx.serialization.internal.PluginHelperInterfacesKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keep @kotlinx.serialization.Serializable class com.mytool.fakegpsoffice.data.** { *; }
