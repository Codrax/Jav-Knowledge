package jav.knowledge

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class KnowledgeStoreTest {
    @Test fun rememberForgetAndHash() {
        val dir = Files.createTempDirectory("jav-knowledge").toFile()
        val s = KnowledgeStore(dir)
        val h0 = s.snapshot.value.hash
        assertTrue(s.remember("The owner's dog is called Rex"))
        assertFalse(s.remember("the owner's dog is called rex."), "duplicate, ignoring case")
        assertEquals(listOf("The owner's dog is called Rex."), s.snapshot.value.facts)
        val h1 = s.snapshot.value.hash
        assertNotEquals(h0, h1)
        // hand edit
        java.io.File(dir, "facts.txt").appendText("# a comment\nThe owner likes jazz.\n")
        java.io.File(dir, "facts.txt").setLastModified(System.currentTimeMillis() + 2_000)
        assertTrue(s.reloadIfChanged())
        assertEquals(2, s.snapshot.value.facts.size)
        assertEquals(listOf("The owner's dog is called Rex."), s.forget("dog"))
        assertEquals(listOf("The owner likes jazz."), s.snapshot.value.facts)
        dir.deleteRecursively()
    }
}
