package su.plo.voice.groups.proxy

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TabVisibilityTest {
    @Test
    fun `runtime visibility check is specific to the viewer and updates without a cache delay`() {
        val viewerId = UUID.randomUUID()
        val staffId = UUID.randomUUID()
        val targetId = UUID.randomUUID()
        val viewer = TestPlayer()
        val staff = TestPlayer(seeVanished = true)
        val target = TestPlayer()
        val api = TestApi(mapOf(viewerId to viewer, staffId to staff, targetId to target))
        val hook = TabVisibility { api }

        assertEquals(true, hook.canSee(viewerId, targetId))
        target.vanished = true
        assertEquals(false, hook.canSee(viewerId, targetId))
        assertEquals(true, hook.canSee(staffId, targetId))
        target.vanished = false
        assertEquals(true, hook.canSee(viewerId, targetId))
    }

    @Test
    fun `unloaded TAB players use the fallback`() {
        val viewerId = UUID.randomUUID()
        val targetId = UUID.randomUUID()
        val viewer = TestPlayer(isLoaded = false)
        val target = TestPlayer()
        val hook = TabVisibility { TestApi(mapOf(viewerId to viewer, targetId to target)) }
        assertNull(hook.canSee(viewerId, targetId))
        viewer.isLoaded = true
        target.isLoaded = false
        assertNull(hook.canSee(viewerId, targetId))
        target.isLoaded = true
        assertEquals(true, hook.canSee(viewerId, targetId))
    }

    @Test
    fun `missing TAB player uses the fallback`() {
        val id = UUID.randomUUID()
        val hook = TabVisibility { TestApi(mapOf(id to TestPlayer())) }
        assertNull(hook.canSee(id, UUID.randomUUID()))
        assertNull(hook.canSee(UUID.randomUUID(), id))
    }

    @Test
    fun `missing or unsupported TAB uses the fallback`() {
        val id = UUID.randomUUID()
        assertNull(TabVisibility { null }.canSee(id, id))
        assertNull(TabVisibility { Any() }.canSee(id, id))
        assertNull(TabVisibility { error("TAB is not initialized") }.canSee(id, id))
    }

    @Test
    fun `TAB reload obtains the current API instance`() {
        val viewerId = UUID.randomUUID()
        val targetId = UUID.randomUUID()
        var api = TestApi(mapOf(viewerId to TestPlayer(), targetId to TestPlayer()))
        val hook = TabVisibility { api }
        assertEquals(true, hook.canSee(viewerId, targetId))
        api = TestApi(mapOf(viewerId to TestPlayer(), targetId to TestPlayer(vanished = true)))
        assertEquals(false, hook.canSee(viewerId, targetId))
    }

    class TestApi(
        private val players: Map<UUID, TestPlayer>,
    ) {
        fun getPlayer(id: UUID): TestPlayer? = players[id]
    }

    class TestPlayer(
        var isLoaded: Boolean = true,
        var vanished: Boolean = false,
        private val seeVanished: Boolean = false,
    ) {
        fun canSee(target: TestPlayer): Boolean = !target.vanished || seeVanished
    }
}
