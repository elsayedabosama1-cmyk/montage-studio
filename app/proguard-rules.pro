-dontobfuscate
-dontoptimize
# MONTAGE STUDIO — keep rules.
#
# Deliberately narrow: Media3, Compose and Lifecycle ship their own consumer rules, and our own code
# has no reflection except the ViewModel the framework builds through the default factory. A narrow
# file keeps R8 fast and the APK small; a broad one (keep all of Media3) would defeat the shrinking.
-keepclassmembers class * extends androidx.lifecycle.ViewModel { <init>(...); }
-keepclassmembers class * extends android.app.Application { <init>(...); }
-keep class studio.montage.app.ui.EditorViewModel { <init>(...); }
-keep class studio.montage.app.MainActivity { *; }
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontwarn org.json.**

