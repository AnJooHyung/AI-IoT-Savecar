package com.savecar.backend.diagnosis;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.diagnosis.dto.AiDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.GptEnrichmentService;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.LegacyEcuSignals;
import com.savecar.backend.simulator.dto.LegacyNodeSignals;
import com.savecar.backend.simulator.dto.LegacyTrackBRequest;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorLatestControl;
import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import com.savecar.backend.websocket.DashboardCompatibilityMapper;
import com.savecar.backend.websocket.DashboardCompatibilityMessage;
import com.savecar.backend.websocket.DashboardDiagnosisMapper;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import com.savecar.backend.websocket.DashboardPushService;
import com.savecar.backend.websocket.DiagnosisMessageContext;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.TaskScheduler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultDiagnosisOrchestrationServiceTest {

    @Mock
    private DiagnosisClient diagnosisClient;

    @Mock
    private GptEnrichmentService gptEnrichmentService;

    @Mock
    private DashboardPushService dashboardPushService;

    @Mock
    private SimulatorSnapshotMapper simulatorSnapshotMapper;

    @Mock
    private DashboardDiagnosisMapper dashboardDiagnosisMapper;

    @Mock
    private DashboardCompatibilityMapper dashboardCompatibilityMapper;

    @Mock
    private SimulatorClient simulatorClient;

    @Mock
    private DiagnosisHistoryService diagnosisHistoryService;

    @Mock
    private TaskScheduler taskScheduler;

    @Test
    void handlesLegacyTrackBAutoDiagnosisAndSavesHistory() {
        DefaultDiagnosisOrchestrationService service = newService();
        LegacyTrackBRequest request = new LegacyTrackBRequest(
                "DIESEL-001",
                OffsetDateTime.parse("2026-05-20T12:00:00Z"),
                OffsetDateTime.parse("2026-05-20T12:00:10Z"),
                new LegacyEcuSignals(42.0, 69.0, 8.0, 1.56, 6.82, 12.0, 0.5, 5.1, 2.14, 256.47, 45.0),
                new LegacyNodeSignals(3200.0, 78.0, 45.0, 40.0, 45.0, 0.0),
                "SMELL_EXHAUST"
        );

        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(new SimulatorDrivingState(18420.7, 0, 820, "P")));
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any())).thenReturn(watchMessage(null, DiagnosisTriggerType.AUTO));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any())).thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any())).thenAnswer(invocation -> invocation.getArgument(1));

        service.handleLegacyTrackBRequest(request);

        verify(diagnosisHistoryService).save(eq("DIESEL-001"), any());
        verify(dashboardPushService).pushLightTelemetry(any(LightTelemetryMessage.class));
        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
        verify(dashboardPushService).pushDashboardCompatibility(any(DashboardCompatibilityMessage.class));
    }

    @Test
    void schedulesManualDiagnosisAndPublishesAfterDelay() {
        DefaultDiagnosisOrchestrationService service = newService();
        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        when(taskScheduler.schedule(runnableCaptor.capture(), any(Instant.class))).thenReturn(null);
        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "D", "NORMAL", "정상 주행", false, 25, 0)
        ));
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(
                new SimulatorDrivingState(18420.7, 51, 2062, "D")
        ));
        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any())).thenAnswer(invocation -> {
            DiagnosisMessageContext context = invocation.getArgument(2);
            return normalMessage(context.jobId(), context.triggerType());
        });
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any())).thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any())).thenAnswer(invocation -> invocation.getArgument(1));

        String jobId = service.handleManualDiagnosisRequest(
                new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start")
        );

        assertNotNull(jobId);
        runnableCaptor.getValue().run();

        verify(diagnosisHistoryService).save(eq("DIESEL-001"), any());
        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
    }

    private DefaultDiagnosisOrchestrationService newService() {
        return new DefaultDiagnosisOrchestrationService(
                diagnosisClient,
                gptEnrichmentService,
                dashboardPushService,
                simulatorSnapshotMapper,
                dashboardDiagnosisMapper,
                dashboardCompatibilityMapper,
                simulatorClient,
                diagnosisHistoryService,
                taskScheduler,
                10
        );
    }

    private DashboardDiagnosisMessage watchMessage(String jobId, DiagnosisTriggerType triggerType) {
        return new DashboardDiagnosisMessage(
                "diag-watch",
                Instant.parse("2026-05-20T12:00:10Z"),
                false,
                VehicleStatus.WATCH,
                triggerType,
                jobId,
                "배기 이상",
                78,
                "주의가 필요한 결과입니다.",
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }

    private DashboardDiagnosisMessage normalMessage(String jobId, DiagnosisTriggerType triggerType) {
        return new DashboardDiagnosisMessage(
                "diag-normal",
                Instant.parse("2026-05-20T12:00:20Z"),
                true,
                VehicleStatus.NORMAL,
                triggerType,
                jobId,
                "정상 주행 상태",
                97,
                "현재 수집된 기준값에서는 정상 범위입니다.",
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }
}
