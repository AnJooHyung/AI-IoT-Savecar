package com.savecar.backend.diagnosis;

import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.diagnosis.dto.EvidenceItem;
import com.savecar.backend.gpt.GptEnrichmentService;
import com.savecar.backend.gpt.dto.WatchGuidance;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.ExhaustEcuSnapshot;
import com.savecar.backend.simulator.dto.LegacyTrackBRequest;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotRequest;
import com.savecar.backend.simulator.dto.SimulatorSnapshotSample;
import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import com.savecar.backend.websocket.DashboardCompatibilityMapper;
import com.savecar.backend.websocket.DashboardPushService;
import com.savecar.backend.websocket.DashboardDiagnosisMapper;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
/**
 * Savecar 진단 흐름의 핵심 오케스트레이터다.
 *
 * <p>이 클래스는 세 가지 입력을 처리한다.
 * Track B newer snapshot, Track B legacy 자동 진단 payload, 그리고 사용자의 수동 진단 요청이다.
 * 각 입력을 diagnosis result로 바꾼 뒤 필요하면 GPT 가이드를 붙이고,
 * 마지막에는 dashboard websocket topic으로 push한다.</p>
 */
public class DefaultDiagnosisOrchestrationService implements DiagnosisOrchestrationService {

    private static final Logger log = LoggerFactory.getLogger(DefaultDiagnosisOrchestrationService.class);

    private final DiagnosisClient diagnosisClient;
    private final GptEnrichmentService gptEnrichmentService;
    private final DashboardPushService dashboardPushService;
    private final SimulatorSnapshotMapper simulatorSnapshotMapper;
    private final DashboardDiagnosisMapper dashboardDiagnosisMapper;
    private final DashboardCompatibilityMapper dashboardCompatibilityMapper;
    private final SimulatorClient simulatorClient;

    public DefaultDiagnosisOrchestrationService(
            DiagnosisClient diagnosisClient,
            GptEnrichmentService gptEnrichmentService,
            DashboardPushService dashboardPushService,
            SimulatorSnapshotMapper simulatorSnapshotMapper,
            DashboardDiagnosisMapper dashboardDiagnosisMapper,
            DashboardCompatibilityMapper dashboardCompatibilityMapper,
            SimulatorClient simulatorClient
    ) {
        this.diagnosisClient = diagnosisClient;
        this.gptEnrichmentService = gptEnrichmentService;
        this.dashboardPushService = dashboardPushService;
        this.simulatorSnapshotMapper = simulatorSnapshotMapper;
        this.dashboardDiagnosisMapper = dashboardDiagnosisMapper;
        this.dashboardCompatibilityMapper = dashboardCompatibilityMapper;
        this.simulatorClient = simulatorClient;
    }

    @Override
    /**
     * samples 기반 newer snapshot이 들어왔을 때의 자동 진단 경로다.
     */
    public void handleSimulatorSnapshot(SimulatorSnapshotRequest request) {
        AiDiagnosisRequest aiDiagnosisRequest = simulatorSnapshotMapper.toAiDiagnosisRequest(request);
        DiagnosisResult diagnosisResult = requestDiagnosisWithFallback(request, aiDiagnosisRequest);
        Optional<WatchGuidance> watchGuidance = enrichWatchGuidanceSafely(diagnosisResult, aiDiagnosisRequest);
        LightTelemetryMessage telemetry = toTelemetry(request);

        pushDashboardMessages(telemetry, diagnosisResult, watchGuidance);
    }

    @Override
    /**
     * 현재 local simulator가 보내는 legacy averaged Track B payload의 자동 진단 경로다.
     */
    public void handleLegacyTrackBRequest(LegacyTrackBRequest request) {
        DiagnosisResult diagnosisResult = buildLegacyFallbackDiagnosis(request);
        Optional<WatchGuidance> watchGuidance = enrichWatchGuidanceSafely(
                diagnosisResult,
                toLegacyAiDiagnosisRequest(request)
        );
        String gear = simulatorClient.getDrivingState()
                .map(com.savecar.backend.simulator.dto.SimulatorDrivingState::gear)
                .orElse("D");
        LightTelemetryMessage telemetry = new LightTelemetryMessage(
                request.vehicleId(),
                request.nodeSignals().speedObd().intValue(),
                request.nodeSignals().speedObd().intValue(),
                request.nodeSignals().engineRpm().intValue(),
                gear,
                request.windowEnd().toInstant()
        );

        pushDashboardMessages(telemetry, diagnosisResult, watchGuidance);
    }

