# Keep kotlinx.serialization serializers used by reflection-free JSON encoding
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class app.orvi.pdfreader.data.** {
    *;
}

# PDFBox-Android & BouncyCastle rules for R8
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-dontwarn com.tom_roush.**
-dontwarn org.bouncycastle.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn javax.xml.**
-dontwarn org.w3c.**
-dontwarn org.xml.**
