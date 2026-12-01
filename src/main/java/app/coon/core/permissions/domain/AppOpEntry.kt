package app.coon.core.permissions.domain

/** Một AppOps của app: `code` là mã op, `name` là tên op (opToName), `mode` là trạng thái hiện tại. */
data class AppOpEntry(
    val code: Int,
    val name: String,
    val mode: Int,
)
