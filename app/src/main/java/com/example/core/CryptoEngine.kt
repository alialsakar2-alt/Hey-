package com.example.core

import android.content.Context
import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object CryptoEngine {
    private const val PREFS_NAME = "zynk_e2ee_keys"
    private const val PBKDF2_ITERATIONS = 12000
    private const val KEY_LENGTH_BITS = 256
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    fun hashSecret(secret: String): String {
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val hash = factory.generateSecret(spec).encoded
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(hash, Base64.NO_WRAP)
        return "$saltB64$$hashB64"
    }

    fun verifySecret(secret: String, storedHash: String): Boolean {
        val parts = storedHash.split("$")
        if (parts.size != 2) return false
        return try {
            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val expected = Base64.decode(parts[1], Base64.NO_WRAP)
            val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val actual = factory.generateSecret(spec).encoded
            MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    fun ensureDeviceIdentityKeys(context: Context, uid: String): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existingPub = prefs.getString("pub_$uid", null)
        val existingPriv = prefs.getString("priv_$uid", null)
        if (!existingPub.isNullOrBlank() && !existingPriv.isNullOrBlank()) {
            return existingPub
        }
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        val pair = kpg.generateKeyPair()
        val pubB64 = Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP)
        val privB64 = Base64.encodeToString(pair.private.encoded, Base64.NO_WRAP)
        prefs.edit()
            .putString("pub_$uid", pubB64)
            .putString("priv_$uid", privB64)
            .apply()
        return pubB64
    }

    private fun getPrivateKey(context: Context, uid: String): PrivateKey? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val privB64 = prefs.getString("priv_$uid", null) ?: return null
        val bytes = Base64.decode(privB64, Base64.NO_WRAP)
        return KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(bytes))
    }

    private fun deriveSharedAesKey(
        context: Context,
        myUid: String,
        peerPublicKeyBase64: String,
        chatId: String
    ): SecretKeySpec {
        val myPriv = getPrivateKey(context, myUid)
        if (myPriv != null && peerPublicKeyBase64.isNotBlank()) {
            try {
                val pubBytes = Base64.decode(peerPublicKeyBase64, Base64.NO_WRAP)
                val peerPub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(pubBytes))
                val ka = KeyAgreement.getInstance("ECDH")
                ka.init(myPriv)
                ka.doPhase(peerPub, true)
                val sharedSecret = ka.generateSecret()
                val digest = MessageDigest.getInstance("SHA-256")
                digest.update(sharedSecret)
                digest.update(chatId.toByteArray(Charsets.UTF_8))
                return SecretKeySpec(digest.digest(), "AES")
            } catch (_: Exception) {
                // Fall back to deterministic chat key if peer hasn't published an EC key yet
            }
        }
        val fallbackDigest = MessageDigest.getInstance("SHA-256")
            .digest("ZYNK_E2EE_$chatId".toByteArray(Charsets.UTF_8))
        return SecretKeySpec(fallbackDigest, "AES")
    }

    fun encryptMessage(
        context: Context,
        myUid: String,
        peerPublicKeyBase64: String,
        chatId: String,
        plaintext: String
    ): Pair<String, String> {
        val key = deriveSharedAesKey(context, myUid, peerPublicKeyBase64, chatId)
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(encrypted, Base64.NO_WRAP) to Base64.encodeToString(iv, Base64.NO_WRAP)
    }

    fun decryptMessage(
        context: Context,
        myUid: String,
        peerPublicKeyBase64: String,
        chatId: String,
        ciphertextB64: String,
        ivB64: String
    ): String {
        return try {
            val key = deriveSharedAesKey(context, myUid, peerPublicKeyBase64, chatId)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plainBytes = cipher.doFinal(Base64.decode(ciphertextB64, Base64.NO_WRAP))
            String(plainBytes, Charsets.UTF_8)
        } catch (_: Exception) {
            "[Encrypted Message]"
        }
    }

    fun computeSafetyNumber(myPubKey: String, peerPubKey: String, myZynkId: String, peerZynkId: String): String {
        val sorted = listOf("$myZynkId:$myPubKey", "$peerZynkId:$peerPubKey").sorted()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(sorted.joinToString("|").toByteArray(Charsets.UTF_8))
        val digits = buildString {
            for (i in 0 until 20) {
                val b = digest[i].toInt() and 0xFF
                append((b % 100).toString().padStart(2, '0'))
                if ((i + 1) % 2 == 0 && i < 19) append(" ")
            }
        }
        return digits.take(47)
    }
}
