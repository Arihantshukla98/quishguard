package com.quishguard.sentinel.dto;

/**
 * Ablation study result — 5 configurations compared — Java Record.
 * Paper Section VI: each config isolates one detection layer.
 */
public record AblationResultDto(
        String url,
        // CONFIG_A: heuristics only
        Integer heuristicsOnlyScore,
        String heuristicsOnlyVerdict,
        // CONFIG_B: ML only
        Integer mlOnlyScore,
        String mlOnlyVerdict,
        // CONFIG_C: external APIs only
        Integer externalOnlyScore,
        String externalOnlyVerdict,
        // CONFIG_D: local only (heuristics + ML, no external)
        Integer localOnlyScore,
        String localOnlyVerdict,
        // CONFIG_E: full system
        Integer fullSystemScore,
        String fullSystemVerdict
) {}
