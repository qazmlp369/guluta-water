# 咕噜獭 ClearWater R8 极致优化与安全混淆规则

# 保留 Room 数据库实体、DAO 及实现类
-keep class com.xp.drink_anytime.data.local.** { *; }

# 保留枚举静态方法（values / valueOf）防止反序列化异常
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# 保留广播接收器、可插拔扩展、FileProvider 与 Activity 入口
-keep class com.xp.drink_anytime.MainActivity { *; }
-keep class com.xp.drink_anytime.ClearWaterApp { *; }
-keep class com.xp.drink_anytime.ops.** { *; }
-keep class com.xp.drink_anytime.reminder.** { *; }
-keep class com.xp.drink_anytime.widget.** { *; }
-keep class com.xp.drink_anytime.data.remote.** { *; }
-keep class androidx.core.content.FileProvider { *; }

# 保留行号便于排查极少数崩溃栈
-keepattributes SourceFile,LineNumberTable
