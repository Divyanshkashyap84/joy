# Keep Room entities, DAOs & Firebase models
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-keep class com.aistudio.aihotelos.data.*Entity { *; }
-keep class com.aistudio.aihotelos.data.*Dao { *; }
-keep class com.aistudio.aihotelos.data.AppDatabase_Impl { *; }
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
