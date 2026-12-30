# TYPECRAFT / Typewriter Notes ProGuard / R8 rules

# Room database, DAOs, entities, and relation models
-keep class com.typewriter.notes.app.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase {
    <init>(...);
}
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-dontwarn androidx.room.**

# WorkManager workers (reflected via WorkerFactory)
-keep class com.typewriter.notes.app.notifications.PinnedNoteWatchdogWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class androidx.work.** { *; }

# Manifest components: Application, Activity, BroadcastReceivers, Services, FileProvider
-keep class com.typewriter.notes.app.TypecraftApplication { *; }
-keep class com.typewriter.notes.app.MainActivity { *; }
-keep class com.typewriter.notes.app.notifications.BootReceiver { *; }
-keep class com.typewriter.notes.app.notifications.NotificationActionsReceiver { *; }
-keep class com.typewriter.notes.app.notifications.NotificationDismissedReceiver { *; }
-keep class com.typewriter.notes.app.notifications.PinnedNoteForegroundService { *; }
-keep class com.typewriter.notes.app.update.ApkDownloadReceiver { *; }
-keep class androidx.core.content.FileProvider { *; }

# UpdateChecker & BackupSerializer JSON models
-keep class com.typewriter.notes.app.update.** { *; }
-keep class com.typewriter.notes.app.data.repository.BackupSerializer { *; }
-keep class com.typewriter.notes.app.data.repository.BackupPayload { *; }
-keep class com.typewriter.notes.app.data.repository.BackupImportResult { *; }
-keep class com.typewriter.notes.app.engine.editor.RichDocumentData { *; }
-keep class com.typewriter.notes.app.engine.editor.RichInlineSpan { *; }
-keep class com.typewriter.notes.app.engine.editor.RichHeadingSpan { *; }

# Keep notification RemoteViews layout & developer avatar R class references
-keep class com.typewriter.notes.app.R$drawable {
    public static int dev_avatar;
    public static int ic_typewriter_notification;
}
-keep class com.typewriter.notes.app.R$layout {
    public static int notification_pinned_checklist;
    public static int notification_pinned_checklist_collapsed;
}
-keep class com.typewriter.notes.app.R$id {
    public static int notif_check_*;
}

# DataStore Preferences & Protobuf lite
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn androidx.datastore.**

# Kotlin Coroutines & Compose runtime safety
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler
-dontwarn kotlinx.coroutines.**
