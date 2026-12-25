package jav.knowledge

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.security.MessageDigest

/** What the brains get: the same shape as jav.brain.Knowledge (Jav-Brain/PROTOCOL.md). */
data class KnowledgeSnapshot(val hash: String, val personality: String, val facts: List<String>, val updatedAt: Long)

/**
 * The owner's knowledge as two plain text files, so it can be edited by hand as well as by voice:
 *   personality.txt  who Jav is and how it talks (free text)
 *   facts.txt        one fact per line ("# …" lines are comments)
 * The hash covers both: a brain that has it gets "unchanged" instead of the whole copy.
 */
class KnowledgeStore(private val dir: File, private val onChange: (String) -> Unit = {}) {
    private val personalityFile = File(dir, "personality.txt")
    private val factsFile = File(dir, "facts.txt")
    private val _snapshot = MutableStateFlow(KnowledgeSnapshot("", "", emptyList(), 0))
    val snapshot: StateFlow<KnowledgeSnapshot> = _snapshot.asStateFlow()
    private var stamp = 0L

    init {
        dir.mkdirs()
        if (!personalityFile.isFile) personalityFile.writeText(DEFAULT_PERSONALITY)
        if (!factsFile.isFile) factsFile.writeText(FACTS_HEADER)
        reload()
    }

    /** Re-reads the files if they changed on disk (hand edits). Returns true when the knowledge changed. */
    @Synchronized
    fun reloadIfChanged(): Boolean {
        val now = maxOf(personalityFile.lastModified(), factsFile.lastModified())
        if (now == stamp) return false
        val old = _snapshot.value.hash
        reload()
        return _snapshot.value.hash != old
    }

    @Synchronized
    private fun reload() {
        stamp = maxOf(personalityFile.lastModified(), factsFile.lastModified())
        val personality = personalityFile.readText().trim()
        val facts = factsFile.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        _snapshot.value = KnowledgeSnapshot(hashOf(personality, facts), personality, facts, stamp)
    }

    /** Adds a fact (skipped if the same fact is already there, ignoring case). Returns false if it was. */
    @Synchronized
    fun remember(fact: String): Boolean {
        val f = fact.trim().replace(Regex("\\s+"), " ").removeSuffix(".").plus(".")
        require(f.length in 3..300) { "a fact is 3–300 characters" }
        if (_snapshot.value.facts.any { it.equals(f, ignoreCase = true) }) return false
        factsFile.appendText((if (factsFile.readText().endsWith("\n") || factsFile.length() == 0L) "" else "\n") + f + "\n")
        reload()
        onChange("remembered: $f")
        return true
    }

    /** Removes every fact containing [text] (ignoring case). Returns the removed ones. */
    @Synchronized
    fun forget(text: String): List<String> {
        val t = text.trim().removeSuffix(".")
        require(t.length >= 2) { "say what to forget" }
        val lines = factsFile.readLines()
        val removed = lines.filter { !it.trim().startsWith("#") && it.contains(t, ignoreCase = true) }
        if (removed.isEmpty()) return emptyList()
        factsFile.writeText(lines.filter { it !in removed }.joinToString("\n", postfix = "\n"))
        reload()
        removed.forEach { onChange("forgot: ${it.trim()}") }
        return removed.map { it.trim() }
    }

    @Synchronized
    fun setPersonality(text: String) {
        personalityFile.writeText(text.trim() + "\n")
        reload()
        onChange("personality changed")
    }

    /** Replaces the facts (the Customize page edits the whole list). Comments in the file stay. */
    @Synchronized
    fun setFacts(facts: List<String>) {
        val comments = factsFile.readLines().filter { it.trim().startsWith("#") }
        val clean = facts.map { it.trim().replace(Regex("\\s+"), " ") }.filter { it.isNotEmpty() && !it.startsWith("#") }.distinct()
        factsFile.writeText((comments + clean).joinToString("\n", postfix = "\n"))
        reload()
        onChange("facts replaced (${clean.size})")
    }

    companion object {
        fun hashOf(personality: String, facts: List<String>): String {
            val d = MessageDigest.getInstance("SHA-256").digest((personality + "\n\u0000\n" + facts.joinToString("\n")).toByteArray())
            return d.take(12).joinToString("") { "%02x".format(it) }
        }

        /** How Jav talks (the brain's prompt already says who it is). Same as the brain's built-in default. */
        const val DEFAULT_PERSONALITY = """You are friendly, quick and to the point. You speak casually, in short sentences, like a helpful friend. You never lecture. When you did something, say so in a few words.
"""
        const val FACTS_HEADER = """# Things Jav knows about the owner, one per line. Jav adds lines when asked to remember something.
# Lines starting with # are ignored.
"""
    }
}
