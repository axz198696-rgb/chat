# Keep Socket.IO & Firebase models safe when enabling R8 minification later
-keep class com.voicepulse.app.data.model.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
