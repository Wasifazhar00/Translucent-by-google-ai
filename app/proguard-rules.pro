# Keep Android system-instantiated components and reflection-free data intact.
-keep class com.example.MainActivity { *; }
-keep class com.example.BackdropActivity { *; }
-keep class com.example.BlurSheetTile { *; }
-keep class com.example.BlurSheetWidget { *; }
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
