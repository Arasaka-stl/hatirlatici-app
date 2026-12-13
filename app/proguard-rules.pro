# Hatırlatıcı: shrink libraries, keep the app itself exactly as written.
# Widgets (Glance action callbacks), receivers, the alarm service, workers and backup classes are found by
# name or reflection; keeping the whole app package avoids any surprise there. It is small.
-keep class org.hatirlatici.** { *; }
-keepnames class org.hatirlatici.** { *; }

# Readable stack traces; size comes from shrinking, not from renaming.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# kotlinx.serialization (backup file)
-keepclassmembers class * { @kotlinx.serialization.Serializable *; }
-keep,includedescriptorclasses class org.hatirlatici.**$$serializer { *; }
-keepclassmembers class org.hatirlatici.** { *** Companion; }

# Glance instantiates ActionCallback classes by name.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
