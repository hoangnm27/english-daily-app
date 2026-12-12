package com.hoangnm27.englishdaily.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import okio.FileSystem
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

actual val systemFileSystem: FileSystem = FileSystem.SYSTEM

private val random = SecureRandom()

actual fun secureRandomBytes(n: Int): ByteArray = ByteArray(n).also { random.nextBytes(it) }

// The PIN and recovery code are ASCII, so the chars handed to PBEKeySpec are the same bytes as before the move.
actual fun pbkdf2HmacSha256(password: ByteArray, salt: ByteArray, rounds: Int, keyBytes: Int): ByteArray {
    val spec = PBEKeySpec(password.decodeToString().toCharArray(), salt, rounds, keyBytes * 8)
    return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
}

/**
 * One DataStore per file for the whole process (DataStore forbids two instances on one file).
 * "profile" is the file the single-profile app used, so profile 1 keeps its settings.
 */
object PrefsStores {
    private val map = HashMap<String, DataStore<Preferences>>()

    @Synchronized
    fun get(context: Context, name: String): DataStore<Preferences> = map.getOrPut(name) {
        PreferenceDataStoreFactory.create { context.applicationContext.preferencesDataStoreFile(name) }
    }
}
