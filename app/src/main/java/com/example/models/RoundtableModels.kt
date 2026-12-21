package com.example.models

import androidx.compose.runtime.Immutable

enum class RoundtablePhaseType(
    val phaseNumber: Int,
    val code: String,
    val titleEn: String,
    val titleFa: String,
    val subtitleEn: String,
    val subtitleFa: String
) {
    PROPOSAL(
        phaseNumber = 1,
        code = "P1",
        titleEn = "Proposal",
        titleFa = "پیشنهاد اولیه",
        subtitleEn = "Each seated AI agent formulates an independent position and strategy.",
        subtitleFa = "هر عامل هوش مصنوعی موضع و راهبرد مستقل خود را ارائه می‌دهد."
    ),
    CROSS_CRITIQUE(
        phaseNumber = 2,
        code = "P2",
        titleEn = "Cross-Critique",
        titleFa = "نقد متقابل",
        subtitleEn = "Agents challenge peers' proposals, exposing risks and blind spots.",
        subtitleFa = "عامل‌ها پیشنهاد یکدیگر را نقد کرده و ریسک‌ها را آشکار می‌کنند."
    ),
    RESOLUTION(
        phaseNumber = 3,
        code = "P3",
        titleEn = "Resolution",
        titleFa = "حل اختلاف",
        subtitleEn = "Agents reconcile trade-offs and converge on validated adjustments.",
        subtitleFa = "تعارض‌ها بررسی شده و اصلاحات مورد توافق جمع‌بندی می‌شوند."
    ),
    FINAL_CONSENSUS(
        phaseNumber = 4,
        code = "P4",
        titleEn = "Final Consensus",
        titleFa = "اجماع نهایی",
        subtitleEn = "Synthesizes the unified verdict, dissent notes, and action plan.",
        subtitleFa = "جمع‌بندی واحد، نکات اختلافی و گام‌های اجرایی نهایی تدوین می‌شود."
    )
}

enum class RoundtablePhaseStatus(val labelEn: String, val labelFa: String) {
    PENDING("Pending", "در انتظار"),
    IN_PROGRESS("Active", "در حال اجرا"),
    PAUSED("Paused", "متوقف"),
    COMPLETED("Done", "تکمیل‌شده"),
    ERROR("Error", "خطا")
}

enum class RoundtableRunState(val labelEn: String, val labelFa: String) {
    IDLE("Ready", "آماده"),
    RUNNING("Deliberating", "در حال هم‌اندیشی"),
    PAUSED("Paused", "متوقف‌شده"),
    COMPLETED("Consensus Reached", "اجماع حاصل شد"),
    ERROR("Needs Attention", "نیاز به بررسی")
}

enum class RoundtableAgentTurnStatus(val labelEn: String, val labelFa: String) {
    IDLE("Ready", "آماده"),
    THINKING("Speaking", "در حال بیان"),
    SPOKE("Done", "ثبت شد"),
    ERROR("Error", "خطا")
}

enum class RoundtableAgreementDelta(val symbol: String, val labelEn: String, val labelFa: String) {
    ALIGN("+", "Aligned", "همسو"),
    CHALLENGE("!", "Critique", "نقد"),
    SYNTHESIZE("=", "Merged", "ترکیب"),
    NEUTRAL("•", "Position", "موضع")
}

@Immutable
data class RoundtableAgentSeat(
    val id: String,
    val nameEn: String,
    val nameFa: String,
    val initials: String,
    val roleBadge: String,
    val specialtyEn: String,
    val specialtyFa: String,
    val accentIndex: Int,
    val isEnabled: Boolean = true,
    val turnStatus: RoundtableAgentTurnStatus = RoundtableAgentTurnStatus.IDLE,
    val latestConfidence: Int = 0
)

@Immutable
data class RoundtableContribution(
    val id: String,
    val agentId: String,
    val agentName: String,
    val roleBadge: String,
    val phase: RoundtablePhaseType,
    val headline: String,
    val argumentBody: String,
    val targetAgentId: String? = null,
    val targetAgentName: String? = null,
    val agreementDelta: RoundtableAgreementDelta = RoundtableAgreementDelta.NEUTRAL,
    val confidencePercent: Int = 85,
    val timestamp: String = ""
)

@Immutable
data class RoundtablePhaseState(
    val phase: RoundtablePhaseType,
    val status: RoundtablePhaseStatus = RoundtablePhaseStatus.PENDING,
    val progress: Float = 0f,
    val contributions: List<RoundtableContribution> = emptyList(),
    val phaseSummary: String = "",
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)

@Immutable
data class RoundtablePhaseInferencePayload(
    val phaseSummary: String,
    val consensusScorePercent: Int,
    val contributions: List<RoundtableContribution>,
    val finalVerdict: String = "",
    val dissentNotes: List<String> = emptyList(),
    val actionableNextSteps: List<String> = emptyList(),
    val durationMs: Long = 0L
)

