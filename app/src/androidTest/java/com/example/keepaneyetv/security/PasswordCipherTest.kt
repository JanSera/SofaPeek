package com.example.keepaneyetv.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.security.KeyStore
import javax.crypto.KeyGenerator
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.runner.RunWith
import org.junit.Test

@RunWith(AndroidJUnit4::class)
class PasswordCipherTest {
    private val cipher = PasswordCipher()

    @Test
    fun roundTripAscii() {
        assertEquals("secret123", cipher.decrypt(cipher.encrypt("secret123")))
    }

    @Test
    fun roundTripEmpty() {
        assertEquals("", cipher.decrypt(cipher.encrypt("")))
    }

    @Test
    fun roundTripSpecialAndNonAscii() {
        val p = "p@ss:w/rd%žluťoučký"
        assertEquals(p, cipher.decrypt(cipher.encrypt(p)))
    }

    @Test
    fun twoEncryptionsDiffer() {
        assertNotEquals(cipher.encrypt("same"), cipher.encrypt("same"))
    }

    @Test
    fun flippedByteGivesNull() {
        val bytes = Base64.getDecoder().decode(cipher.encrypt("secret"))
        bytes[bytes.size - 1] = (bytes[bytes.size - 1].toInt() xor 1).toByte()
        assertNull(cipher.decrypt(Base64.getEncoder().encodeToString(bytes)))
    }

    @Test
    fun garbageGivesNull() {
        assertNull(cipher.decrypt("***not base64***"))
        assertNull(cipher.decrypt(""))
        assertNull(cipher.decrypt(Base64.getEncoder().encodeToString(ByteArray(5))))
    }

    @Test
    fun deletedKeyGivesNullThenRecovers() {
        val old = cipher.encrypt("old")
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            .deleteEntry(PasswordCipher.ALIAS)
        assertNull(cipher.decrypt(old))
        assertEquals("new", cipher.decrypt(cipher.encrypt("new")))
    }

    @Test
    fun incompatibleKeyUnderAliasIsReplacedOnEncrypt() {
        // Closest to a corrupt entry: the alias holds an AES key that GCM cannot use (CBC only).
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(PasswordCipher.ALIAS)
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(PasswordCipher.ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_CBC)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_PKCS7)
                    .setKeySize(128)
                    .build()
            )
        }.generateKey()
        assertEquals("after", cipher.decrypt(cipher.encrypt("after")))
    }
}
