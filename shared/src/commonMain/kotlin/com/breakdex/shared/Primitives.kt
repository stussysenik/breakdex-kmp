package com.breakdex.shared

import kotlin.experimental.and
import kotlin.experimental.or
import kotlin.random.Random

/**
 * Pure-Kotlin primitives with no platform dependency.
 *
 * These are deliberately NOT expect/actual: a UUID v4 and a SHA-256 are pure
 * functions of their inputs. Spreading them across three platform sourcesets
 * would triplicate identical logic for no benefit — and on wasmJs the obvious
 * platform crypto (SubtleCrypto) is async, so it cannot back a synchronous
 * [sha256] anyway. Pure logic also means deterministic, identical output on
 * every target, which is what content-addressing needs.
 *
 * Deviation from tasks.md "expect/actual" framing — noted there. The one
 * primitive that genuinely needs expect/actual is [AppClock]: the grep gate
 * (task 4.3) requires the real system-clock call to live in the actual, which
 * only expect/actual can express.
 */

private const val HEX = "0123456789abcdef"

/**
 * Encode raw bytes as lowercase hex.
 *
 * SHA-256 returns raw digest bytes; a content hash is the hex encoding of that
 * digest. Kept here (next to [sha256]) so content-addressing stays in one place.
 * Pure Kotlin (no String.format — JVM-only, unavailable in commonMain).
 */
fun ByteArray.toHex(): String = joinToString("") { b ->
    val v = b.toInt() and 0xFF
    "" + HEX[v ushr 4] + HEX[v and 0xF]
}

/** A random (version 4) UUID as the canonical 36-char hyphenated string. */
fun newUuid(): String {
    val bytes = Random.nextBytes(16)
    // version 4: bits 12-15 of time_hi_and_version = 0100
    bytes[6] = (bytes[6] and 0x0F.toByte()) or 0x40.toByte()
    // variant 1: bits 6-7 of clock_seq_hi_and_reserved = 10
    bytes[8] = (bytes[8] and 0x3F.toByte()) or 0x80.toByte()

    // Pure-Kotlin hex: String.format is JVM-only and unavailable in commonMain.
    val hex = bytes.joinToString("") { b ->
        val v = b.toInt() and 0xFF
        "" + HEX[v ushr 4] + HEX[v and 0xF]
    }
    return buildString(36) {
        append(hex, 0, 8); append('-')
        append(hex, 8, 12); append('-')
        append(hex, 12, 16); append('-')
        append(hex, 16, 20); append('-')
        append(hex, 20, 32)
    }
}

/**
 * SHA-256 digest of [input], as raw bytes.
 *
 * Pure Kotlin (see class note) so it runs identically on every target. Verified
 * against NIST CAVP known-answer vectors in [PrimitivesTest] — empty string,
 * "abc", and the two-block "abcdbcdec…" vector. If this ever drifts, that test
 * goes red before any content hash silently changes.
 */
