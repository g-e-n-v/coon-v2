package app.coon.app

enum class Destination(
    val uri: String,
) {
    HOME("coon://home"),
    APPS("coon://apps"),
    HUB("coon://hub"),
    SETTINGS("coon://settings"),
    VEHICLE_INFO("coon://vehicle-info"),
    ;

    internal val linkPattern = Regex(Regex.escape(uri) + "($|(\\?(.)*)|(#(.)*))", RegexOption.IGNORE_CASE)
}

class CoonNavigation(
    savedState: Snapshot? = null,
) {
    data class Snapshot(
        val selectedIndex: Int,
        val paintIndex: Int,
        val homeParent: Boolean = true,
        val backStack: List<Int>? = null,
    )

    private val stack: MutableList<Destination> =
        savedState
            ?.backStack
            ?.takeIf { it.isNotEmpty() && it.all { index -> index in Destination.entries.indices } }
            ?.map { Destination.entries[it] }
            ?.toMutableList()
            ?: mutableListOf<Destination>().apply {
                val destination = Destination.entries.getOrNull(savedState?.selectedIndex ?: 0) ?: Destination.HOME
                if (savedState?.homeParent != false && destination != Destination.HOME) add(Destination.HOME)
                add(destination)
            }

    val selected: Destination get() = stack.last()
    var paintIndex: Int = savedState?.paintIndex?.takeIf { it in 0..4 } ?: 0
        set(value) {
            require(value in 0..4)
            field = value
        }

    fun snapshot(): Snapshot =
        Snapshot(
            selected.ordinal,
            paintIndex,
            Destination.HOME in stack.dropLast(1),
            stack.map { it.ordinal },
        )

    fun navigate(destination: Destination) {
        val home = stack.indexOfLast { it == Destination.HOME }
        if (home >= 0) {
            while (stack.lastIndex > home) stack.removeAt(stack.lastIndex)
        }
        if (selected != destination) stack.add(destination)
    }

    fun openLink(
        uri: String?,
        newTask: Boolean = false,
    ): Boolean {
        val destination = Destination.entries.firstOrNull { uri != null && it.linkPattern.matches(uri) } ?: return false
        stack.clear()
        if (newTask && destination != Destination.HOME) stack.add(Destination.HOME)
        stack.add(destination)
        return true
    }

    fun back(): Boolean {
        if (stack.size == 1) return false
        stack.removeAt(stack.lastIndex)
        return true
    }
}
