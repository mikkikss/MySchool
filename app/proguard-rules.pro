# Keep data models and Retrofit service interfaces for Gson / reflection
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses
-keep class ru.mikkikss.myschool.data.** { *; }
-keep interface ru.mikkikss.myschool.data.** { *; }
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**
