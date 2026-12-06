package app.yakmeogeotgae.platform

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** 암호문과 그때 쓴 IV. */
class Sealed(
    val iv: ByteArray,
    val cipherText: ByteArray,
)

/** 토큰을 암호화한다. 앱은 Keystore 키의 [AesGcmTokenCipher]를 쓴다(ADR-0010). */
interface TokenCipher {
    fun seal(plain: ByteArray): Sealed

    /** 풀지 못하면(키가 바뀜, 값이 망가짐) `GeneralSecurityException`을 던진다. */
    fun open(sealed: Sealed): ByteArray
}

/** AES-256-GCM. IV는 암호화할 때마다 새로 만든다. */
class AesGcmTokenCipher(
    private val key: () -> SecretKey,
) : TokenCipher {
    override fun seal(plain: ByteArray): Sealed {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return Sealed(iv = cipher.iv, cipherText = cipher.doFinal(plain))
    }

    override fun open(sealed: Sealed): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, sealed.iv))
        return cipher.doFinal(sealed.cipherText)
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}

/** Android Keystore의 토큰 키. 키는 기기 밖으로 나가지 않는다. */
object KeystoreKeys {
    private const val PROVIDER = "AndroidKeyStore"
    private const val TOKEN_KEY = "yak_token_key"
    private const val KEY_BITS = 256

    /** 토큰 키를 읽고, 없으면 만든다. */
    @Synchronized
    fun tokenKey(): SecretKey {
        val keyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (keyStore.getKey(TOKEN_KEY, null) as? SecretKey)?.let { return it }
        val spec =
            KeyGenParameterSpec
                .Builder(TOKEN_KEY, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            init(spec)
            generateKey()
        }
    }
}
