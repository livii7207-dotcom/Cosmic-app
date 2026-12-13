package com.ais.vehiclediagnostics.presentation.screen.legal

import com.ais.vehiclediagnostics.data.local.LocalStore

/**
 * LegalContent: the single source for every legal text in the app.
 *
 * Plain English on purpose — short sentences, no legalese walls. The
 * first-run screen shows [summaryPoints] with the full text one tap
 * away; [LegalScreen] shows every [Section] in full.
 *
 * This is a plain-English summary, not legal advice, and it has NOT
 * been reviewed by a lawyer. Liv should have a lawyer review it before
 * the app is released publicly. Nothing here claims otherwise.
 */
object LegalContent {

    /**
     * Bump [LocalStore.CURRENT_LEGAL_VERSION] when the legal text
     * changes — users must accept again. Kept in one place so the
     * text and the stored acceptance can never drift apart.
     */
    const val VERSION = LocalStore.CURRENT_LEGAL_VERSION

    /** One short line per key point, shown on the first-run screen. */
    val summaryPoints = listOf(
        "Diagnostics, health scores, cost estimates and AI answers are information only — they are not a mechanic.",
        "Only program a key on a vehicle you own or are allowed to work on. It can fail, and some cars need a locksmith or dealer.",
        "Your VIN, scan results, trips and key photos stay on your phone unless you choose to share them. AI chat sends vehicle details to the AI service so it can answer you.",
        "\$19.99 buys one key credit. A credit is spent only after a key programs successfully — failed attempts never use a credit. Real payments are not connected yet, so no card is charged in this build.",
        "The app is provided as-is, with no warranty. By using it you accept the risk of using it."
    )

    data class Section(val title: String, val body: String)

    val sections = listOf(
        Section(
            "Terms of Use",
            "Use Cosmic only in a lawful way, and only on a vehicle you own " +
                "or are authorized to work on. Do not use the app in a way that " +
                "distracts you while driving. You are responsible for your " +
                "vehicle and for any work you do on it. If you do not agree " +
                "with these terms, do not use the app."
        ),
        Section(
            "Diagnostics, health score and AI answers",
            "Diagnostics, the health score, repair-cost estimates and AI " +
                "answers are information only. They are not a substitute for " +
                "a qualified mechanic. Cost estimates are rough and can be " +
                "wrong. AI answers can be wrong too. Before you spend money " +
                "on a repair, or keep driving a car with a serious fault, " +
                "check with a qualified mechanic."
        ),
        Section(
            "Key programming and immobilizer",
            "Key programming, immobilizer and anti-theft work must only be " +
                "done on a vehicle you own or are authorized to work on. " +
                "Programming can fail, and there is no guarantee a key will " +
                "program. In rare cases it can affect whether the vehicle " +
                "starts or the state of the immobilizer. Key programming " +
                "is in development for older cars — mostly pre-2018 — for GM, Ford, " +
                "Stellantis, Toyota / Lexus, VW / Audi, and BMW / Mini. " +
                "2020+ cars and other brands may need a locksmith or dealer. " +
                "Keep the adapter plugged in and the ignition on while " +
                "programming, and do not program at low battery voltage."
        ),
        Section(
            "Privacy — what stays on your phone",
            "Your VIN, scan results, key-vault photos, trip data and gas " +
                "price stay on your device. Nothing is uploaded and no data " +
                "is sold. The only exceptions are ones you choose: when you " +
                "share a report, you pick who gets it in the share sheet, " +
                "and when you use AI chat, vehicle details (including the " +
                "VIN and fault codes) are sent to the AI service so it can " +
                "answer you. \"Find repair shops near me\" opens Maps — the " +
                "app has no shop data of its own. There is no account and " +
                "no sign-in."
        ),
        Section(
            "Pay-per-key — \$19.99",
            "\$19.99 buys one key credit for programming one key. There is " +
                "no subscription. A credit is spent only after a key " +
                "programs successfully — failed attempts never use a credit. " +
                "Real payments are not connected yet, so no card is charged " +
                "in this build. Until billing is set up, a free test credit " +
                "can be used to try the flow."
        ),
        Section(
            "No warranty and limits on liability",
            "The app is provided as-is, with no warranty of any kind. To " +
                "the maximum extent permitted by law, liability for the app " +
                "is limited, and you accept the risk of using it — including " +
                "the risk that a scan, an estimate, an AI answer or a key " +
                "programming attempt is wrong or does not work as expected."
        ),
        Section(
            "Not legal advice",
            "This is a plain-English summary, not legal advice, and it " +
                "has not been reviewed by a lawyer. Before this app is " +
                "released publicly, it should be reviewed by a lawyer."
        )
    )
}
