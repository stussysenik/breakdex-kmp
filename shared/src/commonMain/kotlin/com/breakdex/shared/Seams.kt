package com.breakdex.shared

import com.breakdex.shared.videoeditor.Composition
import com.breakdex.shared.videoeditor.ExportProgress
import kotlinx.coroutines.flow.Flow

/**
 * The platform seams: the only boundary at which the shared core may ask the
 * outside world for something.
 *
 * Every seam is an [expect] class; each platform sourceset provides an [actual].
 * Today no shell ships a real implementation (shells are deferred — see tasks.md
 * carry), so every actual fails every operation with [Failure.Unsupported]. That
 * is the closed-failure law applied to seams: a capability that has no backing on
 * this platform degrades *visibly* instead of throwing or faking success. When a
 * shell implements a seam for real, it replaces exactly that platform's actual.
 *
 * The vocabulary comes from the Flutter ancestor's `core/platform` layer so the
 * names match the product, not an abstraction we invented:
 *  - [FsPaths]      ← native_paths / app_storage_paths (documents + temp dirs)
 *  - [MediaStore]   ← native_media (local bytes + network-playback URL)
 *  - [ShakeSensor]  ← shake_detector / swing_detector (accelerometer gesture)
 *  - [ShareSheet]   ← native_share_sheet (share text / files)
 *  - [SecureStore]  ← (no ancestor equivalent) secure key-value for tokens
 *  - [Notifier]     ← (no ancestor equivalent) local due-card reminders
 *  - [Prefs]        ← shared_preferences (primitive key-value; the only
 *                      non-DB persistence the core is allowed)
 *
 * All operations return [Outcome]: exceptions never cross a seam. A transition or
 * module that needs a seam receives it by constructor injection (see [Machine]),
 * never by touching these classes directly from commonMain.
 */

/**
 * Primitive key-value store — the KMP mirror of Flutter's SharedPreferences.
 *
 * This is the only non-database persistence the shared core is allowed: it holds
 * user-tunable settings (FSRS parameters, app mode, theme, …). Every typed
 * setting object reads/writes through this seam, so the domain layer never sees a
 * platform prefs API. A typed object falls back to its ancestor default when a
 * key is absent ([Failure.NotFound]) — that is the fresh-install path.
 *
 * A read returns [Outcome.Success] with the value when the key is present,
 * [Failure.NotFound] when it is absent (a normal, non-exceptional condition — it
 * is how a fresh install is detected), and [Failure.Unsupported] when the seam
 * has no backing on this platform. Writes that need a real store return
 * [Failure.Unsupported] until a shell provides an actual.
 */
// open (not final) so tests can subclass a fake in commonTest — the only reason
// it isn't final. Shells still receive it by injection, never by subclassing.
expect open class Prefs() {
    open fun getString(key: String): Outcome<String>
    open fun putString(key: String, value: String): Outcome<Unit>
    open fun getInt(key: String): Outcome<Int>
    open fun putInt(key: String, value: Int): Outcome<Unit>
    open fun getBool(key: String): Outcome<Boolean>
    open fun putBool(key: String, value: Boolean): Outcome<Unit>
    open fun getDouble(key: String): Outcome<Double>
    open fun putDouble(key: String, value: Double): Outcome<Unit>
    open fun getStringList(key: String): Outcome<List<String>>
    open fun putStringList(key: String, value: List<String>): Outcome<Unit>
    open fun remove(key: String): Outcome<Unit>
}

/** Filesystem directories — a native-only concept (web has no documents dir). */
expect class FsPaths() {
    fun documentsDirectory(): Outcome<String>
    fun tempDirectory(): Outcome<String>
}

/** Local media bytes + resolution of a content hash to a network-playback URL. */
expect class MediaStore() {
    fun readLocalBytes(path: String): Outcome<ByteArray>
    fun resolveNetworkUrl(contentHash: String): Outcome<String>
}

/**
 * Accelerometer gesture detection. [onShake] fires when the device crosses the
 * gesture threshold; [start]/[stop] control listening. The concrete threshold
 * and window live behind the seam — the core only decides *what* to do on shake.
 */
expect class ShakeSensor(onShake: () -> Unit) {
    fun start(): Outcome<Unit>
    fun stop(): Outcome<Unit>
}

/** System share sheet — text or a list of file paths, with an optional subject. */
expect class ShareSheet() {
    fun shareText(text: String, subject: String? = null): Outcome<Unit>
    fun shareFiles(filePaths: List<String>, subject: String? = null): Outcome<Unit>
}

/** Secure key-value storage for tokens/credentials (Keychain on iOS, etc.). */
expect class SecureStore() {
    fun save(key: String, value: String): Outcome<Unit>
    fun read(key: String): Outcome<String>
    fun delete(key: String): Outcome<Unit>
}

/** Local notifications — due-card reminders the ancestor never built. */
expect class Notifier() {
    fun notify(title: String, body: String): Outcome<Unit>
    fun cancel(id: String): Outcome<Unit>
}

/**
 * Video-editor seam (video-editor spec req 1). The only boundary at which the
 * shared core composes and exports a clip.
 *
 * [compose] builds a [Composition] from [config]; on a real platform this
 * resolves the source media and validates the edit is renderable, returning a
 * [Failure] if it is not. [export] renders that composition to a new
 * content-addressed asset, emitting an honest [ExportProgress] flow. Export is
 * *additive*: it writes a new asset (new hash) and never modifies the source
 * bytes — the original hash stays resolvable until normal cleanup retires it.
 *
 * The seam consumes the same MediaStore handles the capture/drill flows produce
 * — no new media pipeline.
 *
 * `expect open class` so tests can subclass a fake in commonTest (the only
 * reason it isn't final). Shells still receive it by injection. Every platform
 * actual without a composition engine degrades to [Failure.Unsupported] (spec
 * req 8) instead of throwing or faking success.
 */
expect open class VideoEditorSeam() {
    open fun compose(config: Composition): Outcome<Composition>
    open fun export(composition: Composition): Flow<ExportProgress>
}
