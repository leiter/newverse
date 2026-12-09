package com.together.newverse.data.firebase

import com.together.newverse.shared.BuildKonfig
import kotlin.test.Test
import kotlin.test.assertEquals

class DbRootTest {

    @Test
    fun emptyRootLeavesPathsAsTheyAre() {
        assertEquals("articles/s1/a1", DbRoot.prefixed("", "articles/s1/a1"))
        assertEquals("", DbRoot.prefixed("", ""))
    }

    @Test
    fun rootGoesInFrontOfEveryPath() {
        assertEquals("humus/articles/s1/a1", DbRoot.prefixed("humus", "articles/s1/a1"))
        assertEquals("humus/orders", DbRoot.prefixed("humus", "/orders/"))
    }

    @Test
    fun emptyPathIsTheRootItself() {
        // Multi-path updates are written at "", so their relative keys land under the root.
        assertEquals("humus", DbRoot.prefixed("humus", ""))
    }

    @Test
    fun configuredRootIsTheBuildField() {
        assertEquals(BuildKonfig.DB_ROOT.trim('/'), DbRoot.root)
        assertEquals(DbRoot.prefixed(DbRoot.root, "markets"), DbRoot.path("markets"))
    }
}
