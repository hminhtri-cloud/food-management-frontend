# DTOs are now top-level classes. Gson needs their original field names in release builds.
-keep class vn.foodmanagement.app.* { <fields>; }
-keep class vn.foodmanagement.app.SessionStore$Data { *; }
-keep class vn.foodmanagement.app.ChatEnvelope$Chat { *; }
-keep class vn.foodmanagement.app.AiScanModel$Draft { *; }
-keepattributes Signature,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault
