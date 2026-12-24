package io.github.pravbeseda.grandtap.config

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Keeps the settings in [file]. A home screen that crashes locks the user out, so an unusable file means the defaults. */
class ConfigStore(
    file: File,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val store =
        DataStoreFactory.create(
            serializer = ConfigSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { LauncherConfig() },
            scope = scope,
        ) { file }

    val config: Flow<LauncherConfig> =
        store.data.catch { failure -> if (failure is IOException) emit(LauncherConfig()) else throw failure }

    /** Returns what is now in the file; fails with an [IOException] when it could not be saved. */
    suspend fun update(change: (LauncherConfig) -> LauncherConfig): LauncherConfig = store.updateData { change(it) }
}

private object ConfigSerializer : Serializer<LauncherConfig> {
    private val json =
        Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

    override val defaultValue = LauncherConfig()

    override suspend fun readFrom(input: InputStream): LauncherConfig =
        try {
            json.decodeFromString(input.readBytes().decodeToString())
        } catch (invalid: IllegalArgumentException) {
            throw CorruptionException("The settings file cannot be parsed", invalid)
        }

    override suspend fun writeTo(
        t: LauncherConfig,
        output: OutputStream,
    ) = output.write(json.encodeToString(t).encodeToByteArray())
}
