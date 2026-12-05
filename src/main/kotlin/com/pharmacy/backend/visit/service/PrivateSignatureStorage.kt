package com.pharmacy.backend.visit.service

import com.pharmacy.backend.common.error.BusinessException
import com.pharmacy.backend.common.error.ErrorCode
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermission
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.HexFormat
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

@Component
class PrivateSignatureStorage(
    @Value("\${pharmacy.signature-storage.root}") rootPath: String,
    @Value("\${pharmacy.signature-storage.encryption-key-base64}") encryptionKeyBase64: String,
) {
    private val root = Path.of(rootPath).toAbsolutePath().normalize()
    private val encryptionKey = SecretKeySpec(
        Base64.getDecoder().decode(encryptionKeyBase64).also {
            require(it.size == AES_KEY_BYTES) {
                "Signature storage encryption key must decode to 32 bytes"
            }
        },
        "AES",
    )
    private val secureRandom = SecureRandom()

    fun store(
        tenantId: UUID,
        visitSessionId: UUID,
        signatureData: String,
        expectedSha256: String,
    ): String {
        val bytes = signatureData.toByteArray(StandardCharsets.UTF_8)
        val actualSha256 = HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(bytes),
        )
        if (actualSha256 != expectedSha256.lowercase()) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val relativeKey = "private/signatures/$tenantId/$visitSessionId/$actualSha256.sig"
        val target = resolve(relativeKey)
        Files.createDirectories(target.parent)
        restrictDirectory(target.parent)
        if (Files.exists(target)) {
            if (!read(relativeKey).contentEquals(bytes)) {
                throw BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT)
            }
            return relativeKey
        }
        val temporary = Files.createTempFile(target.parent, ".signature-", ".tmp")
        try {
            Files.write(temporary, encrypt(relativeKey, bytes))
            restrictFile(temporary)
            Files.move(
                temporary,
                target,
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
            restrictFile(target)
        } finally {
            Files.deleteIfExists(temporary)
        }
        return relativeKey
    }

    fun read(relativeKey: String): ByteArray = decrypt(
        relativeKey,
        Files.readAllBytes(resolve(relativeKey)),
    )

    fun delete(relativeKey: String) {
        Files.deleteIfExists(resolve(relativeKey))
    }

    private fun encrypt(relativeKey: String, plainText: ByteArray): ByteArray {
        val nonce = ByteArray(GCM_NONCE_BYTES).also(secureRandom::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, encryptionKey, GCMParameterSpec(GCM_TAG_BITS, nonce))
        cipher.updateAAD(relativeKey.toByteArray(StandardCharsets.UTF_8))
        return byteArrayOf(STORAGE_VERSION) + nonce + cipher.doFinal(plainText)
    }

    private fun decrypt(relativeKey: String, stored: ByteArray): ByteArray {
        if (stored.size <= 1 + GCM_NONCE_BYTES || stored.first() != STORAGE_VERSION) {
            throw BusinessException(ErrorCode.INVALID_TRANSACTION_STATE)
        }
        val nonce = stored.copyOfRange(1, 1 + GCM_NONCE_BYTES)
        val encrypted = stored.copyOfRange(1 + GCM_NONCE_BYTES, stored.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, encryptionKey, GCMParameterSpec(GCM_TAG_BITS, nonce))
        cipher.updateAAD(relativeKey.toByteArray(StandardCharsets.UTF_8))
        return cipher.doFinal(encrypted)
    }

    private fun resolve(relativeKey: String): Path {
        val resolved = root.resolve(relativeKey).normalize()
        if (!resolved.startsWith(root)) {
            throw BusinessException(ErrorCode.ACCESS_DENIED)
        }
        return resolved
    }

    private fun restrictDirectory(path: Path) {
        runCatching {
            Files.setPosixFilePermissions(
                path,
                setOf(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE,
                    PosixFilePermission.OWNER_EXECUTE,
                ),
            )
        }
    }

    private fun restrictFile(path: Path) {
        runCatching {
            Files.setPosixFilePermissions(
                path,
                setOf(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE,
                ),
            )
        }
    }

    private companion object {
        const val AES_KEY_BYTES = 32
        const val GCM_NONCE_BYTES = 12
        const val GCM_TAG_BITS = 128
        const val STORAGE_VERSION: Byte = 1
    }
}
