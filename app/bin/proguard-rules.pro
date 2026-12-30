# Glance tells widgets apart by class and stores the class name between updates.
# Without this R8 merges the small and wide widget into one class and they get mixed up.
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { <init>(...); }
