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
    const val MAX_PACKAGE = 24 * 1024 * 1024
    data class Contents(val course: Adventure, val images: Map<String,ByteArray>)

    fun write(adventure: Adventure, images: Map<String,ByteArray> = emptyMap()): ByteArray {
        require(Validator.adventure(adventure).isEmpty()) { "Correggi gli errori prima di esportare." }
        val course = adventure.forStudents()
        require(images.keys == course.pictureIds()) { "Controlla le immagini associate al percorso." }
        val manifest = LuminaJson.encodeToString(PackageManifest(
            schema=if (images.isEmpty()) 2 else 3, adventure=course
        )).toByteArray()
        require(manifest.size <= MAX_BYTES) { "Manifest troppo grande." }
        require(images.values.sumOf { it.size.toLong() } + manifest.size <= MAX_PACKAGE) { "Il percorso supera 24 MiB. Riduci le immagini." }
        val out=ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun put(name: String, data: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
            put("manifest.json", manifest)
            for ((id,data) in images) {
                require(data.size in 1..PictureAssets.MAX_BYTES && id == PictureAssets.id(data)) { "Immagine non valida." }
                put("images/$id", data)
            }
        }
        require(out.size() <= MAX_PACKAGE) { "Il pacchetto supera 24 MiB." }
        return out.toByteArray()
    }

    fun read(bytes: ByteArray): Adventure = unpack(bytes).course

    fun unpack(bytes: ByteArray): Contents {
        require(bytes.size <= MAX_PACKAGE) { "Pacchetto troppo grande." }
        var manifest: String? = null
        val images = mutableMapOf<String,ByteArray>()
        var expanded = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while(true) {
                val entry = zip.nextEntry ?: break
                val id = entry.name.removePrefix("images/")
                val image = entry.name.startsWith("images/") && PictureAssets.digest.matches(id)
                require(!entry.isDirectory && (if(image) id !in images else entry.name == "manifest.json" && manifest == null)) {
                    "File inatteso, duplicato o percorso non sicuro."
                }
                val limit = if(image) PictureAssets.MAX_BYTES else MAX_BYTES
                val output = ByteArrayOutputStream()
                val buffer=ByteArray(8192)
                while(true) {
                    val n=zip.read(buffer)
                    if(n<0) break
                    expanded += n
                    require(output.size()+n <= limit && expanded <= MAX_PACKAGE) { "Contenuto decompresso troppo grande." }
                    output.write(buffer,0,n)
                }
                val data = output.toByteArray()
                if(image) {
                    require(data.isNotEmpty() && id == PictureAssets.id(data)) { "Immagine danneggiata." }
                    images[id] = data
                } else manifest = data.toString(Charsets.UTF_8)
            }
        }
        val parsed = LuminaJson.decodeFromString<PackageManifest>(requireNotNull(manifest) { "Manifest mancante." })
        require(parsed.schema in 1..3 && parsed.kind == "content") { "Versione o tipo di pacchetto non supportato." }
        require(parsed.schema!=1 || parsed.adventure.missions.isEmpty()) { "Le missioni richiedono lo schema 2." }
        require(parsed.schema==3 || parsed.adventure.allPictures().isEmpty()) { "Le immagini richiedono lo schema 3." }
        require(Validator.adventure(parsed.adventure).isEmpty()) { "Percorso non valido: ${Validator.adventure(parsed.adventure).joinToString()}" }
        val course = parsed.adventure.forStudents()
        require(images.keys == course.pictureIds()) { "Le immagini del pacchetto non corrispondono al percorso." }
        return Contents(course, images)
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
