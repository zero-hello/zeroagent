package me.rerere.zeroagent.ui.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

object ZeroIcons {
    private fun glyph(name: String, lines: String, dots: String = "", mirror: Boolean = false) = lazy {
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror).apply {
            if ('Z' in lines || 'z' in lines) addPath(
                pathData = PathParser().parsePathString(lines).toNodes(),
                fill = SolidColor(Color.Black),
                fillAlpha = .24f,
            )
            addPath(
                pathData = PathParser().parsePathString(lines).toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            if (dots.isNotEmpty()) addPath(
                pathData = PathParser().parsePathString(dots).toNodes(),
                fill = SolidColor(Color.Black),
            )
        }.build()
    }

    val Back by glyph("Back", "M14 5.5L7.5 12 14 18.5", mirror = true)
    val Next by glyph("Next", "M10 5.5L16.5 12 10 18.5", mirror = true)
    val Down by glyph("Down", "M5.5 9L12 15.5 18.5 9")
    val Up by glyph("Up", "M5.5 15L12 8.5 18.5 15")
    val Close by glyph("Close", "M6 6L18 18M18 6L6 18")
    val Add by glyph("Add", "M12 4V20M4 12H20")
    val Check by glyph("Check", "M4.5 12L9.5 17 19.5 7")
    val Search by glyph("Search", "M16.5 10.5A6 6 0 1 1 4.5 10.5 6 6 0 1 1 16.5 10.5ZM15 15L20 20")
    val Sun by glyph("Sun", "M16.5 12A4.5 4.5 0 1 1 7.5 12 4.5 4.5 0 1 1 16.5 12Z",
        "M12 2.5a.9 .9 0 1 0 0 1.8 .9 .9 0 1 0 0-1.8M12 19.7a.9 .9 0 1 0 0 1.8 .9 .9 0 1 0 0-1.8M2.5 12a.9 .9 0 1 0 1.8 0 .9 .9 0 1 0-1.8 0M19.7 12a.9 .9 0 1 0 1.8 0 .9 .9 0 1 0-1.8 0M5.28 5.92a.9 .9 0 1 0 1.8 0 .9 .9 0 1 0-1.8 0M17 5.92a.9 .9 0 1 0 1.8 0 .9 .9 0 1 0-1.8 0M5.28 18.08a.9 .9 0 1 0 1.8 0 .9 .9 0 1 0-1.8 0M17 18.08a.9 .9 0 1 0 1.8 0 .9 .9 0 1 0-1.8 0")
    val Moon by glyph("Moon", "M19.9 15A8.1 8.1 0 0 1 9 4.1 8.3 8.3 0 1 0 19.9 15Z")
    val Eye by glyph("Eye", "M2.5 12C7 4.2 17 4.2 21.5 12 17 19.8 7 19.8 2.5 12ZM15 12A3 3 0 1 1 9 12 3 3 0 1 1 15 12Z")
    val EyeOff by glyph("EyeOff", "M3.5 3.5L20.5 20.5M9.7 6.5C14 5.6 18.5 7.7 21.5 12a14 14 0 0 1-3.4 3.8M14.3 17.5C10 18.4 5.5 16.3 2.5 12A15 15 0 0 1 6 8.2")
    val Pointer by glyph("Pointer", "M6.5 4.6A4 4 0 0 0 4.5 10M8.8 2.8A7 7 0 0 0 2.6 11M8 8l3 12 2.8-4.5L19 14Z")
    val Bell by glyph("Bell", "M5 10a7 7 0 0 1 14 0c0 4 1 5 1.8 6.3.4.6 0 1.2-.7 1.2H3.9c-.7 0-1.1-.6-.7-1.2C4 15 5 14 5 10ZM9.8 20a2.5 2.5 0 0 0 4.4 0")
    val Chat by glyph("Chat", "M20.5 11.5a8.5 7.5 0 0 1-8.5 7.5c-1.2 0-2.5-.2-3.5-.6L4 20l.9-4A7 7 0 0 1 3.5 11.5 8.5 7.5 0 0 1 12 4a8.5 7.5 0 0 1 8.5 7.5Z")
    val User by glyph("User", "M15.5 7.5a3.5 3.5 0 1 1-7 0 3.5 3.5 0 1 1 7 0ZM4 20v-1.2C4 16 7 14 12 14s8 2 8 4.8V20")
    val Brain by glyph("Brain", "M12 5c-1.8-3-6-1.6-6 1.6C2 7.6 2 13 5.3 14.3 4.5 18 8.8 21.7 12 18.8c3.2 2.9 7.5-.8 6.7-4.5C22 13 22 7.6 18 6.6 18 3.4 13.8 2 12 5Zm0 0v13.8M6 6.6c0 2 1 3 2.5 3.4M18 6.6c0 2-1 3-2.5 3.4M5.3 14.3l2.3-.6m11.1.6-2.3-.6")
    val Chip by glyph("Chip", "M7 5h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2Zm2 4h6v6H9ZM8 2.5V5m4-2.5V5m4-2.5V5M8 19v2.5m4-2.5v2.5m4-2.5v2.5M2.5 8H5m-2.5 4H5m-2.5 4H5m14-8h2.5M19 12h2.5M19 16h2.5")
    val Puzzle by glyph("Puzzle", "M4 7a2 2 0 0 1 2-2h4V4a2 2 0 1 1 4 0v1h4a2 2 0 0 1 2 2v3h-1a2 2 0 1 0 0 4h1v4a2 2 0 0 1-2 2h-4v-1a2 2 0 1 0-4 0v1H6a2 2 0 0 1-2-2v-4h1a2 2 0 1 0 0-4H4Z")
    val Globe by glyph("Globe", "M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0ZM3 12h18M12 3c-5.5 4.8-5.5 13.2 0 18 5.5-4.8 5.5-13.2 0-18Z")
    val Home by glyph("Home", "M3.5 10.5l7.2-6.2a2 2 0 0 1 2.6 0l7.2 6.2M5.5 9.5V18a2 2 0 0 0 2 2H10v-5h4v5h2.5a2 2 0 0 0 2-2V9.5")
    val App by glyph("App", "M7 3.5h10A3.5 3.5 0 0 1 20.5 7v10a3.5 3.5 0 0 1-3.5 3.5H7A3.5 3.5 0 0 1 3.5 17V7A3.5 3.5 0 0 1 7 3.5Zm5 4 4.5 4.5-4.5 4.5L7.5 12Z")
    val Broom by glyph("Broom", "M14 11l6-7M12.5 9.5l3 2.6-1.6 2.1-3.6-2.4ZM10.3 11.8l-6.8 3.1c.3 3.2 3.3 5.8 6.9 5.8l3.5-6.5m-8.4 4.2 3.9-3m-1 4.9 2.7-3.5")
    val Mic by glyph("Mic", "M9 6a3 3 0 0 1 6 0v6a3 3 0 0 1-6 0ZM5.5 11.5v.5a6.5 6.5 0 0 0 13 0v-.5M12 18.5V21m-3 0h6")
    val Send by glyph("Send", "M21 3 3 10.5l7.2 3.3L13.5 21 21 3ZM10.2 13.8 21 3")
    val Attach by glyph("Attach", "M8 13.5l6.5-6.5a3 3 0 1 1 4.2 4.2l-8.4 8.4a4.5 4.5 0 1 1-6.4-6.4l8.4-8.4m4.1 5.3-7 7a1.5 1.5 0 1 1-2.1-2.1l5.4-5.4")
    val Shield by glyph("Shield", "M12 3l7.5 3v5.2c0 4.6-3 7.8-7.5 9.8-4.5-2-7.5-5.2-7.5-9.8V6Zm-3 9 2 2 4-4")
    val Edit by glyph("Edit", "M4 20l1-5 9.8-9.8a2.2 2.2 0 0 1 3.2 0l.8.8a2.2 2.2 0 0 1 0 3.2L9 19Zm9.5-13.5 4 4")
    val Settings by glyph("Settings", "M4 7h3m4 0h9M4 12h9m4 0h3M4 17h6m4 0h6M11 7a2 2 0 1 1-4 0 2 2 0 0 1 4 0Zm6 5a2 2 0 1 1-4 0 2 2 0 0 1 4 0Zm-3 5a2 2 0 1 1-4 0 2 2 0 0 1 4 0Z")
    val Clock by glyph("Clock", "M20.5 12a8.5 8.5 0 1 1-17 0 8.5 8.5 0 1 1 17 0ZM12 7.5V12l3 2")
    val Expand by glyph("Expand", "M4 10V4h6m4 0h6v6m0 4v6h-6m-4 0H4v-6")
    val Folder by glyph("Folder", "M3 8a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2Z")
    val File by glyph("File", "M6 3.5h8l4.5 4.5v11A1.5 1.5 0 0 1 17 20.5H7A1.5 1.5 0 0 1 5.5 19V4Zm8 0V8h4.5M9 12h6m-6 4h6")
    val Phone by glyph("Phone", "M8 3.5h8a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2v-13a2 2 0 0 1 2-2Zm3 14h2")
    val Terminal by glyph("Terminal", "M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2Zm2 4.5 3 2.5-3 2.5m6.5 0H17")
    val Code by glyph("Code", "M8 6.5 3.5 12 8 17.5m8-11 4.5 5.5-4.5 5.5m-3-13-2 15")
    val Menu by glyph("Menu", "M4 7h16M4 12h16M4 17h16")
    val More by glyph("More", "", "M12 5a1 1 0 1 0 0 2 1 1 0 1 0 0-2M12 11a1 1 0 1 0 0 2 1 1 0 1 0 0-2M12 17a1 1 0 1 0 0 2 1 1 0 1 0 0-2")
    val Trash by glyph("Trash", "M4.5 6.5h15M9 6.5V4.8h6v1.7m3 0-.7 12A2 2 0 0 1 15.3 20h-6.6a2 2 0 0 1-2-1.5L6 6.5m4 4v6m4-6v6")
    val Image by glyph("Image", "M5 4.5h14a1.5 1.5 0 0 1 1.5 1.5v12a1.5 1.5 0 0 1-1.5 1.5H5A1.5 1.5 0 0 1 3.5 18V6A1.5 1.5 0 0 1 5 4.5Zm-1.5 12 5-5 3.5 3.5 2-2 6.5 5.5M16.5 9a1 1 0 1 1-2 0 1 1 0 0 1 2 0Z")
    val Download by glyph("Download", "M12 3.5V15m-4.5-4.5L12 15l4.5-4.5M4 15.5v3.7c0 .8.5 1.3 1.3 1.3h13.4c.8 0 1.3-.5 1.3-1.3v-3.7")
    val Upload by glyph("Upload", "M12 15V3.5M7.5 8 12 3.5 16.5 8M4 15.5v3.7c0 .8.5 1.3 1.3 1.3h13.4c.8 0 1.3-.5 1.3-1.3v-3.7")
    val Refresh by glyph("Refresh", "M19.5 9A8 8 0 0 0 5 7.5L3.5 10M3.5 5v5h5m-4 5a8 8 0 0 0 14.5 1.5l1.5-2.5m0 5v-5h-5")
    val Link by glyph("Link", "M10 8.5 13.5 5a3.9 3.9 0 0 1 5.5 5.5L15.5 14m-1.5 1.5-3.5 3.5A3.9 3.9 0 0 1 5 13.5L8.5 10m1 4.5 5-5")
    val Copy by glyph("Copy", "M7 16H5a1.5 1.5 0 0 1-1.5-1.5V5A1.5 1.5 0 0 1 5 3.5h9.5A1.5 1.5 0 0 1 16 5v2m-5.5 1H19a1.5 1.5 0 0 1 1.5 1.5V19a1.5 1.5 0 0 1-1.5 1.5H9.5A1.5 1.5 0 0 1 8 19V9.5A1.5 1.5 0 0 1 9.5 8Z")
    val Sparkle by glyph("Sparkle", "M12 3c1 6 3 8 9 9-6 1-8 3-9 9-1-6-3-8-9-9 6-1 8-3 9-9Z")
    val Play by glyph("Play", "M8 5.8c0-.7.7-1 1.2-.7l9.1 6.2c.6.4.6 1 0 1.4l-9.1 6.2c-.5.3-1.2 0-1.2-.7Z")
    val Pause by glyph("Pause", "M9 5v14m6-14v14")
    val Stop by glyph("Stop", "M7 5.5h10c.8 0 1.5.7 1.5 1.5v10c0 .8-.7 1.5-1.5 1.5H7c-.8 0-1.5-.7-1.5-1.5V7c0-.8.7-1.5 1.5-1.5Z")
    val Alert by glyph("Alert", "M20.5 12a8.5 8.5 0 1 1-17 0 8.5 8.5 0 1 1 17 0ZM12 8v4", "M12 15a.9 .9 0 1 0 0 1.8 .9 .9 0 1 0 0-1.8")
    val Mail by glyph("Mail", "M5.5 5.5h13A2 2 0 0 1 20.5 7.5v9a2 2 0 0 1-2 2h-13a2 2 0 0 1-2-2v-9a2 2 0 0 1 2-2ZM4 8l6.7 5a2.2 2.2 0 0 0 2.6 0L20 8")
    val Calendar by glyph("Calendar", "M5 5.5h14a1.5 1.5 0 0 1 1.5 1.5v12a1.5 1.5 0 0 1-1.5 1.5H5A1.5 1.5 0 0 1 3.5 19V7A1.5 1.5 0 0 1 5 5.5ZM8 3.5v4m8-4v4M4 10h16m-12 4h2m4 0h2m-8 3h2")
    val Heart by glyph("Heart", "M12 19.5 5 13a4.7 4.7 0 0 1 0-6.8 4.8 4.8 0 0 1 7 0 4.8 4.8 0 0 1 7 0 4.7 4.7 0 0 1 0 6.8Z")
    val Pin by glyph("Pin", "M12 15.5v5M7 4h10l-1.5 5 2 3v2H6.5v-2l2-3Z")
    val Book by glyph("Book", "M6 4h11a2 2 0 0 1 2 2v13H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2Zm-2 13a2 2 0 0 1 2-2h13M8 8h7m-7 3h5")
    val Database by glyph("Database", "M20 6c0 1.7-3.6 3-8 3S4 7.7 4 6s3.6-3 8-3 8 1.3 8 3ZM4 6v12c0 1.7 3.6 3 8 3s8-1.3 8-3V6M4 12c0 1.7 3.6 3 8 3s8-1.3 8-3")
    val Box by glyph("Box", "M12 3l8 4.5v9L12 21l-8-4.5v-9Zm-8 4.5 8 4.5 8-4.5M12 12v9m-4-15.8 8 4.5")
    val Wave by glyph("Wave", "M4 11v2m4-5v8m4-12v16m4-12v8m4-5v2")
    val Share by glyph("Share", "M12 15V3.5M8 7.5l4-4 4 4M7.5 10.5H5.8c-1 0-1.8.8-1.8 1.8v6.2c0 1 .8 1.8 1.8 1.8h12.4c1 0 1.8-.8 1.8-1.8v-6.2c0-1-.8-1.8-1.8-1.8h-1.7")
    val Tools by glyph("Tools", "M15.5 4a5.2 5.2 0 0 0-6.2 6.4l-5.4 5.4a2.8 2.8 0 1 0 4 4l5.4-5.4A5.2 5.2 0 0 0 20 8.2l-3 3-3.9-3.9Z")
    val Chart by glyph("Chart", "M4 4v14a2 2 0 0 0 2 2h14M8 16v-3m4 3V9m4 7V6m4 10v-5")
    val List by glyph("List", "M8 6h12M8 12h12M8 18h12", "M4 5a1 1 0 1 0 0 2 1 1 0 1 0 0-2M4 11a1 1 0 1 0 0 2 1 1 0 1 0 0-2M4 17a1 1 0 1 0 0 2 1 1 0 1 0 0-2")
    val DownDouble by glyph("DownDouble", "M6 6l6 6 6-6M6 12l6 6 6-6")
    val UpDouble by glyph("UpDouble", "M6 18l6-6 6 6M6 12l6-6 6 6")
    val CheckCircle by glyph("CheckCircle", "M20.5 12a8.5 8.5 0 1 1-17 0 8.5 8.5 0 1 1 17 0ZM8 12l2.5 2.5L16 9")
    val Undo by glyph("Undo", "M9 5.5 4 10l5 4.5M5 10h8.5c4.5 0 6.5 2 6.5 6.5V19", mirror = true)
    val Camera by glyph("Camera", "M6 6.5h2l1.5-2h5l1.5 2h2a2 2 0 0 1 2 2V17a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V8.5a2 2 0 0 1 2-2Zm9.5 6a3.5 3.5 0 1 1-7 0 3.5 3.5 0 1 1 7 0Z")
    val Video by glyph("Video", "M5 6h9a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2Zm11 4 5-3v10l-5-3")
    val Info by glyph("Info", "M20.5 12a8.5 8.5 0 1 1-17 0 8.5 8.5 0 1 1 17 0ZM12 11.5V16", "M12 7a.9 .9 0 1 0 0 1.8 .9 .9 0 1 0 0-1.8")
    val Sort by glyph("Sort", "M7 4v16m-3-3 3 3 3-3m7 3V4m-3 3 3-3 3 3")
    val Save by glyph("Save", "M5 4h11l4 4v11a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1Zm3 0v6h7V4M8 20v-6h8v6")
    val PinOff by glyph("PinOff", "M4 4l16 16M9 4h8l-1.5 5 .8 1.2M6.5 12v2H12m0 1.5v5")
    val Volume by glyph("Volume", "M3.5 9h4l4-3.5v13l-4-3.5h-4Zm11.5-.5a5 5 0 0 1 0 7m2.2-9.3a8.2 8.2 0 0 1 0 11.6")
    val Bolt by glyph("Bolt", "M13 3.5 5 13h6l-1 7.5L19 11h-6Z")
    val Text by glyph("Text", "M5 5.5h14v3m-14 0v-3m7 0v13m-3 0h6")
    val Branch by glyph("Branch", "M7 7v10m0-5h6a4 4 0 0 0 4-4V7M9 5a2 2 0 1 1-4 0 2 2 0 1 1 4 0Zm0 14a2 2 0 1 1-4 0 2 2 0 1 1 4 0ZM19 5a2 2 0 1 1-4 0 2 2 0 1 1 4 0Z")
    val Robot by glyph("Robot", "M12 4v3m-5 0h10a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2ZM3 12v3m18-3v3m-12 1h6", "M9 10a.9 .9 0 1 0 0 1.8 .9 .9 0 1 0 0-1.8M15 10a.9 .9 0 1 0 0 1.8 .9 .9 0 1 0 0-1.8")
    val Palette by glyph("Palette", "M12 3.5a8.5 8.5 0 1 0 0 17h.9a1.6 1.6 0 0 0 1.4-2.3c-.7-1.3.2-2.7 1.7-2.7h1.2c2.3 0 3.3-1.8 3.3-3.5A8.5 8.5 0 0 0 12 3.5Z", "M7 10a.9 .9 0 1 0 0 1.8 .9 .9 0 1 0 0-1.8M10 6.8a.9 .9 0 1 0 0 1.8 .9 .9 0 1 0 0-1.8M14 6.8a.9 .9 0 1 0 0 1.8 .9 .9 0 1 0 0-1.8M17 10a.9 .9 0 1 0 0 1.8 .9 .9 0 1 0 0-1.8")
    val Brand by glyph("Brand", "M4.5 5.5H18a1 1 0 0 1 .7 1.7L5.3 16.8a1 1 0 0 0 .7 1.7h13.5M4.5 18.5h2m11-13h2")
}
