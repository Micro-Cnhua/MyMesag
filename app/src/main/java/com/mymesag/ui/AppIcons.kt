package com.mymesag.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * 本地复刻的线性图标，替代 material-icons-extended 依赖以控制 APK 体积。
 * 全部为 24 网格描边路径，颜色固定 Black，实际颜色由 Icon(tint=...) 决定。
 */
object AppIcons {

    private const val STROKE = 1.75f

    val ArrowBack: ImageVector by lazy { icon("ArrowBack", "M20,12 H4", "M10,6 L4,12 L10,18") }

    val BatteryFull: ImageVector by lazy {
        icon(
            "BatteryFull",
            "M4,7 H16 A2,2 0 0 1 18,9 V15 A2,2 0 0 1 16,17 H4 A2,2 0 0 1 2,15 V9 A2,2 0 0 1 4,7 Z",
            "M20.5,10.5 V13.5",
            "M5,10 H15 V14 H5 Z"
        )
    }

    val Chat: ImageVector by lazy {
        icon(
            "Chat",
            "M7,4 H19 A2,2 0 0 1 21,6 V14 A2,2 0 0 1 19,16 H9 L5,20 V6 A2,2 0 0 1 7,4 Z",
            "M8.5,9 H17",
            "M8.5,12.5 H14"
        )
    }

    val CheckCircle: ImageVector by lazy {
        icon("CheckCircle", "M21,12 A9,9 0 1 1 3,12 A9,9 0 1 1 21,12 Z", "M8,12.2 L10.8,15 L16,9.8")
    }

    val ChevronRight: ImageVector by lazy { icon("ChevronRight", "M9.5,5.5 L16,12 L9.5,18.5") }

    val Clear: ImageVector by lazy { icon("Clear", "M6,6 L18,18", "M18,6 L6,18") }

    val Cloud: ImageVector by lazy { icon("Cloud", CLOUD) }

    val CloudDone: ImageVector by lazy { icon("CloudDone", CLOUD, "M9,13.2 L11.4,15.6 L15.8,11") }

    val CloudOff: ImageVector by lazy { icon("CloudOff", CLOUD, "M3.5,3.5 L20.5,20.5") }

    val CloudQueue: ImageVector by lazy { icon("CloudQueue", CLOUD, "M8.5,13 H16", "M8.5,16 H13.5") }

    val CloudUpload: ImageVector by lazy {
        icon("CloudUpload", CLOUD, "M12,17 V10.5", "M9,13.5 L12,10.5 L15,13.5")
    }

    val Delete: ImageVector by lazy {
        icon(
            "Delete",
            "M4,7 H20",
            "M9,7 V4.5 H15 V7",
            "M6,7 L7,20 A1,1 0 0 0 8,21 H16 A1,1 0 0 0 17,20 L18,7",
            "M10,11 V17",
            "M14,11 V17"
        )
    }

    val Devices: ImageVector by lazy {
        icon(
            "Devices",
            "M3,5 H15 A1,1 0 0 1 16,6 V14 A1,1 0 0 1 15,15 H3 A1,1 0 0 1 2,14 V6 A1,1 0 0 1 3,5 Z",
            "M9,15 V18",
            "M6,18 H12",
            "M18,9 H21 A1,1 0 0 1 22,10 V19 A1,1 0 0 1 21,20 H18 A1,1 0 0 1 17,19 V10 A1,1 0 0 1 18,9 Z"
        )
    }

    val DevicesOther: ImageVector by lazy {
        icon(
            "DevicesOther",
            "M4,4 H13 A2,2 0 0 1 15,6 V18 A2,2 0 0 1 13,20 H4 A2,2 0 0 1 2,18 V6 A2,2 0 0 1 4,4 Z",
            "M8.4,17.4 H8.5",
            "M18,9 H21 A1,1 0 0 1 22,10 V19 A1,1 0 0 1 21,20 H18 A1,1 0 0 1 17,19 V10 A1,1 0 0 1 18,9 Z"
        )
    }

    val Email: ImageVector by lazy {
        icon(
            "Email",
            "M4,5.5 H20 A1.5,1.5 0 0 1 21.5,7 V17 A1.5,1.5 0 0 1 20,18.5 H4 A1.5,1.5 0 0 1 2.5,17 V7 A1.5,1.5 0 0 1 4,5.5 Z",
            "M3,7 L12,13 L21,7"
        )
    }

    val Error: ImageVector by lazy {
        icon("Error", "M21,12 A9,9 0 1 1 3,12 A9,9 0 1 1 21,12 Z", "M12,7.5 V13", "M12,16.4 H12.1")
    }

    val Groups: ImageVector by lazy {
        icon(
            "Groups",
            "M12.2,8 A3.2,3.2 0 1 1 5.8,8 A3.2,3.2 0 1 1 12.2,8 Z",
            "M2.8,19.5 C2.8,16.2 5.6,14 9,14 C12.4,14 15.2,16.2 15.2,19.5",
            "M16.2,5.2 A3.2,3.2 0 0 1 16.2,11.2",
            "M17.4,14.2 C19.9,14.9 21.5,16.8 21.5,19.5"
        )
    }

    val Home: ImageVector by lazy {
        icon("Home", "M3.5,10.5 L12,3.5 L20.5,10.5", "M5.5,9 V20 H18.5 V9", "M10,20 V14 H14 V20")
    }

    val Info: ImageVector by lazy {
        icon("Info", "M21,12 A9,9 0 1 1 3,12 A9,9 0 1 1 21,12 Z", "M12,11 V16.5", "M12,7.6 H12.1")
    }

    val List: ImageVector by lazy {
        icon("List", "M8.5,6.5 H20", "M8.5,12 H20", "M8.5,17.5 H20", "M4,6.5 H4.1", "M4,12 H4.1", "M4,17.5 H4.1")
    }

    val ListAlt: ImageVector by lazy {
        icon(
            "ListAlt",
            "M5,3 H19 A1,1 0 0 1 20,4 V20 A1,1 0 0 1 19,21 H5 A1,1 0 0 1 4,20 V4 A1,1 0 0 1 5,3 Z",
            "M7.5,8 H7.6", "M11,8 H16.5",
            "M7.5,12 H7.6", "M11,12 H16.5",
            "M7.5,16 H7.6", "M11,16 H16.5"
        )
    }

    val MenuBook: ImageVector by lazy {
        icon(
            "MenuBook",
            "M12,6.5 C10.5,5.2 8.4,4.5 6,4.5 C4.5,4.5 3.2,4.7 2,5.2 V19.2 C3.2,18.7 4.5,18.5 6,18.5 C8.4,18.5 10.5,19.2 12,20.5 C13.5,19.2 15.6,18.5 18,18.5 C19.5,18.5 20.8,18.7 22,19.2 V5.2 C20.8,4.7 19.5,4.5 18,4.5 C15.6,4.5 13.5,5.2 12,6.5 Z",
            "M12,6.5 V20.5"
        )
    }

    val Notifications: ImageVector by lazy {
        icon(
            "Notifications",
            "M18,10 A6,6 0 0 0 6,10 C6,15 4,16.5 4,17.5 H20 C20,16.5 18,15 18,10 Z",
            "M10,20.5 A2.2,2.2 0 0 0 14,20.5"
        )
    }

    val NotificationsOff: ImageVector by lazy {
        icon(
            "NotificationsOff",
            "M18,10 A6,6 0 0 0 6,10 C6,15 4,16.5 4,17.5 H20 C20,16.5 18,15 18,10 Z",
            "M10,20.5 A2.2,2.2 0 0 0 14,20.5",
            "M3.5,3.5 L20.5,20.5"
        )
    }

    val PowerSettingsNew: ImageVector by lazy {
        icon("PowerSettingsNew", "M17.9,7.1 A8.5,8.5 0 1 1 6.1,7.1", "M12,2.5 V12")
    }

    val QrCode: ImageVector by lazy {
        icon(
            "QrCode",
            "M3,3 H10 V10 H3 Z", "M6.4,6.4 H6.5",
            "M3,14 H10 V21 H3 Z", "M6.4,17.4 H6.5",
            "M14,3 H21 V10 H14 Z", "M17.4,6.4 H17.5",
            "M14,14 H14.1", "M17.5,14 H17.6", "M21,14 H21.1",
            "M14,17.5 H14.1", "M21,17.5 H21.1",
            "M14,21 H14.1", "M17.5,21 H17.6", "M21,21 H21.1"
        )
    }

    val QrCodeScanner: ImageVector by lazy {
        icon(
            "QrCodeScanner",
            "M3,8 V5 A2,2 0 0 1 5,3 H8",
            "M16,3 H19 A2,2 0 0 1 21,5 V8",
            "M21,16 V19 A2,2 0 0 1 19,21 H16",
            "M8,21 H5 A2,2 0 0 1 3,19 V16",
            "M6,12 H18"
        )
    }

