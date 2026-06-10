package com.savecar.backend.diagnosis.detail;

import com.savecar.backend.diagnosis.dto.CauseCandidate;
import java.util.List;
import java.util.Locale;

public record DetailedDiagnosisScenarioProfile(
        String normalizedCode,
        String label,
        List<String> scenarioSpecificSignals,
        List<String> requiredKeywords,
        List<String> forbiddenKeywords
) {

    public static DetailedDiagnosisScenarioProfile fromCause(CauseCandidate cause) {
        if (cause == null) {
            return cooling();
        }
        return fromRaw(cause.code(), cause.label());
    }

    public static DetailedDiagnosisScenarioProfile fromRaw(String code, String label) {
        String normalized = DetailedDiagnosisFeatureCatalog.normalizeScenarioCode(
                code == null || code.isBlank() ? label : code
        );

        if (DetailedDiagnosisFeatureCatalog.EXHAUST.equals(normalized)) {
            return exhaust();
        }
        return cooling();
    }

    public static DetailedDiagnosisScenarioProfile exhaust() {
        return new DetailedDiagnosisScenarioProfile(
                DetailedDiagnosisFeatureCatalog.EXHAUST,
                "배기/촉매 과열",
                List.of(
                        DetailedDiagnosisFeatureCatalog.TURBO_BOOST,
                        DetailedDiagnosisFeatureCatalog.FUEL_FLOW_RATE_HOUR,
                        DetailedDiagnosisFeatureCatalog.ENGINE_RPM,
                        DetailedDiagnosisFeatureCatalog.ENGINE_LOAD,
                        DetailedDiagnosisFeatureCatalog.INTAKE_AIR_TEMPERATURE
                ),
                List.of("배기", "촉매", "열감", "타는 냄새", "연기", "매연", "가속", "터보", "연료"),
                List.of("냉각수", "라디에이터", "냉각팬", "팬 모터", "배터리", "전압")
        );
    }

    public static DetailedDiagnosisScenarioProfile cooling() {
        return new DetailedDiagnosisScenarioProfile(
                DetailedDiagnosisFeatureCatalog.COOLING,
                "냉각 성능 저하",
                List.of(
                        DetailedDiagnosisFeatureCatalog.ENGINE_COOLANT_TEMPERATURE,
                        DetailedDiagnosisFeatureCatalog.VOLTAGE,
                        DetailedDiagnosisFeatureCatalog.ENGINE_RPM,
                        DetailedDiagnosisFeatureCatalog.SPEED_OBD,
                        DetailedDiagnosisFeatureCatalog.ENGINE_LOAD
                ),
                List.of("냉각수", "수온", "과열", "팬", "전압", "정차", "저속", "라디에이터"),
                List.of("배기", "촉매", "타는 냄새", "매연", "연기", "터보", "연료 유량")
        );
    }

    public boolean containsForbiddenKeyword(String text) {
        String lower = toLower(text);
        return forbiddenKeywords.stream().anyMatch(lower::contains);
    }

    public int countRequiredKeywords(String text) {
        String lower = toLower(text);
        return (int) requiredKeywords.stream().filter(lower::contains).count();
    }

    private String toLower(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT);
    }
}
