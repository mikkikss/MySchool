# Keep data models, Retrofit interfaces, and ONNX Runtime JNI bindings
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses
-keep class ru.mikkikss.myschool.data.** { *; }
-keep interface ru.mikkikss.myschool.data.** { *; }
-keep class ai.onnxruntime.** { *; }
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn ai.onnxruntime.**
