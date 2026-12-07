# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Jsoup
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# Keep JS bridge methods (called from WebView JavaScript)
-keepclassmembers class ph.dfaslots.app.** {
    @android.webkit.JavascriptInterface <methods>;
}
