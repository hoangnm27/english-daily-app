package com.hoangnm27.englishdaily.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path

/** Who a profile is for. Kids get their own home screen, content and daily time limit. */
enum class AgeGroup(val labelVi: String, val defaultLimitMin: Int) {
    ADULT("Người lớn", 0),
    KID_3_5("Bé 3-5 tuổi", 15),
    KID_6_8("Bé 6-8 tuổi", 20),
    KID_9_12("Bé 9-12 tuổi", 30);

    val isKid get() = this != ADULT

    /** Story band in assets/kids/stories.json. */
    val band get() = when (this) { KID_3_5 -> "3-5"; KID_6_8 -> "6-8"; KID_9_12 -> "9-12"; ADULT -> "" }
}

@Serializable
data class LearnerProfile(
    val id: Int,
    val name: String,
    val age: AgeGroup = AgeGroup.ADULT,
    /** Emoji code points, e.g. "1F98A" (fox); see [Emoji]. Kept as hex so files stay plain ASCII. */
    val avatar: String = "1F98A",
    /** Minutes a kid may use the app per day before a parent has to unlock it; 0 = no limit. */
    val dailyLimitMin: Int = age.defaultLimitMin,
    val createdAt: Long = nowMillis(),
) {
    /**
     * Where this profile's progress lives. Profile 1 keeps the file names of the single-profile app, so
     * updating from 2.x moves no data at all.
     */
    val dbName get() = if (id == 1) "english-daily.db" else "english-daily-p$id.db"
    val prefsName get() = if (id == 1) "profile" else "profile-p$id"
}

@Serializable
data class ProfilesState(
    val profiles: List<LearnerProfile>,
    val activeId: Int,
    /** Parent PIN (PBKDF2), asked before an adult profile or the parent area is opened from a kid profile. */
    val pinHash: String? = null,
    val pinSalt: String? = null,
    /** One-time recovery code shown when the PIN is set, stored hashed; resets a forgotten PIN. */
    val recoveryHash: String? = null,
    /** Ids are never reused, so a new profile can never pick up a deleted one's files. */
    val nextId: Int = 2,
) {
    val active: LearnerProfile get() = profiles.firstOrNull { it.id == activeId } ?: profiles.first()
    val hasPin get() = pinHash != null
}

/**
 * The list of profiles, the active one and the parent PIN, kept in one small JSON file next to the
 * databases. Written atomically (temp file, then rename) so a crash cannot leave it half written.
 */
