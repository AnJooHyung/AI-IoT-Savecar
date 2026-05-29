package com.savecar.backend.diagnosis.client;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.AiDiagnosisSample;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisEvaluation;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "savecar.diagnosis.mode", havingValue = "stub", matchIfMissing = true)
public class StubDiagnosisClient implements DiagnosisClient {

    private static final String EXHAUST = "EXHAUST_CATALYST_OVERHEAT";
    private static final String COOLING = "COOLING_DEGRADATION";

    private static final String COOLANT_KEY = "EngineCoolantTemperature(\u00B0C)";
    private static final String LOAD_KEY = "EngineLoad(%)";
    private static final String FUEL_KEY = "FuelFlowRate/Hour(l/hr)";
    private static final String INTAKE_KEY = "IntakeAirTemperature(\u00B0C)";

    @Override
    public DiagnosisEvaluation evaluateDiagnosis(AiDiagnosisRequest request) {
        boolean exhaust = EXHAUST.equalsIgnoreCase(request.scenarioId());
        boolean cooling = COOLING.equalsIgnoreCase(request.scenarioId());
        boolean watch = exhaust || cooling;
        AiDiagnosisSample latestSample = request.samples().isEmpty() ? null : request.samples().get(request.samples().size() - 1);

        DiagnosisResult diagnosisResult = new DiagnosisResult(
                request.vehicleId(),
                request.timestamp().toInstant(),
                watch ? VehicleStatus.WATCH : VehicleStatus.NORMAL,
                watch ? 0.74 : 0.04,
                watch ? 0.24 : 0.0,
                watch ? List.of(new CauseCandidate(
                        toScenarioCode(request.scenarioId()),
                        toScenarioLabel(request.scenarioId()),
                        0.78
                )) : List.of(),
                watch ? 0.78 : 0.97,
                latestSample == null || !watch ? List.of() : buildEvidence(latestSample, exhaust)
        );

        return DiagnosisEvaluation.fromResult(diagnosisResult);
    }

    private List<EvidenceItem> buildEvidence(AiDiagnosisSample sample, boolean exhaustScenario) {
        List<EvidenceItem> evidence = new ArrayList<>();
        Map<String, Double> features = sample.modelFeatures();
        if (features == null || features.isEmpty()) {
            return evidence;
        }

        addEvidence(evidence, COOLANT_KEY, features.get(COOLANT_KEY), 90.0);
        addEvidence(evidence, LOAD_KEY, features.get(LOAD_KEY), 28.0);
        addEvidence(evidence, FUEL_KEY, features.get(FUEL_KEY), exhaustScenario ? 5.0 : 3.5);
        addEvidence(evidence, INTAKE_KEY, features.get(INTAKE_KEY), 40.0);
        return evidence;
    }

    private void addEvidence(List<EvidenceItem> evidence, String signalName, Double observed, Double baseline) {
        if (observed == null || baseline == null) {
            return;
        }
        evidence.add(new EvidenceItem(signalName, observed, baseline, observed - baseline));
    }

    private String toScenarioCode(String scenarioId) {
        return scenarioId.toLowerCase(Locale.ROOT).replace('_', '-');
    }

    private String toScenarioLabel(String scenarioId) {
        if (EXHAUST.equals(scenarioId)) {
            return "\uBC30\uAE30/\uCD09\uB9E4 \uACFC\uC5F4";
        }
        if (COOLING.equals(scenarioId)) {
            return "\uB0C9\uAC01 \uC131\uB2A5 \uC800\uD558";
        }
        return "\uC815\uC0C1 \uC8FC\uD589 \uC0C1\uD0DC";
    }
}
