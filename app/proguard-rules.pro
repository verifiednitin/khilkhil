# Keep Room database & entity classes
-keep class com.nitinindore99.khilkhil.data.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.**

# Keep LiteRT / TensorFlow Lite native methods
-keepclassmembers class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**
