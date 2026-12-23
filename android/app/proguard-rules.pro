# Shri Anveshaka — ProGuard / R8 Rules
# Shriradhakrishnasharnam Informatics (GNU AGPLv3)

# Keep GeckoView native JNI bindings and delegates intact
-keep class org.mozilla.gecko.** { *; }
-keep class org.mozilla.geckoview.** { *; }
-dontwarn org.mozilla.gecko.**
-dontwarn org.mozilla.geckoview.**

# Preserve JSON serialization fields for bookmarks & DevTools messages
-keepclassmembers class in.shriradhakrishnasharnam.anveshaka.model.** { *; }
