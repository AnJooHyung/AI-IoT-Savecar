package com.savecar.backend.diagnosis.detail;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class DetailedDiagnosisFeatureCatalog {

    public static final String ENGINE_COOLANT_TEMPERATURE = "ENGINE_COOLANT_TEMPERATURE";
    public static final String ENGINE_LOAD = "ENGINE_LOAD";
    public static final String ENGINE_RPM = "ENGINE_RPM";
    public static final String SPEED_OBD = "SPEED_OBD";
    public static final String INTAKE_AIR_TEMPERATURE = "INTAKE_AIR_TEMPERATURE";
    public static final String TIMING_ADVANCE = "TIMING_ADVANCE";
    public static final String TURBO_BOOST = "TURBO_BOOST";
    public static final String FUEL_FLOW_RATE_HOUR = "FUEL_FLOW_RATE_HOUR";
    public static final String VOLTAGE = "VOLTAGE";

    public static final String EXHAUST = "EXHAUST_CATALYST_OVERHEAT";
    public static final String COOLING = "COOLING_DEGRADATION";

    private static final Map<String, String> RAW_TO_CODE = Map.ofEntries(
            Map.entry("enginecoolanttemperaturec", ENGINE_COOLANT_TEMPERATURE),
            Map.entry("engineload", ENGINE_LOAD),
            Map.entry("enginerpmrpm", ENGINE_RPM),
            Map.entry("speedobdkmh", SPEED_OBD),
            Map.entry("intakeairtemperaturec", INTAKE_AIR_TEMPERATURE),
            Map.entry("timingadvance", TIMING_ADVANCE),
            Map.entry("turboboostvacuumgaugepsi", TURBO_BOOST),
            Map.entry("fuelflowratehourlhr", FUEL_FLOW_RATE_HOUR),
            Map.entry("voltageobdadapterv", VOLTAGE)
    );

    private DetailedDiagnosisFeatureCatalog() {
    }

    public static Set<String> trackedFeatures() {
        return Set.of(
                ENGINE_COOLANT_TEMPERATURE,
                ENGINE_LOAD,
                ENGINE_RPM,
                SPEED_OBD,
                INTAKE_AIR_TEMPERATURE,
                TIMING_ADVANCE,
                TURBO_BOOST,
                FUEL_FLOW_RATE_HOUR,
                VOLTAGE
        );
    }

    public static String toCode(String rawFeatureKey) {
        if (rawFeatureKey == null || rawFeatureKey.isBlank()) {
            return null;
        }

        String canonical = canonicalize(rawFeatureKey);
        return RAW_TO_CODE.get(canonical);
    }

    public static String featureLabel(String code) {
        return switch (code) {
            case ENGINE_COOLANT_TEMPERATURE -> "냉각수 온도";
            case ENGINE_LOAD -> "엔진 부하";
            case ENGINE_RPM -> "엔진 RPM";
            case SPEED_OBD -> "차량 속도";
            case INTAKE_AIR_TEMPERATURE -> "흡기 온도";
            case TIMING_ADVANCE -> "점화 시기";
            case TURBO_BOOST -> "터보 부스트";
            case FUEL_FLOW_RATE_HOUR -> "연료 유량";
            case VOLTAGE -> "전압";
            default -> code;
        };
    }

    public static String scenarioLabel(String code) {
        return switch (normalizeScenarioCode(code)) {
            case EXHAUST -> "배기/촉매 과열";
            case COOLING -> "냉각 성능 저하";
            default -> code;
        };
    }

    public static List<String> scenarioOrder() {
        return List.of(EXHAUST, COOLING);
    }

    public static String canonicalize(String value) {
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKD);
        StringBuilder builder = new StringBuilder(normalized.length());
        for (int i = 0; i < normalized.length(); i++) {
            char ch = normalized.charAt(i);
            if (Character.isLetterOrDigit(ch)) {
                builder.append(Character.toLowerCase(ch));
            }
        }
        return builder.toString();
    }

    public static Map<String, Double> normalizeToProbabilities(Map<String, Double> scores) {
        Map<String, Double> positive = new LinkedHashMap<>();
        double total = 0.0;
        for (Map.Entry<String, Double> entry : scores.entrySet()) {
            double value = Math.max(0.0, entry.getValue());
            positive.put(entry.getKey(), value);
            total += value;
        }

        if (total <= 0.0 && !positive.isEmpty()) {
            double uniform = 1.0 / positive.size();
            Map<String, Double> fallback = new LinkedHashMap<>();
            for (String key : positive.keySet()) {
                fallback.put(key, uniform);
            }
            return fallback;
        }

        Map<String, Double> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Double> entry : positive.entrySet()) {
            normalized.put(entry.getKey(), total <= 0.0 ? 0.0 : entry.getValue() / total);
        }
        return normalized;
    }

    public static String normalizeScenarioCode(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }

        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if (upper.contains("EXHAUST") || raw.contains("배기") || raw.contains("촉매")) {
            return EXHAUST;
        }
        if (upper.contains("COOLING") || raw.contains("냉각")) {
            return COOLING;
        }
        return upper;
    }
}