    @Override
    /**
     * 사용자가 "진단 시작" 버튼을 눌렀을 때의 수동 진단 경로다.
     *
     * <p>현재는 simulator의 전용 10초 buffer 반환 endpoint가 없어서,
     * latest control과 driving state를 읽어 backend가 즉시 diagnosis 메시지를 구성한다.</p>
     */
    public void handleManualDiagnosisRequest(ManualDiagnosisRequest request) {
        var latestControl = simulatorClient.getLatestControl()
                .orElseThrow(() -> new IllegalStateException("Simulator latest control is unavailable."));
        var drivingState = simulatorClient.getDrivingState()
                .orElseThrow(() -> new IllegalStateException("Simulator driving state is unavailable."));
        boolean watch = latestControl.scenarioActive() && !"NORMAL".equalsIgnoreCase(latestControl.scenarioId());

        DiagnosisResult diagnosisResult = new DiagnosisResult(
                request.vehicleId(),
                Instant.now(),
                watch ? VehicleStatus.WATCH : VehicleStatus.NORMAL,
                watch ? 0.74 : 0.04,
                watch ? 0.24 : 0.0,
                watch ? List.of(new CauseCandidate(
                        latestControl.scenarioId().toLowerCase(Locale.ROOT).replace('_', '-'),
                        latestControl.scenarioLabel(),
                        0.78
                )) : List.of(),
                watch ? 0.78 : 0.97,
                List.of()
        );

        Optional<WatchGuidance> watchGuidance = enrichWatchGuidanceSafely(
                diagnosisResult,
                new AiDiagnosisRequest(
                        request.vehicleId(),
                        OffsetDateTime.now(),
                        "SIMULATOR_MANUAL_REQUEST",
                        latestControl.scenarioId(),
                        latestControl.scenarioActive(),
                        10,
                        1,
                        List.of()
                )
        );

        LightTelemetryMessage telemetry = new LightTelemetryMessage(
                request.vehicleId(),
                drivingState.speed(),
                drivingState.speed(),
                drivingState.rpm(),
                drivingState.gear(),
                Instant.now()
        );

        pushDashboardMessages(telemetry, diagnosisResult, watchGuidance);
    }

    /**
     * diagnosis client 호출이 실패하면 backend 내부 fallback diagnosis로 계속 흐름을 이어 간다.
     */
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

    /**
     * WATCH일 때만 GPT enrichment를 시도하고, 실패해도 diagnosis push는 계속 진행한다.
     */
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

    /**
     * newer snapshot에 대한 backend stub/fallback diagnosis를 만든다.
     */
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

    /**
     * legacy Track B payload에 대한 backend stub/fallback diagnosis를 만든다.
     */
    private DiagnosisResult buildLegacyFallbackDiagnosis(LegacyTrackBRequest request) {
        boolean watch = !"NORMAL".equalsIgnoreCase(request.scenarioTag());

        return new DiagnosisResult(
                request.vehicleId(),
                request.windowEnd().toInstant(),
                watch ? VehicleStatus.WATCH : VehicleStatus.NORMAL,
                watch ? 0.74 : 0.04,
                watch ? 0.24 : 0.0,
                watch ? List.of(new CauseCandidate(
                        request.scenarioTag().toLowerCase(Locale.ROOT).replace('_', '-'),
                        request.scenarioTag(),
                        0.78
                )) : List.of(),
                watch ? 0.78 : 0.97,
                List.of(
                        new EvidenceItem("egrError", request.ecuSignals().egrError(), 2.0, request.ecuSignals().egrError() - 2.0),
                        new EvidenceItem(
                                "dpfBank1DeltaPressure",
                                request.ecuSignals().dpfBank1DeltaPressure(),
                                1.2,
                                request.ecuSignals().dpfBank1DeltaPressure() - 1.2
                        ),
                        new EvidenceItem(
                                "exhaustPressureBank1",
                                request.ecuSignals().exhaustPressureBank1(),
                                1.5,
                                request.ecuSignals().exhaustPressureBank1() - 1.5
                        )
                )
        );
    }

    /**
     * legacy payload를 GPT enrichment용 최소 AI request 형태로 감싼다.
     */
    private AiDiagnosisRequest toLegacyAiDiagnosisRequest(LegacyTrackBRequest request) {
        return new AiDiagnosisRequest(
                request.vehicleId(),
                request.windowEnd(),
                "SIMULATOR_LEGACY_WINDOW",
                request.scenarioTag(),
                !"NORMAL".equalsIgnoreCase(request.scenarioTag()),
                10,
                1,
                List.of()
        );
    }

    /**
     * scenario id를 dashboard용 원인 후보 목록으로 바꾼다.
     */
    private List<CauseCandidate> buildFallbackCauses(SimulatorSnapshotRequest request) {
        String code = request.scenarioId()
                .toLowerCase(Locale.ROOT)
                .replace('_', '-');
        String label = request.scenarioLabel() == null || request.scenarioLabel().isBlank()
                ? request.scenarioId()
                : request.scenarioLabel();

        return List.of(new CauseCandidate(code, label, 0.78));
    }

    /**
     * stub diagnosis에서 dashboard에 보여 줄 핵심 근거 신호를 구성한다.
     */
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

    /**
     * 최신 주행 샘플을 Track A 스타일의 websocket telemetry 메시지로 바꾼다.
     */
    private LightTelemetryMessage toTelemetry(SimulatorSnapshotRequest request) {
        SimulatorSnapshotSample sample = request.samples().get(request.samples().size() - 1);
        return new LightTelemetryMessage(
                request.vehicleId(),
                sample.driving().speed(),
                sample.driving().speed(),
                sample.driving().rpm(),
                sample.driving().gear(),
                request.timestamp().toInstant()
        );
    }

    /**
     * telemetry, diagnosis, compatibility 메시지를 한 번에 dashboard로 push한다.
     */
    private void pushDashboardMessages(
            LightTelemetryMessage telemetry,
            DiagnosisResult diagnosisResult,
            Optional<WatchGuidance> watchGuidance
    ) {
        dashboardPushService.pushLightTelemetry(telemetry);
        dashboardPushService.pushDiagnosis(
                dashboardDiagnosisMapper.toDashboardDiagnosisMessage(diagnosisResult, watchGuidance)
        );
        dashboardPushService.pushDashboardCompatibility(
                dashboardCompatibilityMapper.toCompatibilityMessage(telemetry, diagnosisResult, watchGuidance)
        );
    }
}
