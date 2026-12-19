# Keep kotlinx.serialization serializers used by reflection-free JSON encoding
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class app.orvi.pdfreader.data.** {
    *;
}
