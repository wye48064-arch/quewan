package io.legado.app.utils

import java.io.InputStream
import java.security.MessageDigest

/**
 * 将字符串转化为MD5
 *
 * 1A-1：原版用 hutool `DigestUtil.digester("MD5").digestHex()`，此处改用 JDK MessageDigest
 * （输出一致：32 位小写十六进制），以去掉 hutool 依赖；如后续引入 hutool 可整文件还原。
 */
@Suppress("unused")
object MD5Utils {

    fun md5Encode(str: String?): String {
        val digest = MessageDigest.getInstance("MD5")
        return digest.digest((str ?: "").toByteArray(Charsets.UTF_8)).toHex()
    }

    fun md5Encode(inputStream: InputStream): String {
        val digest = MessageDigest.getInstance("MD5")
        val buffer = ByteArray(8192)
        while (true) {
            val len = inputStream.read(buffer)
            if (len <= 0) break
            digest.update(buffer, 0, len)
        }
        return digest.digest().toHex()
    }

    fun md5Encode16(str: String): String {
        var reStr = md5Encode(str)
        reStr = reStr.substring(8, 24)
        return reStr
    }

    private fun ByteArray.toHex(): String {
        val sb = StringBuilder(size * 2)
        for (b in this) {
            sb.append(HEX[(b.toInt() shr 4) and 0x0f])
            sb.append(HEX[b.toInt() and 0x0f])
        }
        return sb.toString()
    }

    private const val HEX = "0123456789abcdef"
}
