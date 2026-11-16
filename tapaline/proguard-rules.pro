# ProGuard rules for Tapa Line
-keep class com.teba.tapaline.** { *; }
-keepclassmembers class com.teba.tapaline.** { *; }

# Keep R class
-keepclassmembers class **.R$* {
    public static <fields>;
}

# Keep enum values
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}