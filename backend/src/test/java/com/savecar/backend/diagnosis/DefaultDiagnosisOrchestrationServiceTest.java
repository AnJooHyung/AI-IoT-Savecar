package com.savecar.backend.diagnosis;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.diagnosis.detail.DetailedDiagnosisScoreCalculator;
import com.savecar.backend.diagnosis.detail.DiagnosisContextService;
import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.DiagnosisEvaluation;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.GptDiagnosisService;
import com.savecar.backend.gpt.dto.GptRankedCause;
import com.savecar.backend.gpt.dto.StructuredDiagnosisGptResponse;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.EcuWindowControlSnapshot;
import com.savecar.backend.simulator.dto.EcuWindowDerivedSignals;
import com.savecar.backend.simulator.dto.EcuWindowRawSignals;
import com.savecar.backend.simulator.dto.EcuWindowRequest;
import com.savecar.backend.simulator.dto.EcuWindowSample;
import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import com.savecar.backend.websocket.DashboardCompatibilityMapper;
import com.savecar.backend.websocket.DashboardCompatibilityMessage;
import com.savecar.backend.websocket.DashboardDiagnosisMapper;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import com.savecar.backend.websocket.DashboardPushService;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.TaskScheduler;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultDiagnosisOrchestrationServiceTest {

    @Mock private DiagnosisClient diagnosisClient;
    @Mock private DashboardPushService dashboardPushService;
    @Mock private SimulatorSnapshotMapper simulatorSnapshotMapper;
    @Mock private DashboardDiagnosisMapper dashboardDiagnosisMapper;
    @Mock private DashboardCompatibilityMapper dashboardCompatibilityMapper;
    @Mock private SimulatorClient simulatorClient;
    @Mock private DiagnosisHistoryService diagnosisHistoryService;
    @Mock private DiagnosisContextService diagnosisContextService;
    @Mock private GptDiagnosisService gptDiagnosisService;
    @Mock private TaskScheduler taskScheduler;

    private final Executor directExecutor = Runnable::run;

    @Test
    void handlesTrackBAutoDiagnosisThroughDiagnosisClient() {
        DefaultDiagnosisOrchestrationService service = newService();
        EcuWindowRequest request = buildWindow("DIESEL-001", "EXHAUST_CATALYST_OVERHEAT");

        when(diagnosisClient.evaluateDiagnosis(any())).thenReturn(DiagnosisEvaluation.fromResult(watchResult("DIESEL-001")));
        when(gptDiagnosisService.createAutoDiagnosis(any(), any())).thenReturn(autoResponse());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-auto", DiagnosisTriggerType.AUTO, VehicleStatus.WATCH));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any())).thenAnswer(invocation -> invocation.getArgument(1));

        assertDoesNotThrow(() -> service.handleEcuWindowRequest(request));

        verify(diagnosisClient).evaluateDiagnosis(any());
        verify(gptDiagnosisService).createAutoDiagnosis(any(), any());
        verify(dashboardPushService).pushLightTelemetry(any(LightTelemetryMessage.class));
        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
        verify(diagnosisContextService).save(any());
    }

    private DefaultDiagnosisOrchestrationService newService() {
        return new DefaultDiagnosisOrchestrationService(
                diagnosisClient,
                dashboardPushService,
                simulatorSnapshotMapper,
                dashboardDiagnosisMapper,
                dashboardCompatibilityMapper,
                simulatorClient,
                diagnosisHistoryService,
                diagnosisContextService,
                new DetailedDiagnosisScoreCalculator(),
                gptDiagnosisService,
                taskScheduler,
                directExecutor,
                10,
                30
        );
    }

    private DiagnosisResult watchResult(String vehicleId) {
        return new DiagnosisResult(
                vehicleId,
                Instant.parse("2026-05-20T12:00:10Z"),
                VehicleStatus.WATCH,
                0.82,
                0.18,
                List.of(new CauseCandidate("exhaust-catalyst-overheat", "배기촉매 과열", 82.0)),
                0.88,
                List.of()
        );
    }

    private StructuredDiagnosisGptResponse autoResponse() {
        return new StructuredDiagnosisGptResponse(
                "AUTO_DIAGNOSIS",
                "WATCH",
                null,
                "요약",
                List.of(new GptRankedCause(
                        1,
                        "배기촉매 과열",
                        84,
                        78,
                        null,
                        "설명",
                        List.of("근거"),
                        List.of("확인사항")
                )),
                List.of("조치"),
                true,
                "안내"
        );
    }

    private EcuWindowRequest buildWindow(String vehicleId, String scenarioTag) {
        OffsetDateTime start = OffsetDateTime.parse("2026-05-20T12:00:00Z");
        return new EcuWindowRequest(
                vehicleId,
                "window-1",
                start,
                start.plusSeconds(9),
                1,
                scenarioTag,
                scenarioTag,
                List.of(),
                List.of(
                        new EcuWindowSample(
                                start,
                                new EcuWindowRawSignals(2200.0, 48.0, 42.0, 96.0, 48.0, 7.2, 35.0, 84.0),
                                new EcuWindowDerivedSignals(18.0, 7.1, 2.8, 3.9, 465.0, 11.2, 33.0),
                                Map.of(),
                                new EcuWindowControlSnapshot("D", 45.0, 0.0)
                        )
                )
        );
    }

    private DashboardDiagnosisMessage message(String diagnosisId, DiagnosisTriggerType triggerType, VehicleStatus status) {
        return new DashboardDiagnosisMessage(
                diagnosisId,
                Instant.parse("2026-05-20T12:00:10Z"),
                status == VehicleStatus.NORMAL,
                status,
                triggerType,
                null,
                status == VehicleStatus.WATCH ? "배기촉매 과열" : "정상 주행 상태",
                status == VehicleStatus.WATCH ? 84 : 97,
                status == VehicleStatus.WATCH ? "점검 우선순위를 확인해주세요." : "정상 범위입니다.",
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }
}
