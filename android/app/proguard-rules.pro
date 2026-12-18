# Regole per la minimizzazione (R8).

# WorkManager: i worker sono creati per riflessione
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }

# Stack trace leggibili
-keepattributes SourceFile, LineNumberTable
