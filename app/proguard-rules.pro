# =========================================================================
# CarMind Release R8 / ProGuard Rules (Size-Optimized & Feature-Safe)
# =========================================================================

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-renamesourcefileattribute CarMind

# App entry points & manifest components
-keep class com.hussain.carmind.CarMindApplication { *; }
-keep class com.hussain.carmind.MainActivity { *; }
-keep class com.hussain.carmind.service.** { *; }
-keep class * extends android.app.Service { *; }
-keep class * extends android.content.BroadcastReceiver { *; }
-keep class androidx.core.content.FileProvider { *; }

# Keep explicitly annotated members; MapLibre AAR consumer proguard.txt handles MapLibre JNI/Gson keeps
-dontwarn org.maplibre.**
-keepclassmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}

# Android SQLite & pure SQLiteOpenHelper database classes
-keep class * extends android.database.sqlite.SQLiteOpenHelper { *; }
-keep class com.hussain.carmind.data.trip.CarMindDatabaseHelper { *; }

# Domain Enums (used via .name / .valueOf in DataStore, SQLite, & manual org.json serializers)
-keepclassmembers enum com.hussain.carmind.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public java.lang.String name();
}

# Explicitly preserve Custom PID schema, OTA release info & theme share models
-keep class com.hussain.carmind.domain.obd.CustomPid* { *; }
-keep class com.hussain.carmind.data.update.AppUpdateReleaseInfo { *; }
-keep class com.hussain.carmind.data.dashboard.ThemeStylePackage { *; }

# Strip verbose debug logging in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Reflection-invoked hidden Bluetooth RFCOMM socket methods & BLE callbacks
-keep class android.bluetooth.BluetoothDevice {
    public android.bluetooth.BluetoothSocket createRfcommSocket(int);
    public android.bluetooth.BluetoothSocket createInsecureRfcommSocket(int);
}
-keepclassmembers class * extends android.bluetooth.BluetoothGattCallback { *; }

# Coroutines & DataStore safety
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn org.json.**
-dontwarn kotlinx.coroutines.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn com.google.zxing.**
