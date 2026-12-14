# Keep Compose & Backdrop shader/effect classes intact during R8 optimization
-keepattributes SourceFile,LineNumberTable
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement

# Keep Jetpack Glance widgets & receivers so R8 never merges/mis-maps distinct widgets
-keep class com.haoan.ahmujw.ui.widget.** { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}
-keep class * extends androidx.glance.state.GlanceStateDefinition { *; }
