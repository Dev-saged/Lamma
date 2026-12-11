package com.devsaged.lamma.domain.validation

/** A single problem found while validating an entry. Never saved silently. */
data class ValidationIssue(
    val code: String,
    /** Arabic message (default UI language). */
    val messageAr: String,
    val messageEn: String,
    /** How the player fixes it, Arabic. */
    val fixHintAr: String,
    val fixHintEn: String,
    val severity: Severity = Severity.ERROR,
) {
    enum class Severity { ERROR, WARNING }
}

data class ValidationResult(val issues: List<ValidationIssue>) {
    val isValid: Boolean get() = issues.none { it.severity == ValidationIssue.Severity.ERROR }
    val errors: List<ValidationIssue> get() = issues.filter { it.severity == ValidationIssue.Severity.ERROR }
    val warnings: List<ValidationIssue> get() = issues.filter { it.severity == ValidationIssue.Severity.WARNING }

    companion object {
        val OK = ValidationResult(emptyList())
        fun of(vararg issues: ValidationIssue) = ValidationResult(issues.toList())
        fun combine(vararg results: ValidationResult) =
            ValidationResult(results.flatMap { it.issues })
    }
}

fun issue(code: String, ar: String, en: String, fixAr: String, fixEn: String) =
    ValidationIssue(code, ar, en, fixAr, fixEn)