@Immutable
data class RoundtableSavedSessionRecord(
    val id: String,
    val topic: String,
    val savedAt: String,
    val consensusScorePercent: Int,
    val finalVerdict: String,
    val dissentNotes: List<String> = emptyList(),
    val actionableNextSteps: List<String> = emptyList(),
    val enabledAgentIds: List<String> = emptyList(),
    val phases: List<RoundtablePhaseState> = emptyList()
)

@Immutable
data class RoundtableSessionState(
    val topic: String = "",
    val runState: RoundtableRunState = RoundtableRunState.IDLE,
    val currentPhaseIndex: Int = 0,
    val selectedInspectedPhaseIndex: Int = 0,
    val selectedAgentId: String? = null,
    val overallProgress: Float = 0f,
    val consensusScorePercent: Int = 0,
    val finalVerdict: String = "",
    val dissentNotes: List<String> = emptyList(),
    val actionableNextSteps: List<String> = emptyList(),
    val agents: List<RoundtableAgentSeat> = defaultAgents(),
    val phases: List<RoundtablePhaseState> = defaultPhases(),
    val savedHistory: List<RoundtableSavedSessionRecord> = emptyList(),
    val errorMessage: String? = null,
    val activeSpeakerAgentId: String? = null
) {
    val activePhase: RoundtablePhaseState
        get() = phases.getOrNull(currentPhaseIndex.coerceIn(0, (phases.size - 1).coerceAtLeast(0)))
            ?: phases.firstOrNull()
            ?: RoundtablePhaseState(phase = RoundtablePhaseType.PROPOSAL)

    val inspectedPhase: RoundtablePhaseState
        get() = phases.getOrNull(selectedInspectedPhaseIndex.coerceIn(0, (phases.size - 1).coerceAtLeast(0)))
            ?: phases.firstOrNull()
            ?: RoundtablePhaseState(phase = RoundtablePhaseType.PROPOSAL)

    val enabledAgents: List<RoundtableAgentSeat>
        get() = agents.filter { it.isEnabled }

    companion object {
        fun defaultAgents(): List<RoundtableAgentSeat> = listOf(
            RoundtableAgentSeat(
                id = "agent_architect",
                nameEn = "Architect",
                nameFa = "معمار سیستم",
                initials = "AR",
                roleBadge = "ARCH",
                specialtyEn = "System boundaries, scalability & clean modularity",
                specialtyFa = "معماری، مقیاس‌پذیری و ماژولار بودن",
                accentIndex = 0
            ),
            RoundtableAgentSeat(
                id = "agent_security",
                nameEn = "Security",
                nameFa = "ممیز امنیتی",
                initials = "SC",
                roleBadge = "SEC",
                specialtyEn = "Zero-trust threat modeling, privacy & policy",
                specialtyFa = "امنیت، حریم خصوصی و بررسی ریسک",
                accentIndex = 1
            ),
            RoundtableAgentSeat(
                id = "agent_engineer",
                nameEn = "Engineer",
                nameFa = "مهندس اجرا",
                initials = "EN",
                roleBadge = "CODE",
                specialtyEn = "Implementation pragmatism, latency & reliability",
                specialtyFa = "پیاده‌سازی عملی، سرعت و پایداری",
                accentIndex = 2
            ),
            RoundtableAgentSeat(
                id = "agent_strategist",
                nameEn = "Strategist",
                nameFa = "استراتژیست",
                initials = "ST",
                roleBadge = "PROD",
                specialtyEn = "User impact, UX clarity & ROI trade-offs",
                specialtyFa = "ارزش محصول، تجربه کاربری و اولویت‌ها",
                accentIndex = 3
            ),
            RoundtableAgentSeat(
                id = "agent_critic",
                nameEn = "Red-Team",
                nameFa = "منتقد ارشد",
                initials = "RT",
                roleBadge = "CRIT",
                specialtyEn = "Edge cases, failure modes & counter-arguments",
                specialtyFa = "نقد بی‌رحمانه، حالات لبه و خطاها",
                accentIndex = 4
            ),
            RoundtableAgentSeat(
                id = "agent_synthesizer",
                nameEn = "Synthesizer",
                nameFa = "جمع‌بندی‌کننده",
                initials = "SY",
                roleBadge = "SYN",
                specialtyEn = "Conflict reconciliation & unified verdict framing",
                specialtyFa = "تلفیق دیدگاه‌ها و تدوین قطعنامه واحد",
                accentIndex = 5
            )
        )

        fun defaultPhases(): List<RoundtablePhaseState> =
            RoundtablePhaseType.entries.map { RoundtablePhaseState(phase = it) }

        fun starterTopics(isPersian: Boolean): List<String> = if (isPersian) {
            listOf(
                "معماری همگام‌سازی آفلاین-اول با رمزنگاری امن برای اپلیکیشن موبایل",
                "مقایسه استراتژی حافظه کوتاه‌مدت و بلندمدت برای دستیار چندعاملی",
                "طراحی جریان تایید انسانی برای اجرای خودکار مهارت‌های حساس"
            )
        } else {
            listOf(
                "Design an offline-first encrypted sync architecture for mobile AI",
                "Compare short-term vs long-term memory policies for multi-agent workflows",
                "Define human-in-the-loop safety gates for autonomous task execution"
            )
        }
    }
}
