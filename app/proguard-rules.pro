-keep class org.mozilla.gecko.** { *; }
-keep class org.mozilla.geckoview.** { *; }
-keep class org.rufox.next.core.model.** { *; }
-dontwarn org.mozilla.gecko.**
-dontwarn org.mozilla.geckoview.**
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class **$$serializer {
    public static final ** INSTANCE;
}
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
