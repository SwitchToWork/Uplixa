package com.uplixam3e.net

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Wormhole's encryption and torrent format, ported from the protocol's reference client.
 *
 * Fixed by the protocol:
 *  · HKDF-SHA256 with the labels "authentication", "metadata", "Content-Encoding: aes128gcm\0" and
 *    "Content-Encoding: nonce\0"
 *  · file data in RFC 8188 aes128gcm records (64 KiB, 16-byte tag)
 *  · metadata (the torrent) AES-128-GCM with a 16-byte nonce prepended
 *  · the torrent is bencoded; the info hash is SHA-1 of its info dict
 */
object WormholeCrypto {
    const val KEY_LEN = 16
    const val NONCE_LEN = 12
    const val TAG_LEN = 16
    const val RECORD_SIZE = 64 * 1024

    private val rng = SecureRandom()

    /* ------------------------------------------------------------------ keys */

    fun hkdf(
        ikm: ByteArray,
        salt: ByteArray?,
        info: ByteArray,
        length: Int,
    ): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        val realSalt = if (salt == null || salt.isEmpty()) ByteArray(32) else salt
        mac.init(SecretKeySpec(realSalt, "HmacSHA256"))
        val prk = mac.doFinal(ikm)

        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        mac.update(info)
        mac.update(1)
        val okm = mac.doFinal()
        val out = ByteArray(length)
        System.arraycopy(okm, 0, out, 0, minOf(length, okm.size))
        return out
    }

    fun authToken(
        master: ByteArray,
        salt: ByteArray,
    ): ByteArray = hkdf(master, salt, "authentication".toByteArray(Charsets.UTF_8), KEY_LEN)

    fun metaKey(
        master: ByteArray,
        salt: ByteArray,
    ): ByteArray = hkdf(master, salt, "metadata".toByteArray(Charsets.UTF_8), KEY_LEN)

    fun contentKey(
        master: ByteArray,
        salt: ByteArray,
    ): ByteArray = hkdf(master, salt, "Content-Encoding: aes128gcm\u0000".toByteArray(Charsets.UTF_8), KEY_LEN)

    fun nonceBase(
        master: ByteArray,
        salt: ByteArray,
    ): ByteArray = hkdf(master, salt, "Content-Encoding: nonce\u0000".toByteArray(Charsets.UTF_8), NONCE_LEN)

    /* --------------------------------------------------------------- AES-GCM */

    fun gcm(
        key: ByteArray,
        nonce: ByteArray,
        input: ByteArray,
        encrypt: Boolean,
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(TAG_LEN * 8, nonce),
        )
        return cipher.doFinal(input)
    }

    fun encryptMeta(
        metaKey: ByteArray,
        plain: ByteArray,
    ): ByteArray {
        val iv = ByteArray(KEY_LEN)
        rng.nextBytes(iv)
        val cipherText = gcm(metaKey, iv, plain, true)
        return iv + cipherText
    }

    fun decryptMeta(
        metaKey: ByteArray,
        encrypted: ByteArray,
    ): ByteArray {
        val iv = encrypted.copyOfRange(0, KEY_LEN)
        val cipherText = encrypted.copyOfRange(KEY_LEN, encrypted.size)
        return gcm(metaKey, iv, cipherText, false)
    }

    /* ---------------------------------------------------- RFC 8188 streaming */

    private fun recordNonce(
        nonceBase: ByteArray,
        sequence: Long,
    ): ByteArray {
        val nonce = nonceBase.copyOf()
        val offset = nonce.size - 4
        var current = 0L
        for (i in 0 until 4) {
            current = (current shl 8) or (nonce[offset + i].toLong() and 0xFF)
        }
        val xored = current xor sequence
        for (i in 0 until 4) {
            nonce[offset + i] = ((xored shr (24 - 8 * i)) and 0xFF).toByte()
        }
        return nonce
    }

    /** Encrypts a whole stream to [out]; returns the per-stream salt written in the header. */
    fun encryptStream(
        input: InputStream,
        out: OutputStream,
        master: ByteArray,
        recordSize: Int,
        onBytes: (Long) -> Unit = {},
    ): ByteArray {
        val streamSalt = ByteArray(KEY_LEN)
        rng.nextBytes(streamSalt)
        val key = contentKey(master, streamSalt)
        val nonce = nonceBase(master, streamSalt)

        val maxPlain = recordSize - TAG_LEN - 1

        out.write(streamSalt)
        out.write(
            byteArrayOf(
                (recordSize ushr 24).toByte(),
                (recordSize ushr 16).toByte(),
                (recordSize ushr 8).toByte(),
                recordSize.toByte(),
                0,
            ),
        )

        val buffer = ByteArray(maxPlain)
        var sequence = 0L
        var total = 0L
        while (true) {
            val n = readFully(input, buffer, maxPlain)
            val last = n < maxPlain
            val plain = ByteArray(n + 1)
            System.arraycopy(buffer, 0, plain, 0, n)
            plain[n] = if (last) 2 else 1 // RFC 8188 delimiter
            out.write(gcm(key, recordNonce(nonce, sequence), plain, true))
            sequence++
            total += n
            onBytes(total)
            if (last) break
        }
        out.flush()
        return streamSalt
    }

    private fun readFully(
        input: InputStream,
        buffer: ByteArray,
        length: Int,
    ): Int {
        var offset = 0
        while (offset < length) {
            val n = input.read(buffer, offset, length - offset)
            if (n < 0) break
            offset += n
        }
        return offset
    }

    /* --------------------------------------------------------------- bencode */

    fun bStr(bytes: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        write(bytes.size.toString().toByteArray(Charsets.UTF_8))
        write(':'.code)
        write(bytes)
    }.toByteArray()

    fun bStr(text: String): ByteArray = bStr(text.toByteArray(Charsets.UTF_8))

    fun bInt(value: Long): ByteArray = "i${value}e".toByteArray(Charsets.UTF_8)

    fun bDict(
        keys: List<String>,
        values: List<ByteArray>,
    ): ByteArray = ByteArrayOutputStream().apply {
        write('d'.code)
        keys.forEachIndexed { index, key ->
            write(bStr(key))
            write(values[index])
        }
        write('e'.code)
    }.toByteArray()

    fun bList(items: List<ByteArray>): ByteArray = ByteArrayOutputStream().apply {
        write('l'.code)
        items.forEach { write(it) }
        write('e'.code)
    }.toByteArray()

    /* --------------------------------------------------------------- torrent */

    fun torrentInfo(
        name: String,
        length: Long,
        pieceLength: Int,
        pieces: ByteArray,
        nonceHex: String,
    ): ByteArray =
        bDict(
            listOf("length", "name", "nonce", "piece length", "pieces", "private"),
            listOf(
                bInt(length),
                bStr(name),
                bStr(nonceHex),
                bInt(pieceLength.toLong()),
                bStr(pieces),
                bInt(1),
            ),
        )

    fun torrent(infoDict: ByteArray): ByteArray =
        bDict(
            listOf("announce", "announce-list", "created by", "creation date", "info", "private", "url-list"),
            listOf(
                bStr("wss://wormhole.app/websocket"),
                bList(listOf(bList(listOf(bStr("wss://wormhole.app/websocket"))))),
                bStr("WebTorrent/0108"),
                bInt(System.currentTimeMillis() / 1000L),
                infoDict,
                bInt(1),
                bList(emptyList()),
            ),
        )

    /* --------------------------------------------------------------- helpers */

    fun sha1(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-1").digest(bytes)

    fun hex(bytes: ByteArray): String {
        val builder = StringBuilder(bytes.size * 2)
        bytes.forEach { builder.append(String.format(Locale.US, "%02x", it.toInt() and 0xFF)) }
        return builder.toString()
    }

    fun b64(bytes: ByteArray): String =
        android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)

    fun b64url(bytes: ByteArray): String =
        android.util.Base64.encodeToString(
            bytes,
            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING,
        )

    fun random(size: Int): ByteArray {
        val bytes = ByteArray(size)
        rng.nextBytes(bytes)
        return bytes
    }

    /** WebTorrent's piece-length rule. */
    fun pieceLength(length: Long): Int {
        val base: Long
        if (length < 1024) {
            base = 16384
        } else {
            val kb = length / 1024.0
            val exponent = Math.floor(Math.log(kb) / Math.log(2.0) + 0.5).toInt()
            base = maxOf(16384L, 1L shl exponent)
        }
        var min = minOf(length, 5_000_000L)
        min = ((min + 16383) / 16384) * 16384
        return maxOf(base, min).toInt()
    }

    /** SHA-1 of every piece of the encrypted file, concatenated. */
    fun pieceHashes(
        file: java.io.File,
        pieceLength: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        java.io.FileInputStream(file).use { input ->
            val buffer = ByteArray(pieceLength)
            while (true) {
                var offset = 0
                while (offset < pieceLength) {
                    val n = input.read(buffer, offset, pieceLength - offset)
                    if (n < 0) break
                    offset += n
                }
                if (offset == 0) break
                out.write(sha1(buffer.copyOfRange(0, offset)))
                if (offset < pieceLength) break
            }
        }
        return out.toByteArray()
    }

    /** The rounded MB figure Wormhole expects in the metadata. */
    fun roundSizeMb(size: Long): Int {
        val mb = size / 1_000_000.0
        var scaling = 1L
        var q = Math.round(mb)
        while (q > 100) {
            scaling *= 10
            q = Math.round(mb / scaling)
        }
        return (q * scaling).toInt()
    }
}
