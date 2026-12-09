package com.mskaraoglu.passwordvault.autofill

import android.app.assist.AssistStructure
import android.text.InputType
import android.view.View
import android.view.autofill.AutofillId

data class ParsedAutofillFields(
    val usernameId: AutofillId? = null,
    val passwordId: AutofillId? = null,
    val usernameValue: String = "",
    val passwordValue: String = "",
    val webDomain: String? = null,
    val packageName: String = ""
) {
    val hasFillableFields: Boolean
        get() = usernameId != null || passwordId != null
}

/**
 * Android AssistStructure ağacını tarayarak kullanıcı adı/e-posta ve şifre alanlarını
 * ile hedef uygulama / web alan adını tespit eder.
 */
object AutofillFieldParser {

    private val USERNAME_KEYWORDS = listOf(
        "user", "username", "email", "e-mail", "eposta", "mail",
        "login", "account", "kullanici", "hesap", "tc", "musteri"
    )

    private val PASSWORD_KEYWORDS = listOf(
        "pass", "password", "passwd", "pwd", "sifre", "şifre", "parola", "pin"
    )

    fun parse(structure: AssistStructure): ParsedAutofillFields {
        var usernameId: AutofillId? = null
        var passwordId: AutofillId? = null
        var usernameVal = ""
        var passwordVal = ""
        var webDomain: String? = null
        val packageName = structure.activityComponent?.packageName.orEmpty()

        fun traverse(node: AssistStructure.ViewNode) {
            if (webDomain.isNullOrBlank() && !node.webDomain.isNullOrBlank()) {
                webDomain = node.webDomain
            }

            val autofillId = node.autofillId
            if (autofillId != null && node.autofillType != View.AUTOFILL_TYPE_NONE) {
                val hints = node.autofillHints?.map { it.lowercase() }.orEmpty()
                val idEntry = node.idEntry?.lowercase().orEmpty()
                val hintText = node.hint?.lowercase().orEmpty()
                val textValue = node.autofillValue?.takeIf { it.isText }?.textValue?.toString().orEmpty()
                val inputType = node.inputType
                val variation = inputType and InputType.TYPE_MASK_VARIATION
                val inputClass = inputType and InputType.TYPE_MASK_CLASS

                val isPassword = hints.any { it.contains(View.AUTOFILL_HINT_PASSWORD) || it.contains("password") } ||
                    (inputClass == InputType.TYPE_CLASS_TEXT && (
                        variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                        variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                        variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    )) ||
                    (inputClass == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) ||
                    PASSWORD_KEYWORDS.any { idEntry.contains(it) || hintText.contains(it) }

                val isUsername = !isPassword && (
                    hints.any {
                        it.contains(View.AUTOFILL_HINT_USERNAME) ||
                            it.contains(View.AUTOFILL_HINT_EMAIL_ADDRESS) ||
                            it.contains("email") ||
                            it.contains("user")
                    } ||
                        (inputClass == InputType.TYPE_CLASS_TEXT && (
                            variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                            variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                        )) ||
                        USERNAME_KEYWORDS.any { idEntry.contains(it) || hintText.contains(it) }
                    )

                if (isPassword && passwordId == null) {
                    passwordId = autofillId
                    passwordVal = textValue
                } else if (isUsername && usernameId == null) {
                    usernameId = autofillId
                    usernameVal = textValue
                }
            }

            for (i in 0 until node.childCount) {
                traverse(node.getChildAt(i))
            }
        }

        for (i in 0 until structure.windowNodeCount) {
            val root = structure.getWindowNodeAt(i).rootViewNode
            if (root != null) traverse(root)
        }

        return ParsedAutofillFields(
            usernameId = usernameId,
            passwordId = passwordId,
            usernameValue = usernameVal,
            passwordValue = passwordVal,
            webDomain = webDomain,
            packageName = packageName
        )
    }

    /**
     * Web domain veya paket adını platform kaydıyla eşleştirmek için sadeleştirir.
     */
    fun extractSearchToken(webDomain: String?, packageName: String): String {
        if (!webDomain.isNullOrBlank()) {
            return webDomain
                .lowercase()
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
                .substringBefore("/")
                .substringBefore(".")
        }
        val segments = packageName.lowercase().split(".")
        return segments.lastOrNull { it !in setOf("com", "org", "net", "tr", "app", "android", "mobile") }
            ?: packageName
    }
}
