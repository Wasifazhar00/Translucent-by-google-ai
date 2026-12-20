# Keep Android system-instantiated components and reflection-free data intact.
-keep class com.example.MainActivity { *; }
-keep class com.example.ToggleActivity { *; }
-keep class com.example.BackdropActivity { *; }
-keep class com.example.ShadeBlurService { *; }
-keep class com.example.BankResumeService { *; }
-keep class com.example.DetectorTile { *; }
-keep class com.example.BootReceiver { *; }
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
