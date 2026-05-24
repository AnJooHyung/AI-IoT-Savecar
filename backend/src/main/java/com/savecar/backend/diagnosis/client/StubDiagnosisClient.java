package com.savecar.backend.diagnosis.client;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.dto.AiAirIntakeEcu;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.AiDiagnosisSample;
import com.savecar.backend.diagnosis.dto.AiEngineEcu;
import com.savecar.backend.diagnosis.dto.AiExhaustEcu;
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
/**
 * 실제 AI server 없이도 local 연동을 검증할 수 있게 만드는 stub 진단 구현이다.
 */
public class StubDiagnosisClient implements DiagnosisClient {

    @Override
    public DiagnosisResult requestDiagnosis(AiDiagnosisRequest request) {
        boolean watch = request.scenarioActive() && !"NORMAL".equalsIgnoreCase(request.scenarioId());
        AiDiagnosisSample latestSample = request.samples().isEmpty() ? null : request.samples().get(request.samples().size() - 1);

        return new DiagnosisResult(
                request.vehicleId(),
                request.timestamp().toInstant(),
                watch ? VehicleStatus.WATCH : VehicleStatus.NORMAL,
                watch ? 0.74 : 0.04,
                watch ? 0.24 : 0.0,
                watch ? List.of(new CauseCandidate(toScenarioCode(request.scenarioId()), toScenarioLabel(request.scenarioId()), 0.78)) : List.of(),
                watch ? 0.78 : 0.97,
                latestSample == null || !watch ? List.of() : buildEvidence(latestSample)
        );
    }

    private List<EvidenceItem> buildEvidence(AiDiagnosisSample sample) {
        List<EvidenceItem> evidence = new ArrayList<>();
        AiExhaustEcu exhaust = sample.exhaustEcu();
        AiEngineEcu engine = sample.engineEcu();
        AiAirIntakeEcu air = sample.airIntakeEcu();

        if (exhaust != null) {
            addEvidence(evidence, "egrError", exhaust.egrError(), 2.0);
            addEvidence(evidence, "dpfBank1DeltaPressure", exhaust.dpfBank1DeltaPressure(), 1.2);
            addEvidence(evidence, "exhaustPressureBank1", exhaust.exhaustPressureBank1(), 1.5);
        }
        if (engine != null) {
            addEvidence(evidence, "engineLoad", engine.engineLoad(), 28.0);
            addEvidence(evidence, "coolantTemp", engine.coolantTemp(), 90.0);
        }
        if (air != null) {
            addEvidence(evidence, "intakeManifoldPressure", air.intakeManifoldPressure(), 6.8);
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
            case "DPF_BLOCKAGE" -> "DPF 막힘";
            case "EXHAUST_CATALYST_OVERHEAT" -> "배기/촉매 과열";
            case "COOLING_DEGRADATION" -> "냉각성능 저하";
            case "SMELL_EXHAUST" -> "매연/배기가스 냄새";
            case "SMELL_BURNING" -> "타는 냄새";
            case "SMELL_FUEL" -> "연료 냄새";
            default -> "정상 주행 상태";
        };
    }
}
