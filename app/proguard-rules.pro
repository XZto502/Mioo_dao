# ── General ──
-keepattributes Signature,Exceptions,*Annotation*,InnerClasses,EnclosingMethod

# ── Moshi (KSP codegen) ──
# KSP Moshi codegen generates <Model>JsonAdapter classes and looks them up by name.
-keep @com.squareup.moshi.JsonClass class *
-keepclassmembers class * extends com.squareup.moshi.JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
}

# ── Hilt / Dagger ──
-keep class dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }
-dontwarn dagger.hilt.internal.**

# ── Retrofit ──
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}
# R8 full mode erases Continuation<T> to a raw Continuation. Retrofit casts that
# parameter to ParameterizedType while parsing a suspend method, which crashes
# the first call whose signature was stripped (thread detail).
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# ── OkHttp / Okio ──
-dontwarn okhttp3.internal.platform.**
-dontwarn okio.**

# ── Coil ──
-dontwarn coil.annotation.**
-dontwarn coil.decode.**
# 图片缓存上限会通过 RealDiskCache 的 cache 字段调用 DiskLruCache.close 来裁剪。
# 混淆后字段名必须还叫 cache，否则关不掉旧缓存，会同时打开两份目录。
-keepclassmembers class coil.disk.RealDiskCache {
    coil.disk.DiskLruCache cache;
}
-keepclassmembers class coil.disk.DiskLruCache {
    public void close();
}

# ── Release Retrofit interfaces and custom Moshi adapters ──
-keep interface com.mioo.dao.data.api.** { *; }
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}

# ── Coroutines ──
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# ── ZXing ──
-dontwarn com.journeyapps.barcodescanner.**

# ── WebView JavascriptInterface ──
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# ── Compose (minimal — Compose doesn't use reflection) ──
-dontwarn androidx.compose.**
