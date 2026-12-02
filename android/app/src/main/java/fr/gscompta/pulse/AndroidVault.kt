package fr.gscompta.pulse

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import fr.gscompta.pulse.core.State
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Coffre à double clé :
 *  - clé de données (DEK) aléatoire 256 bits, chiffre l’état (AES-256-GCM) ;
 *  - la DEK est enveloppée par une clé dérivée de la phrase de passe (PBKDF2-HMAC-SHA256, 600 000 itérations) ;
 *  - le fichier entier est re-chiffré par une clé AES de l’Android Keystore (matérielle si disponible, non exportable).
 * Copier le fichier sur un autre appareil ne suffit donc pas : il faut à la fois cet appareil et la phrase de passe.
 */
class AndroidVault(private val ctx: Context) {
    private val file = File(ctx.noBackupFilesDir, "pulselock.vault")
    private val prefs = ctx.getSharedPreferences("pulselock.guard", Context.MODE_PRIVATE)
    private val rnd = SecureRandom()
    private var dek: ByteArray? = null
    private var envelope: JSONObject? = null

    val exists get() = file.exists()

    // ---------- primitives ----------
    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun unb64(s: String) = Base64.decode(s, Base64.NO_WRAP)
    private fun bytes(n: Int) = ByteArray(n).also { rnd.nextBytes(it) }
    private fun gcm(mode: Int, key: SecretKey, iv: ByteArray?, data: ByteArray, aad: String): Pair<ByteArray, ByteArray> {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        if (iv == null) c.init(mode, key) else c.init(mode, key, GCMParameterSpec(128, iv))
        c.updateAAD(aad.toByteArray())
        return c.iv to c.doFinal(data)
    }
    private fun seal(key: SecretKey, data: ByteArray, aad: String): JSONObject { val iv = bytes(12); val (_, ct) = gcm(Cipher.ENCRYPT_MODE, key, iv, data, aad); return JSONObject().put("iv", b64(iv)).put("ct", b64(ct)) }
    private fun open(key: SecretKey, box: JSONObject, aad: String) = gcm(Cipher.DECRYPT_MODE, key, unb64(box.getString("iv")), unb64(box.getString("ct")), aad).second
    fun derive(pass: String, salt: ByteArray, iter: Int): SecretKey {
        val chars = pass.toCharArray(); val spec = PBEKeySpec(chars, salt, iter, 256)
        try { return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES") }
        finally { spec.clearPassword(); chars.fill('\u0000') }
    }
    private fun deviceKey(create: Boolean): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        check(create) { "Clé de l’appareil introuvable : le coffre ne peut pas être ouvert sur cet appareil." }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        return g.generateKey()
    }
    private fun writeOuter(inner: JSONObject) {
        val (iv, ct) = gcm(Cipher.ENCRYPT_MODE, deviceKey(true), null, inner.toString().toByteArray(), "pulselock-outer-v1")
        val tmp = File(file.path + ".tmp")
        tmp.writeText(JSONObject().put("v", 1).put("iv", b64(iv)).put("ct", b64(ct)).toString())
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }
    private fun readOuter(): JSONObject { val o = JSONObject(file.readText()); return JSONObject(String(open(deviceKey(false), o, "pulselock-outer-v1"))) }

    // ---------- cycle de vie ----------
    suspend fun create(pass: String, initial: State) = withContext(Dispatchers.Default) {
        require(pass.length >= 12) { "12 caractères minimum." }
        check(!exists) { "Un coffre existe déjà sur cet appareil." }
        val salt = bytes(16); val key = bytes(32)
        envelope = JSONObject().put("salt", b64(salt)).put("iter", ITER).put("dek", seal(derive(pass, salt, ITER), key, "pulselock-dek-v1"))
        dek = key
        persist(initial)
    }
    suspend fun unlock(pass: String): State = withContext(Dispatchers.Default) {
        val wait = prefs.getLong("until", 0) - System.currentTimeMillis()
        if (wait > 0) throw IllegalStateException("Trop d’essais. Réessayez dans ${wait / 1000 + 1} s.")
        val inner = readOuter()
        val key = try { open(derive(pass, unb64(inner.getString("salt")), inner.getInt("iter")), inner.getJSONObject("dek"), "pulselock-dek-v1") }
        catch (e: javax.crypto.AEADBadTagException) {
            val n = prefs.getInt("fails", 0) + 1
            val ed = prefs.edit().putInt("fails", n); if (n >= 5) ed.putLong("until", System.currentTimeMillis() + 30_000L * (1L shl minOf(n - 5, 10)))
            ed.commit()
            throw IllegalArgumentException(if (n >= 5) "Phrase de passe incorrecte. Verrouillage ${30 * (1 shl minOf(n - 5, 10))} s." else "Phrase de passe incorrecte ($n/5).")
        }
        prefs.edit().putInt("fails", 0).putLong("until", 0).commit()
        dek = key; envelope = JSONObject().put("salt", inner.getString("salt")).put("iter", inner.getInt("iter")).put("dek", inner.getJSONObject("dek"))
        State.fromJson(String(open(SecretKeySpec(key, "AES"), inner.getJSONObject("data"), "pulselock-data-v1")))
    }
    @Synchronized fun persist(s: State) {
        val key = dek ?: return; val env = envelope ?: return
        writeOuter(JSONObject(env.toString()).put("data", seal(SecretKeySpec(key, "AES"), s.toJson().toByteArray(), "pulselock-data-v1")))
    }
    fun lock() { dek?.fill(0); dek = null; envelope = null }
    fun wipe() {
        lock(); file.delete(); prefs.edit().clear().commit()
        runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS) }
    }

    // ---------- sauvegarde exportable (phrase de passe distincte, indépendante de l’appareil) ----------
    fun exportBytes(s: State, pass: String): ByteArray {
        val salt = bytes(16)
        return JSONObject().put("format", "PULSELOCK-ANDROID-BACKUP").put("v", 1).put("kdf", "PBKDF2-SHA256").put("iter", ITER).put("salt", b64(salt))
            .put("box", seal(derive(pass, salt, ITER), s.toJson().toByteArray(), "pulselock-backup-v1")).toString().toByteArray()
    }
    fun importBytes(b: ByteArray, pass: String): State {
        val o = try { JSONObject(String(b)) } catch (e: Exception) { throw IllegalArgumentException("Fichier illisible.") }
        require(o.optString("format") == "PULSELOCK-ANDROID-BACKUP") { "Ce fichier n’est pas une sauvegarde PulseLock Android." }
        val pt = try { open(derive(pass, unb64(o.getString("salt")), o.getInt("iter")), o.getJSONObject("box"), "pulselock-backup-v1") }
        catch (e: Exception) { throw IllegalArgumentException("Phrase de passe incorrecte ou fichier altéré.") }
        return State.fromJson(String(pt))
    }

    companion object { const val ITER = 600_000; private const val ALIAS = "pulselock_device_v1" }
}
