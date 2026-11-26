package com.example.explit.utils

import java.security.SecureRandom

object InviteCodeGenerator {
    private const val ALLOWED_CHARS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
    private const val CODE_LENGTH = 6
    private val random = SecureRandom()

    fun generate(): String {
        return buildString(CODE_LENGTH) {
            repeat(CODE_LENGTH) {
                append(ALLOWED_CHARS[random.nextInt(ALLOWED_CHARS.length)])
            }
        }
    }
}