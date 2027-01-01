# Keep Doom OS components, custom XML views, widgets, and wallpaper service under R8
-keep class com.jkos.app.widget.** { *; }
-keep class com.jkos.app.wallpaper.** { *; }
-keep class com.jkos.app.ui.LiquidBackdropView {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}
-keep class com.jkos.app.data.** { *; }
-keep class com.jkos.app.theme.** { *; }
