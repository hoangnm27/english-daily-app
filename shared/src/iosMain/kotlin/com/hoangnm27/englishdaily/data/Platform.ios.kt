package com.hoangnm27.englishdaily.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.CoreCrypto.CCKeyDerivationPBKDF
import platform.CoreCrypto.kCCPBKDF2
import platform.CoreCrypto.kCCPRFHmacAlgSHA256
import platform.Security.SecRandomCopyBytes
import platform.Security.kSecRandomDefault

actual val systemFileSystem: FileSystem = FileSystem.SYSTEM

@OptIn(ExperimentalForeignApi::class)
actual fun secureRandomBytes(n: Int): ByteArray = ByteArray(n).also { out ->
    out.usePinned { check(SecRandomCopyBytes(kSecRandomDefault, n.convert(), it.addressOf(0)) == 0) }
}

@OptIn(ExperimentalForeignApi::class, ExperimentalUnsignedTypes::class)
actual fun pbkdf2HmacSha256(password: ByteArray, salt: ByteArray, rounds: Int, keyBytes: Int): ByteArray {
    val out = ByteArray(keyBytes)
    // CommonCrypto takes the password as a C string; the PIN and recovery code are ASCII.
    val pw = password.decodeToString()
    salt.asUByteArray().usePinned { s ->
        out.asUByteArray().usePinned { o ->
            val rc = CCKeyDerivationPBKDF(
                kCCPBKDF2, pw, password.size.convert(),
                s.addressOf(0), salt.size.convert(),
                kCCPRFHmacAlgSHA256, rounds.convert(), o.addressOf(0), keyBytes.convert(),
            )
            check(rc == 0) { "PBKDF2 failed: $rc" }
        }
    }
    return out
}

/** One DataStore per file; [dir] is the app's documents directory. Same file layout as Android. */
object PrefsStores {
    private val map = HashMap<String, DataStore<Preferences>>()

    fun get(dir: String, name: String): DataStore<Preferences> = map.getOrPut(name) {
        PreferenceDataStoreFactory.createWithPath { "$dir/datastore/$name.preferences_pb".toPath() }
    }
}
