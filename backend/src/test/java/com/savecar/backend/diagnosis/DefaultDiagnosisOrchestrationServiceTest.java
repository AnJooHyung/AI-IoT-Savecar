package com.savecar.backend.diagnosis;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.gpt.GptEnrichmentService;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.LegacyEcuSignals;
import com.savecar.backend.simulator.dto.LegacyNodeSignals;
import com.savecar.backend.simulator.dto.LegacyTrackBRequest;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.simulator.dto.SimulatorDiagnosisWindow;
import com.savecar.backend.simulator.dto.SimulatorDrivingState;
import com.savecar.backend.simulator.dto.SimulatorLatestControl;
import com.savecar.backend.telemetry.dto.LightTelemetryMessage;
import com.savecar.backend.websocket.DashboardCompatibilityMapper;
import com.savecar.backend.websocket.DashboardCompatibilityMessage;
import com.savecar.backend.websocket.DashboardDiagnosisMapper;
import com.savecar.backend.websocket.DashboardDiagnosisMessage;
import com.savecar.backend.websocket.DashboardPushService;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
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
        LegacyTrackBRequest request = buildWindow("DIESEL-001", "DPF_BLOCKAGE", "2026-05-20T12:00:00Z");

        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(new SimulatorDrivingState(18420.7, 0, 820, "P")));
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-auto", DiagnosisTriggerType.AUTO, null, "DPF 막힘"));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        service.handleLegacyTrackBRequest(request);

        verify(diagnosisHistoryService).save(eq("DIESEL-001"), any());
        verify(dashboardPushService).pushLightTelemetry(any(LightTelemetryMessage.class));
        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
    }

    @Test
    void startsManualDiagnosisInParkUsingPinnedWindow() {
        DefaultDiagnosisOrchestrationService service = newService();
        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);
        OffsetDateTime recentStart = OffsetDateTime.now().minusSeconds(10);

        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "P", "DPF_BLOCKAGE", "SMELL_EXHAUST", "DPF 막힘", true, 0, 100)
        ));
        when(simulatorClient.getLatestDiagnosisWindow()).thenReturn(Optional.of(
                new SimulatorDiagnosisWindow(
                        true,
                        buildWindow("DIESEL-001", "DPF_BLOCKAGE", recentStart),
                        recentStart.plusSeconds(10),
                        "D"
                )
        ));
        when(taskScheduler.schedule(runnableCaptor.capture(), any(Instant.class))).thenReturn(null);
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(new SimulatorDrivingState(18420.7, 0, 850, "P")));
        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-manual", DiagnosisTriggerType.MANUAL, "job-1", "DPF 막힘"));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        String jobId = service.handleManualDiagnosisRequest(new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start"));

        assertNotNull(jobId);
        runnableCaptor.getValue().run();

        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
        verify(diagnosisHistoryService).save(eq("DIESEL-001"), any());
    }

    @Test
    void startsManualDiagnosisInParkEvenWhenPinnedWindowScenarioDiffersFromCurrentSelection() {
        DefaultDiagnosisOrchestrationService service = newService();
        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);
        OffsetDateTime recentStart = OffsetDateTime.now().minusSeconds(10);

        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "P", "DPF_BLOCKAGE", "SMELL_EXHAUST", "DPF 막힘", true, 0, 100)
        ));
        when(simulatorClient.getLatestDiagnosisWindow()).thenReturn(Optional.of(
                new SimulatorDiagnosisWindow(
                        true,
                        buildWindow("DIESEL-001", "NORMAL", recentStart),
                        recentStart.plusSeconds(10),
                        "D"
                )
        ));
        when(taskScheduler.schedule(runnableCaptor.capture(), any(Instant.class))).thenReturn(null);
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(new SimulatorDrivingState(18420.7, 0, 850, "P")));
        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-manual-normal", DiagnosisTriggerType.MANUAL, "job-1", "정상 주행 상태"));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        String jobId = service.handleManualDiagnosisRequest(new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start"));

        assertNotNull(jobId);
        runnableCaptor.getValue().run();

        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
        verify(diagnosisHistoryService).save(eq("DIESEL-001"), any());
    }

    @Test
    void rejectsManualDiagnosisInParkWhenPinnedWindowIsUnavailable() {
        DefaultDiagnosisOrchestrationService service = newService();

        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "P", "DPF_BLOCKAGE", "SMELL_EXHAUST", "DPF 막힘", true, 0, 100)
        ));
        when(simulatorClient.getLatestDiagnosisWindow()).thenReturn(Optional.empty());

        assertThrows(
                ManualDiagnosisStartRejectedException.class,
                () -> service.handleManualDiagnosisRequest(new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start"))
        );
    }

    @Test
    void schedulesDriveGearManualDiagnosisAndPublishesOnlyWhenNewWindowArrives() {
        DefaultDiagnosisOrchestrationService service = newService();
        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "D", "DPF_BLOCKAGE", "SMELL_EXHAUST", "DPF 막힘", true, 25, 0)
        ));
        when(taskScheduler.schedule(runnableCaptor.capture(), any(Instant.class))).thenReturn(null);
        when(simulatorClient.getLatestDiagnosisWindow()).thenReturn(Optional.of(
                new SimulatorDiagnosisWindow(
                        true,
                        buildWindow("DIESEL-001", "DPF_BLOCKAGE", "2099-05-20T12:00:05Z"),
                        OffsetDateTime.parse("2099-05-20T12:00:15Z"),
                        "D"
                )
        ));
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(new SimulatorDrivingState(18420.7, 51, 2062, "D")));
        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-manual", DiagnosisTriggerType.MANUAL, "job-1", "DPF 막힘"));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        service.handleManualDiagnosisRequest(new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start"));
        runnableCaptor.getValue().run();

        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
        verify(diagnosisHistoryService).save(eq("DIESEL-001"), any());
    }

    @Test
    void doesNotPublishDriveGearManualDiagnosisWhenNoFreshWindowArrives() {
        DefaultDiagnosisOrchestrationService service = newService();
        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        when(simulatorClient.getLatestControl()).thenReturn(Optional.of(
                new SimulatorLatestControl("DIESEL-001", "D", "DPF_BLOCKAGE", "SMELL_EXHAUST", "DPF 막힘", true, 25, 0)
        ));
        when(taskScheduler.schedule(runnableCaptor.capture(), any(Instant.class))).thenReturn(null);
        when(simulatorClient.getLatestDiagnosisWindow()).thenReturn(Optional.of(
                new SimulatorDiagnosisWindow(
                        true,
                        buildWindow("DIESEL-001", "NORMAL", "2020-05-20T12:00:05Z"),
                        OffsetDateTime.parse("2020-05-20T12:00:15Z"),
                        "D"
                )
        ));

        service.handleManualDiagnosisRequest(new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start"));
        runnableCaptor.getValue().run();

        verify(dashboardPushService, never()).pushDiagnosis(any(DashboardDiagnosisMessage.class));
        verify(diagnosisHistoryService, never()).save(eq("DIESEL-001"), any());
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
                10,
                30
        );
    }

    private LegacyTrackBRequest buildWindow(String vehicleId, String scenarioTag, String startTime) {
        return buildWindow(vehicleId, scenarioTag, OffsetDateTime.parse(startTime));
    }

    private LegacyTrackBRequest buildWindow(String vehicleId, String scenarioTag, OffsetDateTime start) {
        return new LegacyTrackBRequest(
                vehicleId,
                start,
                start.plusSeconds(10),
                new LegacyEcuSignals(42.0, 69.0, 8.0, 1.56, 6.82, 12.0, 0.5, 5.1, 2.14, 256.47, 45.0),
                new LegacyNodeSignals(3200.0, 78.0, 45.0, 40.0, 45.0, 0.0),
                scenarioTag
        );
    }

    private DashboardDiagnosisMessage message(String diagnosisId, DiagnosisTriggerType triggerType, String jobId, String title) {
        return new DashboardDiagnosisMessage(
                diagnosisId,
                Instant.parse("2026-05-20T12:00:10Z"),
                false,
                VehicleStatus.WATCH,
                triggerType,
                jobId,
                title,
                78,
                "점검이 필요한 이상 신호입니다.",
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }
}
