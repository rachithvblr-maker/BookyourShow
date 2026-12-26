# Compose ships its own consumer rules; keep the shader holder and view model intact.
-keep class com.doomsday.launcher.ui.RimShader { *; }
-keep class com.doomsday.launcher.LauncherViewModel { <init>(android.app.Application); }
-dontwarn androidx.compose.**
