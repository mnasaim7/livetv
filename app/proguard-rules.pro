# VLC uses JNI callbacks into these classes - keep everything
-keep class org.videolan.** { *; }
-dontwarn org.videolan.**

# Keep line numbers for crash reports
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# Optional dependencies referenced by libraries
-dontwarn javax.annotation.**
-dontwarn org.jetbrains.annotations.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-ignorewarnings
