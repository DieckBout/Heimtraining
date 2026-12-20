# Die Brücke zur Webseite wird per Namen aus JavaScript aufgerufen
-keepclassmembers class io.github.dieckbout.heimtraining.MainActivity$Bridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface
