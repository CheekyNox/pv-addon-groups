package su.plo.voice.groups.proxy

import java.lang.reflect.Method
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Optional integration with NEZNAMY/TAB. Runtime visibility methods verified against TAB 6.2.1. */
internal class TabVisibility(
    private val api: () -> Any? = tabApiSupplier(),
) {
    private val lookups = ConcurrentHashMap<Class<*>, Method>()
    private val players = ConcurrentHashMap<Class<*>, PlayerMethods>()

    fun canSee(
        viewerId: UUID,
        targetId: UUID,
    ): Boolean? =
        runCatching {
            val instance = api() ?: return null
            val lookup = lookups.computeIfAbsent(instance.javaClass) { it.getMethod("getPlayer", UUID::class.java) }
            val viewer = lookup.invoke(instance, viewerId) ?: return null
            val target = lookup.invoke(instance, targetId) ?: return null
            val methods =
                players.computeIfAbsent(viewer.javaClass) { type ->
                    PlayerMethods(
                        type.getMethod("isLoaded"),
                        type.methods.first {
                            it.name == "canSee" && it.parameterCount == 1 &&
                                it.returnType == java.lang.Boolean.TYPE && it.parameterTypes[0].isInstance(target)
                        },
                    )
                }
            if (methods.isLoaded.invoke(viewer) != true || methods.isLoaded.invoke(target) != true) return null
            methods.canSee.invoke(viewer, target) as? Boolean
        }.getOrNull()

    private data class PlayerMethods(
        val isLoaded: Method,
        val canSee: Method,
    )
}

private fun tabApiSupplier(): () -> Any? {
    val getInstance =
        runCatching {
            Class.forName("me.neznamy.tab.api.TabAPI").getMethod("getInstance")
        }.getOrNull()
    return { getInstance?.invoke(null) }
}
