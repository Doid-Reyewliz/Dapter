# ===================================================================
# Dapter Production ProGuard / R8 Rules
# ===================================================================

# --- Keep Line Numbers and Attributes for Debugging ---
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,InnerClasses,EnclosingMethod,Signature

# --- AndroidX Core & System Components ---
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider

# --- Room Persistence ---
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class app.dapter.finance.data.local.** { *; }
-keep class app.dapter.finance.data.local.entity.** { *; }
-keepclassmembers class app.dapter.finance.data.local.entity.** { *; }
-keep class app.dapter.finance.data.local.dao.** { *; }
-keepclassmembers class app.dapter.finance.data.local.dao.** { *; }
-keep class * extends androidx.room.migration.Migration { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Database class * { *; }
-dontwarn androidx.room.paging.**

# --- Domain & Data Models (JSON / Backups / State) ---
-keep class app.dapter.finance.domain.model.** { *; }
-keepclassmembers class app.dapter.finance.domain.model.** { *; }

# --- Koin Dependency Injection ---
-keep class org.koin.** { *; }
-dontwarn org.koin.**
-keep class * extends androidx.lifecycle.ViewModel { <init>(...); }
-keep class app.dapter.finance.presentation.viewmodel.** { *; }
-keep class app.dapter.finance.di.** { *; }

# --- AndroidX WorkManager ---
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.Worker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class app.dapter.finance.data.worker.** { *; }
-dontwarn androidx.work.**

# --- Jetpack Compose ---
-keep class androidx.compose.ui.** { *; }
-keep class androidx.compose.runtime.** { *; }
-keep class androidx.compose.material3.** { *; }
-dontwarn androidx.compose.**

# --- Glance AppWidget ---
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class app.dapter.finance.presentation.widget.** { *; }
-dontwarn androidx.glance.**

# --- PDFBox-Android (Offline Statement Parsing) ---
-keep class com.tom_roush.pdfbox.** { *; }
-keep interface com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-keep interface com.tom_roush.fontbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.tom_roush.fontbox.**
-dontwarn org.bouncycastle.**

# --- ZXing Core (Offline QR Scanning) ---
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# --- ML Kit / Offline OCR ---
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class com.google.android.gms.vision.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }
-dontwarn com.google.android.gms.**

# --- Kotlin Coroutines ---
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory { *; }
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler { *; }
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**

# --- Biometric & Cryptography ---
-dontwarn androidx.biometric.**
-dontwarn javax.crypto.**
-dontwarn java.security.**

# --- Coil Image Loader ---
-dontwarn coil.**

# --- LiteRT-LM On-Device AI Runtime & JNI Callbacks ---
-keep class com.google.ai.edge.litertlm.** { *; }
-keep interface com.google.ai.edge.litertlm.** { *; }
-keepclassmembers class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**

# --- Gson (Transitive Dependency of LiteRT-LM) ---
-keep class com.google.gson.** { *; }
-keepclassmembers class com.google.gson.** { *; }
-dontwarn com.google.gson.**
