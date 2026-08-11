package com.breakdex.shared

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime

/**
 * Kernel task 2.2 — primitives: AppClock, UUID, SHA-256, canonical JSON.
 *
 * SHA-256 is verified against NIST CAVP known-answer vectors. If the pure-Kotlin
 * implementation ever drifts, this test goes red before any content hash
 * silently changes.
 */
class PrimitivesTest {

    // Pure-Kotlin hex: String.format is JVM-only and unavailable in commonMain.
    private fun hex(bytes: ByteArray): String {
        val hexChars = "0123456789abcdef"
        return bytes.joinToString("") { b ->
            val v = b.toInt() and 0xFF
            "" + hexChars[v ushr 4] + hexChars[v and 0xF]
        }
    }

    // ---- SHA-256 known-answer vectors (NIST CAVP) ----

    @Test
    fun sha256Empty() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            hex(sha256(byteArrayOf())),
        )
    }

    @Test
    fun sha256Abc() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            hex(sha256("abc".encodeToByteArray())),
        )
    }

    @Test
    fun sha256TwoBlocks() {
        // 448-bit message — exercises the multi-block padding path.
        val msg = "abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq".encodeToByteArray()
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            hex(sha256(msg)),
        )
    }

    @Test
    fun sha256Deterministic() {
        val msg = "breakdex".encodeToByteArray()
        assertEquals(hex(sha256(msg)), hex(sha256(msg)))
    }

    // ---- UUID v4 ----

    @Test
    fun uuidFormatAndVersion() {
        val u = newUuid()
        // 8-4-4-4-12 hyphenated form.
        assertEquals(36, u.length)
        assertEquals("-", u[8].toString())
        assertEquals("-", u[13].toString())
        assertEquals("-", u[18].toString())
        assertEquals("-", u[23].toString())
        // version 4 → char at index 14 is '4'
        assertEquals('4', u[14])
        // variant 1 → char at index 19 is one of 8,9,a,b
        assertTrue(u[19] in setOf('8', '9', 'a', 'b'), "variant char was ${u[19]}")
        // hex-only outside hyphens
        val compact = u.replace("-", "")
        assertTrue(compact.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun uuidUnique() {
        val a = newUuid()
        val b = newUuid()
        assertNotEquals(a, b)
    }

    // ---- Canonical JSON ----

    @Serializable
    data class Sample(val name: String, val age: Int, val note: String? = null)

    @Test
    fun canonicalDataClassStable() {
        val s = Sample("ada", 30, note = null)
        // Two encodes → identical bytes (explicit null, declaration order).
        assertEquals(CanonicalJson.encodeToString(s), CanonicalJson.encodeToString(s))
        assertTrue(CanonicalJson.encodeToString(s).contains("\"note\":null"))
    }

    @Test
    fun canonicalMapSortedByKey() {
        val serializer = SortedMapSerializer<Int>(Int.serializer())
        val backward = mapOf("z" to 1, "a" to 2, "m" to 3)
        val forward = mapOf("a" to 2, "m" to 3, "z" to 1)
        // Same entries, different insertion order → identical canonical bytes.
        assertEquals(
            CanonicalJson.encodeToString(serializer, backward),
            CanonicalJson.encodeToString(serializer, forward),
        )
        // And the keys actually come out sorted.
        assertEquals("""{"a":2,"m":3,"z":1}""", CanonicalJson.encodeToString(serializer, backward))
    }

    @Test
    fun canonicalizeReordersObjectKeys() {
        val parsed = CanonicalJson.json.parseToJsonElement("""{"z":1,"a":{"d":4,"c":3}}""")
        val canonical = canonicalize(parsed)
        assertEquals("""{"a":{"c":3,"d":4},"z":1}""", canonical.toString())
    }

    // ---- AppClock ----

    @OptIn(ExperimentalTime::class)
    @Test
    fun clockFixedIsReproducible() {
        val fixed = Instant.parse("2026-08-10T12:00:00Z")
        val clock = AppClock.fixed(fixed)
        assertEquals(fixed, clock.now())
        assertEquals(fixed, clock.now()) // still the same — pinned
    }

    @OptIn(ExperimentalTime::class)
    @Test
    fun clockSystemTicks() {
        val clock = AppClock.system()
        val a = clock.now()
        val b = clock.now()
        assertTrue(b >= a, "system clock should not go backwards")
    }
}
