########################################
# AdMob (Google Mobile Ads)
########################################
-keep public class com.google.android.gms.ads.** { *; }
-keep class com.google.ads.mediation.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn com.google.android.gms.**

########################################
# Facebook Audience Network (FAN)
########################################
-keep class com.facebook.ads.** { *; }
-keep interface com.facebook.ads.** { *; }
-keepclassmembers class com.facebook.ads.** { *; }
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-dontwarn com.facebook.ads.**

########################################
# Firebase (Analytics, Messaging, Firestore)
########################################
-keep class com.google.firebase.** { *; }
-keepclassmembers class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.firebase.messaging.**
-dontwarn com.google.firebase.iid.**

########################################
# Jetpack Compose
########################################
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

########################################
# Kotlin Coroutines
########################################
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**
