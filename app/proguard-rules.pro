# Preserve TDLib JNI & generated DTO classes for release builds
-keep class dev.g000sha256.tdl.** { *; }
-keepclassmembers class dev.g000sha256.tdl.** { *; }
-keep class org.drinkless.tdlib.** { *; }
-keepclassmembers class org.drinkless.tdlib.** { *; }
-dontwarn dev.g000sha256.tdl.**
-dontwarn org.drinkless.tdlib.**
