package com.savecar.backend.diagnosis.dto;

import java.util.List;
import java.util.Map;

/**
 * AI 진단 결과와 상세진단에 필요한 원본 feature 분석 결과를 함께 묶는다.
 */
public record DiagnosisEvaluation(
        DiagnosisResult diagnosisResult,
        List<String> problemFeatures,
        Map<String, Double> featureErrors,
        Map<String, Double> featureThresholds
) {

    public static DiagnosisEvaluation fromResult(DiagnosisResult diagnosisResult) {
        return new DiagnosisEvaluation(diagnosisResult, List.of(), Map.of(), Map.of());
    }
}