class ProfileStore(private val file: Path, private val fs: FileSystem = systemFileSystem) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Mutex()
    private val _state = MutableStateFlow(load())
    val state: StateFlow<ProfilesState> = _state.asStateFlow()

    private fun load(): ProfilesState {
        val text = runCatching { fs.read(file) { readUtf8() } }.getOrNull()
        val parsed = text?.let { runCatching { json.decodeFromString(ProfilesState.serializer(), it) }.getOrNull() }
        if (parsed != null && parsed.profiles.isNotEmpty()) return parsed
        // First start after the update (or a fresh install): the existing learner becomes profile 1.
        return ProfilesState(profiles = listOf(LearnerProfile(id = 1, name = "", avatar = "1F98A")), activeId = 1)
    }

    private fun save(s: ProfilesState) {
        file.parent?.let { fs.createDirectories(it) }
        val tmp = file.parent!!.resolve(file.name + ".tmp")
        fs.write(tmp) { writeUtf8(json.encodeToString(ProfilesState.serializer(), s)) }
        try {
            fs.atomicMove(tmp, file)
        } catch (e: okio.IOException) {
            // Same fallback as before the move: replace the file, then rename.
            fs.delete(file)
            fs.atomicMove(tmp, file)
        }
        _state.value = s
    }

    suspend fun update(block: (ProfilesState) -> ProfilesState) = lock.withLock { save(block(_state.value)) }

    suspend fun add(name: String, age: AgeGroup, avatar: String): LearnerProfile = lock.withLock {
        val s = _state.value
        val id = maxOf(s.nextId, s.profiles.maxOf { it.id } + 1)
        val p = LearnerProfile(id = id, name = name.trim(), age = age, avatar = avatar)
        save(s.copy(profiles = s.profiles + p, nextId = id + 1))
        p
    }

    /** Gives profile [id] the display name [name] (trimmed); a blank name or an unchanged one writes nothing. */
    suspend fun rename(id: Int, name: String) = lock.withLock {
        val n = name.trim()
        val s = _state.value
        if (n.isNotEmpty() && s.profiles.any { it.id == id && it.name != n }) {
            save(s.copy(profiles = s.profiles.map { if (it.id == id) it.copy(name = n) else it }))
        }
    }

    /**
     * Fills every blank name in the list from [storedName], the name that profile's own settings hold. Onboarding and Settings
     * used to save the name only in the settings, so the adult showed as "Bạn" in the kids' parent area. Runs once per start; a
     * name that is already there is never touched.
     */
    suspend fun repairBlankNames(storedName: suspend (LearnerProfile) -> String) {
        _state.value.profiles.filter { it.name.isBlank() }.forEach { rename(it.id, storedName(it)) }
    }

    /** Keeps the list's name of profile [id] equal to the name the learner saves in that profile's settings ([names]). */
    suspend fun followName(id: Int, names: kotlinx.coroutines.flow.Flow<String>) {
        names.collect { rename(id, it) }
    }

    suspend fun setActive(id: Int) = update { s -> if (s.profiles.any { it.id == id }) s.copy(activeId = id) else s }

    /** Removes a profile from the list. The caller deletes its files. Profile 1 and the active one stay. */
    suspend fun remove(id: Int) = update { s ->
        if (id == 1 || id == s.activeId) s else s.copy(profiles = s.profiles.filterNot { it.id == id })
    }

    /** Sets a new PIN and returns the recovery code to show once. */
    suspend fun setPin(pin: String): String {
        val code = Pin.newRecoveryCode()
        val salt = Pin.newSalt()
        update { it.copy(pinHash = Pin.hash(pin, salt), pinSalt = salt, recoveryHash = Pin.hash(Pin.normalizeCode(code), salt)) }
        return code
    }

    suspend fun clearPin() = update { it.copy(pinHash = null, pinSalt = null, recoveryHash = null) }

    fun checkPin(pin: String): Boolean {
        val s = _state.value
        val salt = s.pinSalt ?: return true
        return Pin.hash(pin, salt) == s.pinHash
    }

    fun checkRecovery(code: String): Boolean {
        val s = _state.value
        val salt = s.pinSalt ?: return false
        return Pin.hash(Pin.normalizeCode(code), salt) == s.recoveryHash
    }
}

/** PIN hashing: PBKDF2-HMAC-SHA256 with a random salt, so the file never holds the PIN itself. */
object Pin {
    private const val ROUNDS = 20_000

    fun isValid(pin: String) = pin.length in 4..8 && pin.all { it.isDigit() }

    fun newSalt(): String = secureRandomBytes(16).toHex()

    fun hash(secret: String, salt: String): String =
        pbkdf2HmacSha256(secret.encodeToByteArray(), salt.encodeToByteArray(), ROUNDS, 32).toHex()

    private fun ByteArray.toHex() = joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

    /** Ten letters and digits in two groups, without look-alikes (0/O, 1/I/L). Example: K7MQ4-XR9TB. */
    fun newRecoveryCode(): String {
        val abc = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        // Rejection sampling keeps every letter equally likely.
        val s = buildString {
            while (length < 10) for (b in secureRandomBytes(16)) {
                val v = b.toInt() and 0xff
                if (v < 256 - 256 % abc.length && length < 10) append(abc[v % abc.length])
            }
        }
        return s.take(5) + "-" + s.drop(5)
    }

    fun normalizeCode(code: String) = code.uppercase().filter { it.isLetterOrDigit() }
}

/** Emoji written as hex code points ("1F98A", or "1F469-200D-1F3EB" for sequences) turned into text. */
object Emoji {
    fun of(cp: String): String = cp.split('-', ' ').filter { it.isNotBlank() }
        .joinToString("") { codePoint(it.toInt(16)) }

    private fun codePoint(cp: Int): String {
        require(cp in 0..0x10FFFF && cp !in 0xD800..0xDFFF) { "Not a Unicode scalar value: $cp" }
        if (cp < 0x10000) return cp.toChar().toString()
        val v = cp - 0x10000
        return charArrayOf((0xD800 + (v shr 10)).toChar(), (0xDC00 + (v and 0x3FF)).toChar()).concatToString()
    }
}
