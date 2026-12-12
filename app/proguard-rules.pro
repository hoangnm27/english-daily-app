# R8 rules for BiKid's English release builds.
# Libraries with consumer rules (Compose, Room, Glance, kotlinx.serialization, WorkManager) need nothing here.

# MediaPipe LLM inference is called from native code through JNI and reads protobuf messages by
# reflection, so its classes and the protobuf runtime must keep their names.
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**

# ML Kit GenAI (Gemini Nano through AICore) talks to a system service over AIDL.
-keep class com.google.mlkit.genai.** { *; }
-dontwarn com.google.mlkit.genai.**

# Content and backup classes are @Serializable. The plugin generates their serializers and the library
# ships rules for them; keeping the package's serializer companions is a cheap safety net for JSON assets.
-keepclassmembers class com.hoangnm27.englishdaily.data.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep line numbers so the local crash log stays readable; hide the original file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ONNX Runtime calls back into its Java classes from native code.
-keep class ai.onnxruntime.** { *; }
