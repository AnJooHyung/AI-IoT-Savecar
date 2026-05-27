package com.savecar.backend.diagnosis.client;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.AiAirIntakeEcu;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.AiDiagnosisSample;
import com.savecar.backend.diagnosis.dto.AiEngineEcu;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "savecar.diagnosis.mode", havingValue = "stub", matchIfMissing = true)
public class StubDiagnosisClient implements DiagnosisClient {

    private static final String EXHAUST = "EXHAUST_CATALYST_OVERHEAT";
    private static final String COOLING = "COOLING_DEGRADATION";

    @Override
    public DiagnosisResult requestDiagnosis(AiDiagnosisRequest request) {
        boolean exhaust = EXHAUST.equalsIgnoreCase(request.scenarioId());
        boolean cooling = COOLING.equalsIgnoreCase(request.scenarioId());
        boolean watch = exhaust || cooling;
        AiDiagnosisSample latestSample = request.samples().isEmpty() ? null : request.samples().get(request.samples().size() - 1);

        return new DiagnosisResult(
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
    }

    private List<EvidenceItem> buildEvidence(AiDiagnosisSample sample, boolean exhaustScenario) {
        List<EvidenceItem> evidence = new ArrayList<>();
        AiEngineEcu engine = sample.engineEcu();
        AiAirIntakeEcu air = sample.airIntakeEcu();

        if (engine != null) {
            addEvidence(evidence, "engineCoolantTemperature", engine.coolantTemp(), 90.0);
            addEvidence(evidence, "engineLoad", engine.engineLoad(), 28.0);
            addEvidence(evidence, "fuelFlowRatePerHour", engine.fuelFlowRate(), exhaustScenario ? 5.0 : 3.5);
        }
        if (air != null) {
            addEvidence(evidence, "intakeAirTemperature", air.intakeAirTemp(), 40.0);
        }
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
        return switch (scenarioId) {
            case EXHAUST -> "배기/촉매 과열";
            case COOLING -> "냉각 성능 저하";
            default -> "정상 주행 상태";
        };
    }
}
