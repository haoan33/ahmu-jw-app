package com.haoan.ahmujw.core.network

import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-128-CBC/PKCS7 helper matching `kjyy.ahmu.edu.cn` H5 `isCrypto` payload wrapping.
 * Key = `YYYYMMDD` + reversed(`YYYYMMDD`) (16 ASCII bytes); IV = fixed 16-byte literal.
 */
object KjyyCrypto {
    private const val IV_TEXT = "ZZWBKJ_ZHIHUAWEI"
    private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val SHANGHAI_ZONE: ZoneId = ZoneId.of("Asia/Shanghai")

    fun buildKey(date: LocalDate = LocalDate.now(SHANGHAI_ZONE)): String {
        val d = date.format(DATE_FMT)
        return d + d.reversed()
    }

    fun encrypt(plainJson: String, date: LocalDate = LocalDate.now(SHANGHAI_ZONE)): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        val keySpec = SecretKeySpec(buildKey(date).toByteArray(StandardCharsets.UTF_8), "AES")
        val ivSpec = IvParameterSpec(IV_TEXT.toByteArray(StandardCharsets.UTF_8))
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, ivSpec)
        val encrypted = cipher.doFinal(plainJson.toByteArray(StandardCharsets.UTF_8))
        return Base64.getEncoder().encodeToString(encrypted)
    }

    fun decrypt(base64Cipher: String, date: LocalDate = LocalDate.now(SHANGHAI_ZONE)): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        val keySpec = SecretKeySpec(buildKey(date).toByteArray(StandardCharsets.UTF_8), "AES")
        val ivSpec = IvParameterSpec(IV_TEXT.toByteArray(StandardCharsets.UTF_8))
        cipher.init(Cipher.DECRYPT_MODE, keySpec, ivSpec)
        val decoded = Base64.getDecoder().decode(base64Cipher.trim())
        return String(cipher.doFinal(decoded), StandardCharsets.UTF_8)
    }
}
