package com.breakdex.shared

import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Kernel task 4.1 — seam interfaces.
 *
 * No shell backs any seam yet (shells deferred — see tasks.md carry), so every
 * actual must degrade to [Failure.Unsupported] instead of throwing or faking
 * success. That is the closed-failure law at the boundary: a capability with no
 * backing on this platform fails *visibly*.
 *
 * What is verified here: invoking every operation on every seam returns an
 * [Outcome] whose failure is exactly `Failure.Unsupported`, and none of them
 * throws. The web actual is the representative target (the same bodies back
 * android/ios, but wasmJsBrowserTest is the cheapest executing target and the
 * spec calls it out explicitly).
 *
 * **NOT PROVEN:** the exact native mapping on a real device — this proves the
 * *degradation contract*, not a real filesystem/share-sheet/accelerometer. Those
 * come when a shell supplies a real actual.
 */
class SeamsTest {

    private fun assertUnsupported(label: String, outcome: Outcome<*>) {
        assertTrue(
            outcome is Outcome.Failed && outcome.error is Failure.Unsupported,
            "$label: expected Failure.Unsupported, got $outcome",
        )
    }

    @Test fun fsPathsDegrades() {
        val fs = FsPaths()
        assertUnsupported("documentsDirectory", fs.documentsDirectory())
        assertUnsupported("tempDirectory", fs.tempDirectory())
    }

    @Test fun mediaStoreDegrades() {
        val media = MediaStore()
        assertUnsupported("readLocalBytes", media.readLocalBytes("/x"))
        assertUnsupported("resolveNetworkUrl", media.resolveNetworkUrl("hash"))
    }

    @Test fun shakeSensorDegrades() {
        val sensor = ShakeSensor(onShake = {})
        assertUnsupported("start", sensor.start())
        assertUnsupported("stop", sensor.stop())
    }

    @Test fun shareSheetDegrades() {
        val share = ShareSheet()
        assertUnsupported("shareText", share.shareText("hi"))
        assertUnsupported("shareFiles", share.shareFiles(listOf("/x")))
    }

    @Test fun secureStoreDegrades() {
        val store = SecureStore()
        assertUnsupported("save", store.save("k", "v"))
        assertUnsupported("read", store.read("k"))
        assertUnsupported("delete", store.delete("k"))
    }

    @Test fun notifierDegrades() {
        val notifier = Notifier()
        assertUnsupported("notify", notifier.notify("t", "b"))
        assertUnsupported("cancel", notifier.cancel("1"))
    }

    @Test fun prefsDegrades() {
        val prefs = Prefs()
        assertUnsupported("getString", prefs.getString("k"))
        assertUnsupported("putString", prefs.putString("k", "v"))
        assertUnsupported("getInt", prefs.getInt("k"))
        assertUnsupported("putInt", prefs.putInt("k", 1))
        assertUnsupported("getBool", prefs.getBool("k"))
        assertUnsupported("putBool", prefs.putBool("k", true))
        assertUnsupported("getDouble", prefs.getDouble("k"))
        assertUnsupported("putDouble", prefs.putDouble("k", 1.0))
        assertUnsupported("getStringList", prefs.getStringList("k"))
        assertUnsupported("putStringList", prefs.putStringList("k", listOf("v")))
        assertUnsupported("remove", prefs.remove("k"))
    }
}
