package it.lumina.domain
import org.junit.Test
import kotlin.test.*
import java.io.ByteArrayOutputStream
import java.util.zip.*
class PackageTest {
    @Test fun `content package round trips`() { val a=Demo.adventure(); assertEquals(a,ContentPackage.read(ContentPackage.write(a))) }
    @Test fun `zip traversal rejected`() { val out=ByteArrayOutputStream(); ZipOutputStream(out).use { it.putNextEntry(ZipEntry("../manifest.json")); it.write("{}".toByteArray()); it.closeEntry() }; assertFails { ContentPackage.read(out.toByteArray()) } }
    @Test fun `oversized decompressed manifest rejected`() { val out=ByteArrayOutputStream(); ZipOutputStream(out).use { it.putNextEntry(ZipEntry("manifest.json")); it.write(ByteArray(ContentPackage.MAX_BYTES+1)); it.closeEntry() }; assertFails { ContentPackage.read(out.toByteArray()) } }
    @Test fun `missing manifest rejected`() { assertFails { ContentPackage.read(byteArrayOf()) } }
    @Test fun `unknown schema rejected`() { val out=ByteArrayOutputStream(); ZipOutputStream(out).use { it.putNextEntry(ZipEntry("manifest.json")); it.write("{\"schema\":999}".toByteArray()); it.closeEntry() }; assertFails { ContentPackage.read(out.toByteArray()) } }
    @Test fun `PIN verifier rejects incorrect PIN and uses distinct salts`() { val a=CredentialKdf.salt(); val b=CredentialKdf.salt(); assertFalse(a.contentEquals(b)); val hash=CredentialKdf.derive("137924".toCharArray(),a); assertTrue(CredentialKdf.verify("137924".toCharArray(),a,hash)); assertFalse(CredentialKdf.verify("137925".toCharArray(),a,hash)) }
    @Test fun `backup encryption round trip and tampering rejection`() { val password="a long sample passphrase".toCharArray(); val data="profile history".toByteArray(); val encrypted=EncryptedBackup.encrypt(data,password); assertContentEquals(data,EncryptedBackup.decrypt(encrypted,password)); encrypted[encrypted.lastIndex]=(encrypted.last().toInt() xor 1).toByte(); assertFails { EncryptedBackup.decrypt(encrypted,password) } }
    @Test fun `backup rejects incorrect passphrase`() { val data=EncryptedBackup.encrypt("secret".toByteArray(),"long passphrase 1".toCharArray()); assertFails { EncryptedBackup.decrypt(data,"long passphrase 2".toCharArray()) } }
    @Test fun `backup rejects weak passphrase`() { assertFails { EncryptedBackup.encrypt(byteArrayOf(1),"short".toCharArray()) } }
}
