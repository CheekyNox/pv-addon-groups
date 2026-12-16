package su.plo.voice.groups.proxy

import su.plo.slib.api.proxy.connection.McProxyServerConnection
import su.plo.slib.api.proxy.player.McProxyPlayer
import su.plo.slib.api.proxy.server.McProxyServerInfo
import java.lang.reflect.Proxy
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProxyPlayerVisibilityTest {
    @Test
    fun `TAB bridge hides a vanished player across backends`() {
        val visibility = ProxyPlayerVisibility(tabVisibility = { _, _ -> false })
        assertFalse(visibility.canSee(player("survival"), player("creative")))
    }

    @Test
    fun `TAB visibility overrides missing real entries with Layout`() {
        val visibility =
            ProxyPlayerVisibility(
                tabVisibility = { _, _ -> true },
                tabListContains = { _, _ -> error("Layout entries are not a visibility source") },
            )
        assertTrue(visibility.canSee(player("survival"), player("survival")))
    }

    @Test
    fun `native visibility restrictions apply even when TAB allows a player`() {
        val visibility = ProxyPlayerVisibility(tabVisibility = { _, _ -> true })
        assertFalse(visibility.canSee(player("survival", nativeVisibility = false), player("creative")))
    }

    @Test
    fun `missing TAB entry hides a target on the same backend`() {
        val visibility = ProxyPlayerVisibility { _, _ -> false }
        assertFalse(visibility.canSee(player("survival"), player("survival")))
    }

    @Test
    fun `TAB visibility belongs to the viewer`() {
        val allowedViewer = player("survival")
        val otherViewer = player("survival")
        val target = player("survival")
        val visibility =
            ProxyPlayerVisibility { viewer, id ->
                viewer.uuid == allowedViewer.uuid && id == target.uuid
            }
        assertTrue(visibility.canSee(allowedViewer, target))
        assertFalse(visibility.canSee(otherViewer, target))
    }

    @Test
    fun `missing remote TAB entry does not hide an ordinary network player`() {
        val visibility = ProxyPlayerVisibility { _, _ -> error("Remote TAB must not be queried") }
        assertTrue(visibility.canSee(player("survival"), player("creative")))
    }

    @Test
    fun `proxy vanish restrictions still apply across backends`() {
        val visibility = ProxyPlayerVisibility { _, _ -> true }
        assertFalse(visibility.canSee(player("survival", nativeVisibility = false), player("creative")))
    }

    @Test
    fun `self remains visible even when missing from TAB`() {
        val viewer = player("survival", nativeVisibility = false)
        val visibility = ProxyPlayerVisibility { _, _ -> false }
        assertTrue(visibility.canSee(viewer, viewer))
    }

    @Test
    fun `platform without TAB API preserves proxy visibility`() {
        val visibility = ProxyPlayerVisibility { _, _ -> null }
        assertTrue(visibility.canSee(player("survival"), player("survival")))
        assertFalse(visibility.canSee(player("survival", nativeVisibility = false), player("survival")))
    }

    @Test
    fun `player between backend connections does not query TAB`() {
        val visibility = ProxyPlayerVisibility { _, _ -> error("No backend TAB available") }
        assertTrue(visibility.canSee(player(null), player("survival")))
    }

    private fun player(
        serverName: String?,
        nativeVisibility: Boolean = true,
    ): McProxyPlayer {
        val id = UUID.randomUUID()
        val info = stub<McProxyServerInfo> { if (it == "getName") serverName else null }
        val connection = stub<McProxyServerConnection> { if (it == "getServerInfo") info else null }
        return stub { method ->
            when (method) {
                "getUuid" -> id
                "getServer" -> connection.takeIf { serverName != null }
                "canSee" -> nativeVisibility
                else -> null
            }
        }
    }

    private inline fun <reified T> stub(crossinline answer: (String) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
            answer(method.name)
        } as T
}
