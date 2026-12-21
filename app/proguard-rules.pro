# ===================================================================
# Dapter Production ProGuard / R8 Rules (Size-Optimized)
# ===================================================================

# --- Stack Trace Readability ---
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# --- Strip Verbose Debug Logs in Release ---
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# --- Android Components ---
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider

# --- Room Persistence (relies on Room consumer rules + explicit DB/Migration keeps) ---
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.room.migration.Migration { *; }
-dontwarn androidx.room.paging.**

# --- AndroidX Lifecycle & ViewModels ---
-keep class * extends androidx.lifecycle.ViewModel { <init>(...); }

# --- AndroidX WorkManager ---
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.Worker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-dontwarn androidx.work.**

# --- Glance AppWidget ---
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-dontwarn androidx.glance.**

# --- Koin (uses explicit lambdas; let R8 shrink unused Koin APIs) ---
-dontwarn org.koin.**

# --- Jetpack Compose (AndroidX ships complete consumer rules; do NOT wildcard-keep) ---
-dontwarn androidx.compose.**

# --- PDFBox-Android (text extraction only; allow R8 to strip rendering/forms/signing) ---
-keep class com.tom_roush.pdfbox.android.PDFBoxResourceLoader { *; }
-keep class com.tom_roush.pdfbox.filter.** { *; }
-keep class com.tom_roush.pdfbox.pdmodel.encryption.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.tom_roush.fontbox.**
-dontwarn org.bouncycastle.**

# --- ZXing Core (QRCodeReader uses no reflection; let R8 strip 1D/Aztec/PDF417/Writers) ---
-dontwarn com.google.zxing.**

# --- ML Kit Play Services OCR (ships its own consumer ProGuard rules) ---
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# --- Kotlin Coroutines ---
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory { *; }
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler { *; }
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**

# --- Biometric, Cryptography & Coil ---
-dontwarn androidx.biometric.**
-dontwarn javax.crypto.**
-dontwarn java.security.**
-dontwarn coil.**

# --- LiteRT-LM On-Device AI Runtime & JNI Callbacks ---
-keep class com.google.ai.edge.litertlm.** { *; }
-keep interface com.google.ai.edge.litertlm.** { *; }
-keepclassmembers class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**

# --- Gson (Transitive Dependency of LiteRT-LM; keep runtime adapters only) ---
-keepattributes Signature
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-dontwarn com.google.gson.**
