# Debug builds are not minified; these rules apply only if a release build
# later enables minification.

# Room
-keep class androidx.room.** { *; }
-dontwarn androidx.room.paging.**
