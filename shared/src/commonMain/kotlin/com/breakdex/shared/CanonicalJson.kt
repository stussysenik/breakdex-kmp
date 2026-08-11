package com.breakdex.shared

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Canonical JSON encoding for protocol payloads.
 *
 * "Canonical" means byte-stable: the same value always serializes to the same
 * bytes. That is what content-addressing (SHA-256 of a payload) and the
 * fixture round-trip gate (task 2.3) require. Stability is achieved by:
 *  - compact output (no pretty-print, no trailing whitespace),
 *  - encodeDefaults on (every field present — explicit nulls policy),
 *  - keys sorted alphabetically for every map / object.
 *
 * Field order for data classes is declaration order, which is already stable;
 * the variable part is maps, which [sortedMapSerializer] sorts by key.
 */
object CanonicalJson {
    val json = Json {
        encodeDefaults = true
        prettyPrint = false
    }

    inline fun <reified T> encodeToString(value: T): String =
        json.encodeToString(value)

    fun <T> encodeToString(serializer: SerializationStrategy<T>, value: T): String =
        json.encodeToString(serializer, value)

    inline fun <reified T> decodeFromString(string: String): T =
        json.decodeFromString(string)

    fun <T> decodeFromString(deserializer: DeserializationStrategy<T>, string: String): T =
        json.decodeFromString(deserializer, string)
}

/**
 * Serializes a `Map<String, V>` with keys in sorted (alphabetical) order, so
 * the output is independent of insertion order. This is the difference between
 * "valid JSON" and "canonical JSON" — two maps with the same entries but
 * different insertion orders produce byte-identical output.
 */
class SortedMapSerializer<V>(valueSerializer: kotlinx.serialization.KSerializer<V>) :
    kotlinx.serialization.KSerializer<Map<String, V>> {

    private val mapSerializer = MapSerializer(String.serializer(), valueSerializer)
    override val descriptor: SerialDescriptor = mapSerializer.descriptor

    override fun serialize(encoder: Encoder, value: Map<String, V>) {
        // MapSerializer iterates the map's entries in iteration order. There is
        // no common-stdlib SortedMap (toSortedMap is JVM-only), so we rebuild the
        // map with entries inserted in sorted key order — a LinkedHashMap yields
        // them that way, making output independent of insertion order.
        val sorted = value.entries
            .sortedBy { it.key }
            .associate { it.key to it.value }
        encoder.encodeSerializableValue(mapSerializer, sorted)
    }

    override fun deserialize(decoder: Decoder): Map<String, V> =
        decoder.decodeSerializableValue(mapSerializer)
}

/**
 * Re-encodes any [JsonElement] with every object's keys sorted recursively.
 * Used by the fixture round-trip gate (task 2.3) so that decoding a fixture and
 * re-encoding it yields the identical bytes regardless of source key order.
 */
fun canonicalize(element: JsonElement): JsonElement = when (element) {
    is JsonObject -> JsonObject(
        element.entries
            .sortedBy { it.key }
            .associate { it.key to canonicalize(it.value) }
    )
    else -> element
}
