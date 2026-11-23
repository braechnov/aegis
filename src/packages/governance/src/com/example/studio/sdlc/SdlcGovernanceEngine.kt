package com.example.studio.sdlc

import com.example.studio.kernel.PiumartaKernel
import com.example.studio.kernel.TernaryState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SdlcPhase(
    val id: String,
    val gateId: String,
    val gateLabel: String,
    val title: String,
    val shortLabel: String,
    val objective: String,
    val exitCriteria: String,
)

data class SdlcTransitionRecord(
    val id: String,
    val timestamp: String,
    val action: String,
    val fromPhaseId: String,
    val toPhaseId: String,
    val actor: String,
    val note: String,
)

data class SdlcStateSnapshot(
    val currentPhase: SdlcPhase,
    val allPhases: List<SdlcPhase>,
    val gateApprovals: Map<String, Boolean>,
    val transitionHistory: List<SdlcTransitionRecord>,
    val probeCount: Int,
    val bannerMarkdown: String,
)

class SdlcGovernanceEngine(
    private val kernel: PiumartaKernel,
) {
    val allPhases: List<SdlcPhase> = listOf(
        SdlcPhase(
            id = "phase_00_inception",
            gateId = "gate_0",
            gateLabel = "Gate 0",
            title = "Inception & Sovereign Charter",
            shortLabel = "00 Inception",
            objective = "Establish authoritative seed scope, sovereign constraints, and stakeholders.",
            exitCriteria = "Charter signed & ADR-001 bootstrap knot verified.",
        ),
        SdlcPhase(
            id = "phase_01_product",
            gateId = "gate_1",
            gateLabel = "Gate 1",
            title = "Product & PRD Specification",
            shortLabel = "01 Product",
            objective = "Define user journeys, functional contracts, and clean-room boundaries.",
            exitCriteria = "PRD approved with zero UNOBSERVED critical requirements.",
        ),
        SdlcPhase(
            id = "phase_02_architecture",
            gateId = "gate_2",
            gateLabel = "Gate 2",
            title = "Architecture & ADR/LLD Design",
            shortLabel = "02 Arch",
            objective = "Lock ADR-001..039, LLD-01..36, and ArchiMate C4 topology.",
            exitCriteria = "ArchiMate model synced & Maude deadlock proof verified.",
        ),
        SdlcPhase(
            id = "phase_03_work_breakdown",
            gateId = "gate_2_5",
            gateLabel = "Gate 2.5",
            title = "Work Breakdown & Epic Decomposition",
            shortLabel = "03 WBS",
            objective = "Decompose LLDs into feature workflow instances and WIP-capped Kanban cards.",
            exitCriteria = "Every epic bound to branch, assignee, and DoD checklist.",
        ),
        SdlcPhase(
            id = "phase_04_tdd_red",
            gateId = "gate_3a",
            gateLabel = "Gate 3a",
            title = "TDD Red — Failing Contracts",
            shortLabel = "04a TDD Red",
            objective = "Author deterministic failing unit/contract tests prior to implementation.",
            exitCriteria = "Verified red test baseline hash recorded in replay log.",
        ),
        SdlcPhase(
            id = "phase_04_tdd_green",
            gateId = "gate_3",
            gateLabel = "Gate 3",
            title = "TDD Green — Implementation",
            shortLabel = "04b TDD Green",
            objective = "Implement minimal clean-room code satisfying all Red contracts.",
            exitCriteria = "100% contract tests green with zero host-map kernel leaks.",
        ),
        SdlcPhase(
            id = "phase_05_ci",
            gateId = "gate_3_5",
            gateLabel = "Gate 3.5",
            title = "CI — Static & Mutation Gates",
            shortLabel = "05 CI",
            objective = "Run lint, build, secret redaction audit, and >=85% mutation kill score.",
            exitCriteria = "Zero token leaks, clean compile, mutation threshold met.",
        ),
        SdlcPhase(
            id = "phase_06_qa",
            gateId = "gate_4",
            gateLabel = "Gate 4",
            title = "QA & Adversarial Verification",
            shortLabel = "06 QA",
            objective = "Verify E2E workflows, deterministic probes, and 10-ft TV D-Pad ergonomics.",
            exitCriteria = "All QA gates signed off & zero open critical defects.",
        ),
        SdlcPhase(
            id = "phase_07_release",
            gateId = "gate_5",
            gateLabel = "Gate 5",
            title = "Sovereign Release & UKI Attestation",
            shortLabel = "07 Release",
            objective = "Cut signed 80MB LFS UKI appliance, pin CAS CIDv1, publish Ed25519 receipt.",
            exitCriteria = "Merkle receipt chain sealed & authoritative seed tagged.",
        ),
    )

    private var currentPhaseId: String = "phase_02_architecture"
    private val gateApprovals = linkedMapOf(
        "gate_0" to true,
        "gate_1" to true,
        "gate_2" to true,
        "gate_2_5" to false,
        "gate_3a" to false,
        "gate_3" to false,
        "gate_3_5" to false,
        "gate_4" to false,
        "gate_5" to false,
    )
    private val history = mutableListOf(
        SdlcTransitionRecord(
            id = "TR-001",
            timestamp = "2026-11-21T00:00:00Z",
            action = "BOOTSTRAP",
            fromPhaseId = "phase_00_inception",
            toPhaseId = "phase_02_architecture",
            actor = "SdlcKernel_vt",
            note = "Loaded authoritative-seed (ADR-001..039 / LLD-01..36); Gates 0, 1, 2 verified.",
        ),
    )
    private var probeCount: Int = 1

    private fun nowIso(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())

    @Synchronized
    fun transitionPhase(targetPhaseId: String, actor: String = "Operator", note: String = "Phase transition"): SdlcStateSnapshot {
        val target = allPhases.firstOrNull { it.id == targetPhaseId } ?: return snapshot()
        val prev = currentPhaseId
        currentPhaseId = target.id
        kernel.setTernarySlot("SdlcKernel_vt", "active_phase", target.id, TernaryState.RESOLVED)
        kernel.setTernarySlot("SdlcKernel_vt", "active_gate", target.gateLabel, TernaryState.RESOLVED)
        history.add(
            0,
            SdlcTransitionRecord(
                id = "TR-${(history.size + 1).toString().padStart(3, '0')}",
                timestamp = nowIso(),
                action = "TRANSITION",
                fromPhaseId = prev,
                toPhaseId = target.id,
                actor = actor,
                note = note,
            ),
        )
        return snapshot()
    }

    @Synchronized
    fun toggleGate(gateId: String, actor: String = "Operator"): SdlcStateSnapshot {
        val phase = allPhases.firstOrNull { it.gateId == gateId } ?: return snapshot()
        val nextValue = !(gateApprovals[gateId] ?: false)
        gateApprovals[gateId] = nextValue
        kernel.setTernarySlot(
            "SdlcKernel_vt",
            gateId,
            if (nextValue) "APPROVED" else "PENDING",
            if (nextValue) TernaryState.RESOLVED else TernaryState.UNBOUND,
        )
        history.add(
            0,
            SdlcTransitionRecord(
                id = "TR-${(history.size + 1).toString().padStart(3, '0')}",
                timestamp = nowIso(),
                action = if (nextValue) "GATE_APPROVE" else "GATE_REVOKE",
                fromPhaseId = currentPhaseId,
                toPhaseId = phase.id,
                actor = actor,
                note = "${phase.gateLabel} (${phase.title}) -> ${if (nextValue) "APPROVED" else "PENDING"}",
            ),
        )
        return snapshot()
    }

    @Synchronized
    fun executeDeterministicProbe(): Pair<String, String> {
        probeCount++
        val kernelAnswer = kernel.send("ProbeKernel_vt", "probe", "helloworld")
        kernel.setTernarySlot("ProbeKernel_vt", "probe_count", probeCount.toString(), TernaryState.RESOLVED)
        val receipt = "SDLC_RECEIPT[probe=#$probeCount | phase=$currentPhaseId | vt=ProbeKernel_vt | ternary=+1 RESOLVED | answer=$kernelAnswer]"
        return kernelAnswer to receipt
    }

    @Synchronized
    fun snapshot(): SdlcStateSnapshot {
        val current = allPhases.firstOrNull { it.id == currentPhaseId } ?: allPhases.first()
        val approvedCount = gateApprovals.values.count { it }
        val banner = "**SDLC Active Phase**: `${current.id}` (${current.gateLabel}: ${current.title}) • Gates Approved: `$approvedCount/${allPhases.size}` • Probes: `$probeCount`"
        return SdlcStateSnapshot(
            currentPhase = current,
            allPhases = allPhases,
            gateApprovals = gateApprovals.toMap(),
            transitionHistory = history.toList(),
            probeCount = probeCount,
            bannerMarkdown = banner,
        )
    }
}
