package com.savecar.backend.diagnosis;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import com.savecar.backend.gpt.GptEnrichmentService;
import com.savecar.backend.gpt.dto.WatchGuidance;
import com.savecar.backend.simulator.dto.ExhaustEcuSnapshot;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotSample;
import com.savecar.backend.websocket.DashboardPushService;
import com.savecar.backend.websocket.DashboardDiagnosisMapper;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class DefaultDiagnosisOrchestrationService implements DiagnosisOrchestrationService {

    private static final Logger log = LoggerFactory.getLogger(DefaultDiagnosisOrchestrationService.class);

    private final DiagnosisClient diagnosisClient;
    private final GptEnrichmentService gptEnrichmentService;
    private final DashboardPushService dashboardPushService;
    private final SimulatorSnapshotMapper simulatorSnapshotMapper;
    private final DashboardDiagnosisMapper dashboardDiagnosisMapper;

    public DefaultDiagnosisOrchestrationService(
            DiagnosisClient diagnosisClient,
            GptEnrichmentService gptEnrichmentService,
            DashboardPushService dashboardPushService,
            SimulatorSnapshotMapper simulatorSnapshotMapper,
            DashboardDiagnosisMapper dashboardDiagnosisMapper
    ) {
        this.diagnosisClient = diagnosisClient;
        this.gptEnrichmentService = gptEnrichmentService;
        this.dashboardPushService = dashboardPushService;
        this.simulatorSnapshotMapper = simulatorSnapshotMapper;
        this.dashboardDiagnosisMapper = dashboardDiagnosisMapper;
    }

    @Override
    public void handleSimulatorSnapshot(SimulatorSnapshotRequest request) {
        AiDiagnosisRequest aiDiagnosisRequest = simulatorSnapshotMapper.toAiDiagnosisRequest(request);
        DiagnosisResult diagnosisResult = requestDiagnosisWithFallback(request, aiDiagnosisRequest);
        Optional<WatchGuidance> watchGuidance = enrichWatchGuidanceSafely(diagnosisResult, aiDiagnosisRequest);

        dashboardPushService.pushDiagnosis(
                dashboardDiagnosisMapper.toDashboardDiagnosisMessage(diagnosisResult, watchGuidance)
        );
    }

    private DiagnosisResult requestDiagnosisWithFallback(
            SimulatorSnapshotRequest request,
            AiDiagnosisRequest aiDiagnosisRequest
    ) {
        try {
            return diagnosisClient.requestDiagnosis(aiDiagnosisRequest);
        } catch (RuntimeException exception) {
            log.warn(
                    "AI diagnosis request failed. Falling back to backend diagnosis. vehicleId={}, scenarioId={}",
                    request.vehicleId(),
                    request.scenarioId(),
                    exception
            );
            return buildFallbackDiagnosis(request);
        }
    }

    private Optional<WatchGuidance> enrichWatchGuidanceSafely(
            DiagnosisResult diagnosisResult,
            AiDiagnosisRequest aiDiagnosisRequest
    ) {
        try {
            return gptEnrichmentService.enrichIfWatch(diagnosisResult, aiDiagnosisRequest);
        } catch (RuntimeException exception) {
            log.warn(
                    "GPT enrichment failed. Continuing without watch guidance. vehicleId={}, status={}",
                    diagnosisResult.vehicleId(),
                    diagnosisResult.status(),
                    exception
            );
            return Optional.empty();
        }
    }

    private DiagnosisResult buildFallbackDiagnosis(SimulatorSnapshotRequest request) {
        boolean watch = request.scenarioActive() && !"NORMAL".equalsIgnoreCase(request.scenarioId());
        SimulatorSnapshotSample sample = request.samples().get(request.samples().size() - 1);

        return new DiagnosisResult(
                request.vehicleId(),
                request.timestamp().toInstant(),
                watch ? VehicleStatus.WATCH : VehicleStatus.NORMAL,
                watch ? 0.74 : 0.04,
                watch ? 0.24 : 0.0,
                watch ? buildFallbackCauses(request) : List.of(),
                watch ? 0.78 : 0.97,
                watch ? buildFallbackEvidence(sample.ecuGroups().exhaustEcu()) : List.of()
        );
    }

    private List<CauseCandidate> buildFallbackCauses(SimulatorSnapshotRequest request) {
        String code = request.scenarioId()
                .toLowerCase(Locale.ROOT)
                .replace('_', '-');
        String label = request.scenarioLabel() == null || request.scenarioLabel().isBlank()
                ? request.scenarioId()
                : request.scenarioLabel();

        return List.of(new CauseCandidate(code, label, 0.78));
    }

    private List<EvidenceItem> buildFallbackEvidence(ExhaustEcuSnapshot exhaustEcu) {
        return List.of(
                new EvidenceItem("egrError", exhaustEcu.egrError(), 2.0, exhaustEcu.egrError() - 2.0),
                new EvidenceItem(
                        "dpfBank1DeltaPressure",
                        exhaustEcu.dpfBank1DeltaPressure(),
                        1.2,
                        exhaustEcu.dpfBank1DeltaPressure() - 1.2
                ),
                new EvidenceItem(
                        "exhaustPressureBank1",
                        exhaustEcu.exhaustPressureBank1(),
                        1.5,
                        exhaustEcu.exhaustPressureBank1() - 1.5
                )
        );
    }
}
