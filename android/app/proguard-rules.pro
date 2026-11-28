# Retrofit / Gson
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.picui.app.data.** { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# Gson
-keep class com.google.gson.** { *; }
