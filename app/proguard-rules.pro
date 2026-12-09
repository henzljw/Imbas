# ML Kit, CameraX, Room and Compose ship their own consumer rules.
# Add app-specific rules here if needed.

# Enum names are saved in settings, the database and navigation routes: keep them exactly
# as written so saved values still match after an app update.
-keepclassmembers enum com.example.qrscanner.** {
    <fields>;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
