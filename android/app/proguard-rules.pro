# Regole per la minimizzazione (R8).

# WorkManager: i worker sono creati per riflessione
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }

# Stack trace leggibili
-keepattributes SourceFile, LineNumberTable

# Glance: i callback dei widget vengono creati per riflessione
-keep class * extends androidx.glance.appwidget.action.ActionCallback { <init>(); }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { <init>(); }
