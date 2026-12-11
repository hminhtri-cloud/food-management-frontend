# DTOs are now top-level classes. Gson needs their original field names in release builds.
-keep class vn.foodmanagement.app.* { <fields>; }
-keep class vn.foodmanagement.app.SessionStore$Data { *; }
-keepattributes Signature,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault
