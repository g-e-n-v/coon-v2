package app.coon.feature.apps.domain

import app.coon.core.data.SELF_PACKAGE

/**
 * Nhóm sống còn: app mà Ứng dụng chỉ cho xem, không cho thao tác phá hủy (GLOSSARY).
 * Blocklist cứng theo package thật của firmware IHU689G; đường thoát duy nhất là adb.
 */
object VitalApps {
    const val STAGELIGHT = "com.dmkcv.stagelight"
    const val SELF = SELF_PACKAGE

    val packages: Set<String> =
        setOf(
            "android",
            SELF,
            STAGELIGHT,
            "com.android.car",
            "com.android.dialer",
            "com.android.server.telecom",
            "com.android.systemui",
            "com.ecarx.eas.carservice",
            "com.ecarx.sdk.openapi",
            "com.flyme.auto",
            "com.flyme.auto.hvac",
            "com.flyme.auto.keyserver",
            "com.flyme.auto.launcher",
            "com.flyme.auto.secureservice",
            "com.flyme.auto.systemuiplugin",
            "com.flyme.auto.wallpaperlauncher",
            "ecarx.automotive.openapi",
        )

    fun isVital(packageName: String): Boolean = packageName in packages

    /** Nhóm sống còn chỉ-đọc: mọi thao tác phá hủy bị chặn, kể cả trên Stagelight (adb là đường thoát). */
    fun canModify(packageName: String): Boolean = !isVital(packageName)
}
