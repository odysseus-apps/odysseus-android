# LiteRT (TensorFlow Lite) uses JNI + reflection.
-keep class org.tensorflow.lite.** { *; }
# SQLCipher native bindings.
-keep class net.zetetic.database.** { *; }
# kotlinx.serialization DTOs (storage boundary).
-keepclassmembers class app.odysseus.platform.storage.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }
-keep class app.odysseus.platform.storage.**$$serializer { *; }
# Release builds carry no logs (logs could leak what the user saw).
-assumenosideeffects class android.util.Log { public static *** v(...); public static *** d(...); public static *** i(...); public static *** w(...); public static *** e(...); }
