package com.example.data

import com.example.models.UsernameValidationError
import com.example.models.UsernameValidationResult
import java.util.Locale

object UsernameValidator {
    private val ALLOWED_PATTERN = Regex("^[a-zA-Z0-9_]+$")
    const val MIN_LENGTH = 3
    const val MAX_LENGTH = 20

    fun normalize(input: String): String = input.trim().lowercase(Locale.ROOT)

    fun validate(input: String): UsernameValidationResult {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return UsernameValidationResult.Invalid(UsernameValidationError.EMPTY)
        }
        if (trimmed.length < MIN_LENGTH || trimmed.length > MAX_LENGTH) {
            return UsernameValidationResult.Invalid(UsernameValidationError.INVALID_LENGTH)
        }
        if (!ALLOWED_PATTERN.matches(trimmed)) {
            return UsernameValidationResult.Invalid(UsernameValidationError.INVALID_CHARACTERS)
        }
        return UsernameValidationResult.Valid(
            raw = trimmed,
            normalizedLower = trimmed.lowercase(Locale.ROOT)
        )
    }
}
