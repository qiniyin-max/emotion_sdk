# AffectSDK ProGuard规则
# 保持公共API
-keep public class com.affect.sdk.** {
    public *;
}

# 保持数据类
-keepclassmembers class com.affect.sdk.contracts.** {
    <fields>;
    public <init>(...);
}

# 保持枚举
-keepclassmembers enum com.affect.sdk.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Moshi
-keep @com.squareup.moshi.JsonClass class *
-keepclassmembers @com.squareup.moshi.JsonClass class * {
    <init>(...);
    <fields>;
}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**