

# --- THE FINALS Tracker ---
# Pont WebView -> Kotlin : les méthodes @JavascriptInterface sont appelées par nom depuis le JS
# (window.Android.processJSON), R8 ne doit ni les supprimer ni les renommer.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.example.finalsranktracker.DavG25WebInterface { *; }
