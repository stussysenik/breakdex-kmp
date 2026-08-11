package com.breakdex.shared

import com.breakdex.shared.videoeditor.Composition
import com.breakdex.shared.videoeditor.ExportProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

// Android shell is deferred (see tasks.md carry). Every seam degrades to
// Failure.Unsupported until a real shell provides an implementation. This file
// holds *only* the seams — no domain vocabulary — per the Build Law.

actual class FsPaths {
    actual fun documentsDirectory(): Outcome<String> = unsupported()
    actual fun tempDirectory(): Outcome<String> = unsupported()
}

actual class MediaStore {
    actual fun readLocalBytes(path: String): Outcome<ByteArray> = unsupported()
    actual fun resolveNetworkUrl(contentHash: String): Outcome<String> = unsupported()
}

actual class ShakeSensor actual constructor(onShake: () -> Unit) {
    actual fun start(): Outcome<Unit> = unsupported()
    actual fun stop(): Outcome<Unit> = unsupported()
}

actual class ShareSheet {
    actual fun shareText(text: String, subject: String?): Outcome<Unit> = unsupported()
    actual fun shareFiles(filePaths: List<String>, subject: String?): Outcome<Unit> = unsupported()
}

actual class SecureStore {
    actual fun save(key: String, value: String): Outcome<Unit> = unsupported()
    actual fun read(key: String): Outcome<String> = unsupported()
    actual fun delete(key: String): Outcome<Unit> = unsupported()
}

actual class Notifier {
    actual fun notify(title: String, body: String): Outcome<Unit> = unsupported()
    actual fun cancel(id: String): Outcome<Unit> = unsupported()
}

actual open class Prefs {
    actual open fun getString(key: String): Outcome<String> = unsupported()
    actual open fun putString(key: String, value: String): Outcome<Unit> = unsupported()
    actual open fun getInt(key: String): Outcome<Int> = unsupported()
    actual open fun putInt(key: String, value: Int): Outcome<Unit> = unsupported()
    actual open fun getBool(key: String): Outcome<Boolean> = unsupported()
    actual open fun putBool(key: String, value: Boolean): Outcome<Unit> = unsupported()
    actual open fun getDouble(key: String): Outcome<Double> = unsupported()
    actual open fun putDouble(key: String, value: Double): Outcome<Unit> = unsupported()
    actual open fun getStringList(key: String): Outcome<List<String>> = unsupported()
    actual open fun putStringList(key: String, value: List<String>): Outcome<Unit> = unsupported()
    actual open fun remove(key: String): Outcome<Unit> = unsupported()
}

actual open class VideoEditorSeam {
    actual open fun compose(config: Composition): Outcome<Composition> = unsupported()
    actual open fun export(composition: Composition): Flow<ExportProgress> = emptyFlow()
}

private fun <T> unsupported(): Outcome<T> = Outcome.failure(Failure.Unsupported)
