package jav.knowledge

import jav.dcm.ActionException
import jav.dcm.Capability
import jav.dcm.act
import jav.dcm.result
import jav.dcm.str
import jav.dcm.strOrNull

/**
 * What the proxy (and through it the brains) can ask:
 *   knowledge.get {hash}       → {"unchanged": true} when the caller already has this version, else the whole copy
 *                                {hash, personality, facts, updatedAt} (the proxy's GET /knowledge?hash= uses it)
 *   knowledge.remember {fact}  → adds a fact ("Jav, remember that my cat is called Star")
 *   knowledge.forget {fact}    → removes the facts that contain this text
 *   knowledge.list             → the facts
 *   knowledge.set {personality?, facts?}  → replaces them (the owner's Customize page; hidden from the model)
 */
class KnowledgeCapability(private val store: KnowledgeStore) :
    Capability("knowledge", "Knowledge & personality", "Who Jav is and what it knows about the owner, shared by every brain") {
    override val actions = mapOf(
        "get" to act { a ->
            store.reloadIfChanged()
            val k = store.snapshot.value
            if (a.strOrNull("hash") == k.hash) result("unchanged" to true, "hash" to k.hash)
            else result("hash" to k.hash, "personality" to k.personality, "facts" to k.facts, "updatedAt" to k.updatedAt)
        },
        "remember" to act { a ->
            val fact = a.str("fact")
            val added = try { store.remember(fact) } catch (e: IllegalArgumentException) { throw ActionException(e.message ?: "bad fact") }
            result("remembered" to added, "already" to !added, "facts" to store.snapshot.value.facts.size)
        },
        "forget" to act { a ->
            val removed = try { store.forget(a.str("fact")) } catch (e: IllegalArgumentException) { throw ActionException(e.message ?: "bad fact") }
            if (removed.isEmpty()) throw ActionException("no fact matches \"${a.str("fact")}\"")
            result("forgot" to removed)
        },
        "list" to act { _ -> store.reloadIfChanged(); result("facts" to store.snapshot.value.facts) },
        "set" to act { a ->
            a.strOrNull("personality")?.let { require(it.isNotBlank()) { "empty personality" }; store.setPersonality(it) }
            (a["facts"] as? kotlinx.serialization.json.JsonArray)?.let { arr ->
                store.setFacts(arr.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content })
            }
            val k = store.snapshot.value
            result("hash" to k.hash, "facts" to k.facts.size)
        },
    )
}
