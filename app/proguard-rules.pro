# Keep NewPipe Extractor internals that are reached through reflection / nanojson.
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.mozilla.javascript.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn javax.annotation.**
-dontwarn com.google.protobuf.**