fun sha256(input: ByteArray): ByteArray {
    // Initial hash values: first 32 bits of the fractional parts of the
    // square roots of the first 8 primes.
    var h0 = 0x6A09E667.toInt()
    var h1 = 0xBB67AE85.toInt()
    var h2 = 0x3C6EF372.toInt()
    var h3 = 0xA54FF53A.toInt()
    var h4 = 0x510E527F.toInt()
    var h5 = 0x9B05688C.toInt()
    var h6 = 0x1F83D9AB.toInt()
    var h7 = 0x5BE0CD19.toInt()

    // Round constants: first 32 bits of the fractional parts of the cube
    // roots of the first 64 primes.
    // Each constant carries .toInt(): values with the high bit set (e.g. 0x9BDC06A7)
    // exceed Int.MAX_VALUE, so Kotlin would otherwise infer Long and reject intArrayOf.
    val k = intArrayOf(
        0x428A2F98.toInt(), 0x71374491.toInt(), 0xB5C0FBCF.toInt(), 0xE9B5DBA5.toInt(),
        0x3956C25B.toInt(), 0x59F111F1.toInt(), 0x923F82A4.toInt(), 0xAB1C5ED5.toInt(),
        0xD807AA98.toInt(), 0x12835B01.toInt(), 0x243185BE.toInt(), 0x550C7DC3.toInt(),
        0x72BE5D74.toInt(), 0x80DEB1FE.toInt(), 0x9BDC06A7.toInt(), 0xC19BF174.toInt(),
        0xE49B69C1.toInt(), 0xEFBE4786.toInt(), 0x0FC19DC6.toInt(), 0x240CA1CC.toInt(),
        0x2DE92C6F.toInt(), 0x4A7484AA.toInt(), 0x5CB0A9DC.toInt(), 0x76F988DA.toInt(),
        0x983E5152.toInt(), 0xA831C66D.toInt(), 0xB00327C8.toInt(), 0xBF597FC7.toInt(),
        0xC6E00BF3.toInt(), 0xD5A79147.toInt(), 0x06CA6351.toInt(), 0x14292967.toInt(),
        0x27B70A85.toInt(), 0x2E1B2138.toInt(), 0x4D2C6DFC.toInt(), 0x53380D13.toInt(),
        0x650A7354.toInt(), 0x766A0ABB.toInt(), 0x81C2C92E.toInt(), 0x92722C85.toInt(),
        0xA2BFE8A1.toInt(), 0xA81A664B.toInt(), 0xC24B8B70.toInt(), 0xC76C51A3.toInt(),
        0xD192E819.toInt(), 0xD6990624.toInt(), 0xF40E3585.toInt(), 0x106AA070.toInt(),
        0x19A4C116.toInt(), 0x1E376C08.toInt(), 0x2748774C.toInt(), 0x34B0BCB5.toInt(),
        0x391C0CB3.toInt(), 0x4ED8AA4A.toInt(), 0x5B9CCA4F.toInt(), 0x682E6FF3.toInt(),
        0x748F82EE.toInt(), 0x78A5636F.toInt(), 0x84C87814.toInt(), 0x8CC70208.toInt(),
        0x90BEFFFA.toInt(), 0xA4506CEB.toInt(), 0xBEF9A3F7.toInt(), 0xC67178F2.toInt(),
    )

    fun Int.ror(n: Int) = (this ushr n) or (this shl (32 - n))

    // Padding: append 0x80, then zeros until length ≡ 56 (mod 64), then the
    // 64-bit big-endian message length in bits.
    val bitLen = input.size.toLong() * 8
    val padLen = ((input.size + 1 + 8 + 63) / 64) * 64
    val padded = ByteArray(padLen)
    input.copyInto(padded)
    padded[input.size] = 0x80.toByte()
    for (i in 0 until 8) {
        padded[padLen - 1 - i] = (bitLen shr (8 * i)).toByte()
    }

    val w = IntArray(64)
    for (block in padded.indices step 64) {
        for (i in 0 until 16) {
            val o = block + i * 4
            w[i] = ((padded[o].toInt() and 0xFF) shl 24) or
                ((padded[o + 1].toInt() and 0xFF) shl 16) or
                ((padded[o + 2].toInt() and 0xFF) shl 8) or
                (padded[o + 3].toInt() and 0xFF)
        }
        for (i in 16 until 64) {
            val s0 = w[i - 15].ror(7) xor w[i - 15].ror(18) xor (w[i - 15] ushr 3)
            val s1 = w[i - 2].ror(17) xor w[i - 2].ror(19) xor (w[i - 2] ushr 10)
            w[i] = w[i - 16] + s0 + w[i - 7] + s1
        }

        var a = h0; var b = h1; var c = h2; var d = h3
        var e = h4; var f = h5; var g = h6; var h = h7

        for (i in 0 until 64) {
            val S1 = e.ror(6) xor e.ror(11) xor e.ror(25)
            val ch = (e and f) xor (e.inv() and g)
            val t1 = h + S1 + ch + k[i] + w[i]
            val S0 = a.ror(2) xor a.ror(13) xor a.ror(22)
            val maj = (a and b) xor (a and c) xor (b and c)
            val t2 = S0 + maj

            h = g; g = f; f = e; e = d + t1
            d = c; c = b; b = a; a = t1 + t2
        }

        h0 += a; h1 += b; h2 += c; h3 += d
        h4 += e; h5 += f; h6 += g; h7 += h
    }

    val out = ByteArray(32)
    fun wordToBytes(value: Int, offset: Int) {
        out[offset] = (value shr 24).toByte()
        out[offset + 1] = (value shr 16).toByte()
        out[offset + 2] = (value shr 8).toByte()
        out[offset + 3] = value.toByte()
    }
    wordToBytes(h0, 0); wordToBytes(h1, 4); wordToBytes(h2, 8); wordToBytes(h3, 12)
    wordToBytes(h4, 16); wordToBytes(h5, 20); wordToBytes(h6, 24); wordToBytes(h7, 28)
    return out
}
