# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Keep Firestore @Keep/@IgnoreExtraProperties models and generic signatures
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers class com.example.data.model.** {
    *;
}
