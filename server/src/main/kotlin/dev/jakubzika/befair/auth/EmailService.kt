package dev.jakubzika.befair.auth

import dev.jakubzika.befair.Env

/** Delivers one-time verification codes to users. */
interface EmailService {
    fun sendOtpEmail(email: String, code: String)

    companion object {
        /**
         * Chooses the implementation once at startup. Production has no provider yet, so it
         * fails fast instead of falling back to [ConsoleEmailService], which would print OTP
         * codes into production logs.
         */
        fun forEnv(env: Env): EmailService = when (env) {
            Env.Development -> ConsoleEmailService()
            Env.Production -> throw IllegalStateException(
                "No email provider configured: production cannot send OTP emails yet. " +
                    "Implement an EmailService (SMTP or transactional API) and select it in EmailService.forEnv.",
            )
        }
    }
}

/** DEV only: prints the OTP to the server console so the flow can be tested locally. */
class ConsoleEmailService : EmailService {
    override fun sendOtpEmail(email: String, code: String) {
        println("========================================")
        println("[OTP EMAIL] to: $email")
        println("[OTP EMAIL] your verification code is: $code")
        println("========================================")
    }
}
