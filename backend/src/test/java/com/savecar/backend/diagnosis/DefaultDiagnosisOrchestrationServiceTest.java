package com.savecar.backend.diagnosis;

import com.savecar.backend.common.DiagnosisTriggerType;
import com.savecar.backend.common.VehicleStatus;
import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.GptEnrichmentService;
import com.savecar.backend.history.DiagnosisHistoryService;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.EcuWindowControlSnapshot;
import com.savecar.backend.simulator.dto.EcuWindowDerivedSignals;
import com.savecar.backend.simulator.dto.EcuWindowRawSignals;
import com.savecar.backend.simulator.dto.EcuWindowRequest;
import com.savecar.backend.simulator.dto.EcuWindowSample;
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
import java.util.Map;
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
    void handlesTrackBAutoDiagnosisAndSavesHistory() {
        DefaultDiagnosisOrchestrationService service = newService();
        EcuWindowRequest request = buildWindow("DIESEL-001", "DPF_BLOCKAGE", "2026-05-20T12:00:00Z", 43.0, 7.2, 112.0, 95.0);

        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenAnswer(invocation -> {
                    DiagnosisResult result = invocation.getArgument(0);
                    assertEquals(VehicleStatus.WATCH, result.status());
                    assertEquals("dpf-blockage", result.causeCandidates().get(0).code());
                    return message("diag-auto", DiagnosisTriggerType.AUTO, null, "DPF 막힘", VehicleStatus.WATCH);
                });
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        service.handleEcuWindowRequest(request);

        verify(diagnosisHistoryService).save(eq("DIESEL-001"), any());
        verify(dashboardPushService).pushLightTelemetry(any(LightTelemetryMessage.class));
        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
    }

    @Test
    void producesNormalFromNormalLikeSignalsEvenWhenScenarioTagIsNotNormal() {
        DefaultDiagnosisOrchestrationService service = newService();
        EcuWindowRequest request = buildWindow("DIESEL-001", "DPF_BLOCKAGE", "2026-05-20T12:00:00Z", 18.0, 2.4, 95.0, 88.0);

        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenAnswer(invocation -> {
                    DiagnosisResult result = invocation.getArgument(0);
                    assertEquals(VehicleStatus.NORMAL, result.status());
                    return message("diag-normal", DiagnosisTriggerType.AUTO, null, "정상 주행 상태", VehicleStatus.NORMAL);
                });
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        service.handleEcuWindowRequest(request);

        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
    }

    @Test
    void producesWatchForExhaustLikeSignals() {
        DefaultDiagnosisOrchestrationService service = newService();
        EcuWindowRequest request = buildWindow(
                "DIESEL-001",
                "EXHAUST_CATALYST_OVERHEAT",
                "2026-05-20T12:00:00Z",
                34.0,
                7.5,
                95.0,
                95.5
        );

        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenAnswer(invocation -> {
                    DiagnosisResult result = invocation.getArgument(0);
                    assertEquals(VehicleStatus.WATCH, result.status());
                    assertEquals("exhaust-catalyst-overheat", result.causeCandidates().get(0).code());
                    return message("diag-exhaust", DiagnosisTriggerType.AUTO, null, "배기/촉매 과열", VehicleStatus.WATCH);
                });
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        service.handleEcuWindowRequest(request);

        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
    }

    @Test
    void producesWatchForCoolingLikeSignals() {
        DefaultDiagnosisOrchestrationService service = newService();
        EcuWindowRequest request = buildWindow(
                "DIESEL-001",
                "COOLING_DEGRADATION",
                "2026-05-20T12:00:00Z",
                31.0,
                5.6,
                98.0,
                96.0
        );

        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenAnswer(invocation -> {
                    DiagnosisResult result = invocation.getArgument(0);
                    assertEquals(VehicleStatus.WATCH, result.status());
                    assertEquals("cooling-degradation", result.causeCandidates().get(0).code());
                    return message("diag-cooling", DiagnosisTriggerType.AUTO, null, "냉각성능 저하", VehicleStatus.WATCH);
                });
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        service.handleEcuWindowRequest(request);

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
                        buildWindow("DIESEL-001", "DPF_BLOCKAGE", recentStart.toString(), 43.0, 7.2, 112.0, 95.0),
                        recentStart.plusSeconds(10),
                        "D"
                )
        ));
        when(taskScheduler.schedule(runnableCaptor.capture(), any(Instant.class))).thenReturn(null);
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(new SimulatorDrivingState(18420.7, 0, 850, "P")));
        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-manual", DiagnosisTriggerType.MANUAL, "job-1", "DPF 막힘", VehicleStatus.WATCH));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        String jobId = service.handleManualDiagnosisRequest(new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start"));

        assertNotNull(jobId);
        runnableCaptor.getValue().run();

        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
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
                        buildWindow("DIESEL-001", "NORMAL", recentStart.toString(), 18.0, 2.4, 95.0, 88.0),
                        recentStart.plusSeconds(10),
                        "D"
                )
        ));
        when(taskScheduler.schedule(runnableCaptor.capture(), any(Instant.class))).thenReturn(null);
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(new SimulatorDrivingState(18420.7, 0, 850, "P")));
        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-manual-normal", DiagnosisTriggerType.MANUAL, "job-1", "정상 주행 상태", VehicleStatus.NORMAL));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        String jobId = service.handleManualDiagnosisRequest(new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start"));

        assertNotNull(jobId);
        runnableCaptor.getValue().run();

        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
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
                        buildWindow("DIESEL-001", "DPF_BLOCKAGE", "2099-05-20T12:00:05Z", 43.0, 7.2, 112.0, 95.0),
                        OffsetDateTime.parse("2099-05-20T12:00:15Z"),
                        "D"
                )
        ));
        when(simulatorClient.getDrivingState()).thenReturn(Optional.of(new SimulatorDrivingState(18420.7, 51, 2062, "D")));
        when(gptEnrichmentService.enrichIfWatch(any(), any())).thenReturn(Optional.empty());
        when(dashboardDiagnosisMapper.toDashboardDiagnosisMessage(any(), any(), any()))
                .thenReturn(message("diag-manual", DiagnosisTriggerType.MANUAL, "job-1", "DPF 막힘", VehicleStatus.WATCH));
        when(dashboardCompatibilityMapper.toCompatibilityMessage(any(), any(), any()))
                .thenReturn(new DashboardCompatibilityMessage(null, null, null));
        when(diagnosisHistoryService.save(eq("DIESEL-001"), any()))
                .thenAnswer(invocation -> invocation.getArgument(1));

        service.handleManualDiagnosisRequest(new ManualDiagnosisRequest("DIESEL-001", "dashboard", "manual-start"));
        runnableCaptor.getValue().run();

        verify(dashboardPushService).pushDiagnosis(any(DashboardDiagnosisMessage.class));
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
                        buildWindow("DIESEL-001", "NORMAL", "2020-05-20T12:00:05Z", 18.0, 2.4, 95.0, 88.0),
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
                "stub",
                10,
                30
        );
    }

    private EcuWindowRequest buildWindow(
            String vehicleId,
            String scenarioTag,
            String startTime,
            double loadMean,
            double fuelMean,
            double manifoldMean,
            double coolantMean
    ) {
        OffsetDateTime start = OffsetDateTime.parse(startTime);
        double dpfDeltaBase = switch (scenarioTag) {
            case "DPF_BLOCKAGE" -> 5.6;
            case "EXHAUST_CATALYST_OVERHEAT" -> 1.3;
            case "COOLING_DEGRADATION" -> 1.2;
            default -> 1.2;
        };
        double exhaustPressureBase = switch (scenarioTag) {
            case "DPF_BLOCKAGE" -> 3.5;
            case "EXHAUST_CATALYST_OVERHEAT" -> 1.6;
            case "COOLING_DEGRADATION" -> 1.5;
            default -> 1.5;
        };
        double dpfInletTempBase = switch (scenarioTag) {
            case "DPF_BLOCKAGE" -> 318.0;
            case "EXHAUST_CATALYST_OVERHEAT" -> 640.0;
            case "COOLING_DEGRADATION" -> 308.0;
            default -> 300.0;
        };
        List<EcuWindowSample> samples = List.of(
                sample(start, 2100.0, 48.0, loadMean - 1.0, coolantMean - 1.0, 42.0, fuelMean - 0.4, 35.0, manifoldMean - 1.0, 18.0, dpfDeltaBase - 0.2, exhaustPressureBase - 0.2, dpfInletTempBase - 10.0),
                sample(start.plusSeconds(1), 2150.0, 48.0, loadMean - 0.5, coolantMean - 0.5, 42.0, fuelMean - 0.2, 35.5, manifoldMean - 0.5, 18.2, dpfDeltaBase - 0.1, exhaustPressureBase - 0.1, dpfInletTempBase - 5.0),
                sample(start.plusSeconds(2), 2200.0, 48.0, loadMean, coolantMean, 43.0, fuelMean, 36.0, manifoldMean, 18.5, dpfDeltaBase, exhaustPressureBase, dpfInletTempBase),
                sample(start.plusSeconds(3), 2250.0, 49.0, loadMean + 0.5, coolantMean + 0.5, 43.0, fuelMean + 0.2, 36.0, manifoldMean + 0.5, 18.7, dpfDeltaBase + 0.1, exhaustPressureBase + 0.1, dpfInletTempBase + 5.0),
                sample(start.plusSeconds(4), 2300.0, 49.0, loadMean + 1.0, coolantMean + 1.0, 43.0, fuelMean + 0.4, 36.5, manifoldMean + 1.0, 19.0, dpfDeltaBase + 0.2, exhaustPressureBase + 0.2, dpfInletTempBase + 10.0),
                sample(start.plusSeconds(5), 2300.0, 49.0, loadMean + 1.0, coolantMean + 1.6, 44.0, fuelMean + 0.5, 36.5, manifoldMean + 1.2, 19.1, dpfDeltaBase + 0.2, exhaustPressureBase + 0.2, dpfInletTempBase + 12.0),
                sample(start.plusSeconds(6), 2280.0, 49.0, loadMean + 0.8, coolantMean + 2.6, 44.0, fuelMean + 0.3, 36.0, manifoldMean + 0.8, 18.9, dpfDeltaBase + 0.1, exhaustPressureBase + 0.1, dpfInletTempBase + 8.0),
                sample(start.plusSeconds(7), 2240.0, 48.0, loadMean + 0.3, coolantMean + 3.6, 43.0, fuelMean + 0.2, 35.5, manifoldMean + 0.3, 18.7, dpfDeltaBase, exhaustPressureBase, dpfInletTempBase + 3.0),
                sample(start.plusSeconds(8), 2200.0, 48.0, loadMean, coolantMean + 4.4, 43.0, fuelMean, 35.0, manifoldMean, 18.4, dpfDeltaBase - 0.1, exhaustPressureBase - 0.1, dpfInletTempBase - 2.0),
                sample(start.plusSeconds(9), 2160.0, 48.0, loadMean - 0.2, coolantMean + 5.2, 42.0, fuelMean - 0.1, 35.0, manifoldMean - 0.2, 18.2, dpfDeltaBase - 0.2, exhaustPressureBase - 0.2, dpfInletTempBase - 6.0)
        );

        return new EcuWindowRequest(
                vehicleId,
                "window-" + start.toEpochSecond(),
                start,
                start.plusSeconds(9),
                1,
                scenarioTag,
                scenarioTag,
                List.of(),
                samples
        );
    }

    private EcuWindowSample sample(
            OffsetDateTime time,
            double rpm,
            double speed,
            double load,
            double coolant,
            double intakeTemp,
            double fuel,
            double throttle,
            double manifold,
            double egrCommanded,
            double dpfDelta,
            double exhaustPressure,
            double dpfInletTemp
    ) {
        return new EcuWindowSample(
                time,
                new EcuWindowRawSignals(rpm, speed, load, coolant, intakeTemp, fuel, throttle, manifold),
                new EcuWindowDerivedSignals(egrCommanded, 6.0, exhaustPressure, dpfDelta, dpfInletTemp, 11.0, throttle),
                Map.of(),
                new EcuWindowControlSnapshot("D", 45.0, 0.0)
        );
    }

    private DashboardDiagnosisMessage message(
            String diagnosisId,
            DiagnosisTriggerType triggerType,
            String jobId,
            String title,
            VehicleStatus status
    ) {
        return new DashboardDiagnosisMessage(
                diagnosisId,
                Instant.parse("2026-05-20T12:00:10Z"),
                status == VehicleStatus.NORMAL,
                status,
                triggerType,
                jobId,
                title,
                status == VehicleStatus.WATCH ? 78 : 97,
                status == VehicleStatus.WATCH
                        ? "점검이 필요한 이상 신호입니다."
                        : "현재 수집된 기준값에서는 정상 범위입니다.",
                List.of(),
                List.of(),
                List.of(),
                null
        );
    }
}
