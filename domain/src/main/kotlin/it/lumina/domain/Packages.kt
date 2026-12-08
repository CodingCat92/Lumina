package it.lumina.domain

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import java.security.SecureRandom
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

val LuminaJson = Json { encodeDefaults = true; ignoreUnknownKeys = false }
object CredentialKdf {
    const val ITERATIONS = 600_000
    fun salt() = ByteArray(32).also { SecureRandom().nextBytes(it) }
    fun derive(secret: CharArray, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val spec = PBEKeySpec(secret, salt, iterations, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() }
    }
    fun verify(secret: CharArray, salt: ByteArray, expected: ByteArray) = MessageDigest.isEqual(derive(secret,salt),expected)
}
object ContentPackage {
    const val MAX_BYTES = 8 * 1024 * 1024
    fun write(adventure: Adventure): ByteArray {
        require(Validator.adventure(adventure).isEmpty()) { "Correggi gli errori prima di esportare." }
        val manifest = LuminaJson.encodeToString(PackageManifest(adventure=adventure)).toByteArray()
        require(manifest.size <= MAX_BYTES)
        val out=ByteArrayOutputStream()
        ZipOutputStream(out).use { it.putNextEntry(ZipEntry("manifest.json")); it.write(manifest); it.closeEntry() }
        return out.toByteArray()
    }
    fun read(bytes: ByteArray): Adventure {
        require(bytes.size <= MAX_BYTES) { "Pacchetto troppo grande." }
        var manifest: String? = null
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while(true) {
                val entry = zip.nextEntry ?: break
                require(entry.name == "manifest.json" && !entry.isDirectory && manifest == null) { "File inatteso, duplicato o percorso non sicuro." }
                val output = ByteArrayOutputStream()
                val buffer=ByteArray(8192)
                while(true) { val n=zip.read(buffer); if(n<0) break; require(output.size()+n<=MAX_BYTES) { "Contenuto decompresso troppo grande." }; output.write(buffer,0,n) }
                val data = output.toByteArray()
                require(data.size <= MAX_BYTES) { "Contenuto decompresso troppo grande." }
                manifest = data.toString(Charsets.UTF_8)
            }
        }
        val parsed = LuminaJson.decodeFromString<PackageManifest>(requireNotNull(manifest) { "Manifest mancante." })
        require(parsed.schema in 1..2 && parsed.kind == "content") { "Versione o tipo di pacchetto non supportato." }
        require(parsed.schema!=1 || parsed.adventure.missions.isEmpty()) { "Le missioni richiedono lo schema 2." }
        require(Validator.adventure(parsed.adventure).isEmpty()) { "Percorso non valido: ${Validator.adventure(parsed.adventure).joinToString()}" }
        return parsed.adventure
    }
}
object EncryptedBackup {
    private val magic = "LUMINAB1".toByteArray()
    fun encrypt(bytes: ByteArray, password: CharArray): ByteArray {
        require(password.size >= 12) { "Usa una passphrase di almeno 12 caratteri." }
        val salt=CredentialKdf.salt(); val iv=ByteArray(12).also { SecureRandom().nextBytes(it) }
        val key=CredentialKdf.derive(password,salt)
        return try {
            val c=Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,iv)); c.updateAAD(magic)
            magic + salt + iv + c.doFinal(bytes)
        } finally { key.fill(0) }
    }
    fun decrypt(bytes: ByteArray, password: CharArray): ByteArray {
        require(bytes.size in 68..(32*1024*1024) && bytes.copyOfRange(0,8).contentEquals(magic)) { "Backup non valido." }
        val key=CredentialKdf.derive(password,bytes.copyOfRange(8,40))
        return try {
            val c=Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE,SecretKeySpec(key,"AES"),GCMParameterSpec(128,bytes.copyOfRange(40,52))); c.updateAAD(magic)
            c.doFinal(bytes.copyOfRange(52,bytes.size))
        } finally { key.fill(0) }
    }
}
