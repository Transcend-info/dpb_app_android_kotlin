# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

-keep class jcifs.** { *; }
-dontwarn jcifs.**

-keep class com.bumptech.glide.** { *; }
-dontwarn com.bumptech.glide.**

-keep class org.videolan.** { *; }
-dontwarn org.videolan.**

-keep class wseemann.media.** { *; }
-dontwarn wseemann.media.**

-keep class com.squareup.okhttp.** { *; }
-dontwarn com.squareup.okhttp.**

-keep class com.transcend.bcr.settings.config.** { *; }

-keepclassmembers class * extends com.transcend.bcr.settings.config.BaseConfig {
 public <init>(android.content.Context);
}