    val Refresh: ImageVector by lazy {
        icon(
            "Refresh",
            "M21,12 a9,9 0 1 1 -9,-9 c2.52,0 4.93,1 6.74,2.74 L21,8",
            "M21,3 v5 h-5"
        )
    }

    val Router: ImageVector by lazy {
        icon(
            "Router",
            "M3,13 H21 A1,1 0 0 1 22,14 V19 A1,1 0 0 1 21,20 H3 A1,1 0 0 1 2,19 V14 A1,1 0 0 1 3,13 Z",
            "M6,16.5 H6.1", "M9.5,16.5 H9.6",
            "M17,13 V9",
            "M14.2,7.2 A4,4 0 0 1 19.8,7.2",
            "M15.6,9.4 A2,2 0 0 1 18.4,9.4"
        )
    }

    val Search: ImageVector by lazy {
        icon("Search", "M18,10.5 A7.5,7.5 0 1 1 3,10.5 A7.5,7.5 0 1 1 18,10.5 Z", "M16,16 L21,21")
    }

    val Send: ImageVector by lazy {
        icon("Send", "M21,3 L10.5,13.5", "M21,3 L14.5,21 L10.5,13.5 L3,9.5 Z")
    }

    val Settings: ImageVector by lazy {
        icon(
            "Settings",
            "M12.22,2 h-.44 a2,2 0 0 0 -2,2 v.18 a2,2 0 0 1 -1,1.73 l-.43,.25 a2,2 0 0 1 -2,0 l-.15,-.08 a2,2 0 0 0 -2.73,.73 l-.22,.38 a2,2 0 0 0 .73,2.73 l.15,.1 a2,2 0 0 1 1,1.72 v.51 a2,2 0 0 1 -1,1.74 l-.15,.09 a2,2 0 0 0 -.73,2.73 l.22,.38 a2,2 0 0 0 2.73,.73 l.15,-.08 a2,2 0 0 1 2,0 l.43,.25 a2,2 0 0 1 1,1.73 V20 a2,2 0 0 0 2,2 h.44 a2,2 0 0 0 2,-2 v-.18 a2,2 0 0 1 1,-1.73 l.43,-.25 a2,2 0 0 1 2,0 l.15,.08 a2,2 0 0 0 2.73,-.73 l.22,-.39 a2,2 0 0 0 -.73,-2.73 l-.15,-.08 a2,2 0 0 1 -1,-1.74 v-.5 a2,2 0 0 1 1,-1.74 l.15,-.09 a2,2 0 0 0 .73,-2.73 l-.22,-.38 a2,2 0 0 0 -2.73,-.73 l-.15,.08 a2,2 0 0 1 -2,0 l-.43,-.25 a2,2 0 0 1 -1,-1.73 V4 a2,2 0 0 0 -2,-2 z",
            "M15,12 A3,3 0 1 1 9,12 A3,3 0 1 1 15,12 Z"
        )
    }

    val Subscriptions: ImageVector by lazy {
        icon(
            "Subscriptions",
            "M6,4 H18",
            "M4,7.5 H20",
            "M3,11 H21 A1,1 0 0 1 22,12 V19 A1,1 0 0 1 21,20 H3 A1,1 0 0 1 2,19 V12 A1,1 0 0 1 3,11 Z",
            "M10.5,13.5 L15,15.5 L10.5,17.5 Z"
        )
    }

    val SystemUpdate: ImageVector by lazy {
        icon(
            "SystemUpdate",
            "M7,2 H17 A2,2 0 0 1 19,4 V20 A2,2 0 0 1 17,22 H7 A2,2 0 0 1 5,20 V4 A2,2 0 0 1 7,2 Z",
            "M12,7 V14",
            "M9,11 L12,14 L15,11"
        )
    }

    val VerifiedUser: ImageVector by lazy {
        icon(
            "VerifiedUser",
            "M12,2.5 L20,6 V12 C20,16.5 16.7,20.3 12,21.5 C7.3,20.3 4,16.5 4,12 V6 Z",
            "M8.5,11.8 L11,14.3 L15.5,9.8"
        )
    }

    val Warning: ImageVector by lazy {
        icon(
            "Warning",
            "M12,3.5 L21.5,20 H2.5 Z",
            "M12,9.5 V14",
            "M12,17 H12.1"
        )
    }

    private const val CLOUD =
        "M17.5,19 H9 A7,7 0 1 1 15.71,10 H17.5 A4.5,4.5 0 1 1 17.5,19 Z"

    private fun icon(name: String, vararg paths: String): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        )
        for (d in paths) {
            builder.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = STROKE,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
        return builder.build()
    }
}