package su.plo.voice.groups.proxy

import su.plo.slib.api.proxy.player.McProxyPlayer
import java.util.UUID

internal class ProxyPlayerVisibility(
    private val tabVisibility: (UUID, UUID) -> Boolean? = TabVisibility()::canSee,
    private val tabListContains: (McProxyPlayer, UUID) -> Boolean? = VelocityTabList::contains,
) {
    fun canSee(
        viewer: McProxyPlayer,
        target: McProxyPlayer,
    ): Boolean {
        if (viewer.uuid == target.uuid) return true
        if (!viewer.canSee(target)) return false

        // TAB-Bridge already supplies backend vanish state, including remote players.
        // Its visibility check also works when Layout replaces real TAB entries.
        tabVisibility(viewer.uuid, target.uuid)?.let { return it }

        // A backend's TAB list cannot determine visibility on a different backend.
        val viewerServer = viewer.server?.serverInfo?.name ?: return true
        if (viewerServer != target.server?.serverInfo?.name) return true

        return tabListContains(viewer, target.uuid) != false
    }
}

private object VelocityTabList {
    // Use public API methods: implementation classes may not be publicly accessible.
    // Reflection keeps this optional on Bungee without adding a Velocity dependency.
    private val methods by lazy {
        runCatching {
            val player = Class.forName("com.velocitypowered.api.proxy.Player")
            val getTabList = player.getMethod("getTabList")
            getTabList to getTabList.returnType.getMethod("containsEntry", UUID::class.java)
        }.getOrNull()
    }

    fun contains(
        viewer: McProxyPlayer,
        targetId: UUID,
    ): Boolean? {
        val (getTabList, containsEntry) = methods ?: return null
        return runCatching {
            val tabList = getTabList.invoke(viewer.getInstance<Any>())
            containsEntry.invoke(tabList, targetId) as? Boolean
        }.getOrNull()
    }
}
