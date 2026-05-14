package com.savecar.backend.diagnosis;

import com.savecar.backend.diagnosis.client.DiagnosisClient;
import com.savecar.backend.diagnosis.dto.DiagnosisResult;
import com.savecar.backend.gpt.GptEnrichmentService;
import com.savecar.backend.gpt.dto.WatchGuidance;
import com.savecar.backend.simulator.client.SimulatorClient;
import com.savecar.backend.simulator.dto.EcuWindow;
import com.savecar.backend.simulator.dto.ManualDiagnosisRequest;
import com.savecar.backend.websocket.DashboardPushService;
import com.savecar.backend.websocket.DiagnosisPushMessage;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class DefaultDiagnosisOrchestrationService implements DiagnosisOrchestrationService {

    private final SimulatorClient simulatorClient;
    private final DiagnosisClient diagnosisClient;
    private final GptEnrichmentService gptEnrichmentService;
    private final DashboardPushService dashboardPushService;

    public DefaultDiagnosisOrchestrationService(
            SimulatorClient simulatorClient,
            DiagnosisClient diagnosisClient,
            GptEnrichmentService gptEnrichmentService,
            DashboardPushService dashboardPushService
    ) {
        this.simulatorClient = simulatorClient;
        this.diagnosisClient = diagnosisClient;
        this.gptEnrichmentService = gptEnrichmentService;
        this.dashboardPushService = dashboardPushService;
    }

    @Override
    public void handleAutomaticWindow(EcuWindow window) {
        publishDiagnosis(window);
    }

    @Override
    public void requestManualDiagnosis(ManualDiagnosisRequest request) {
        simulatorClient.requestLatestDiagnosisWindow(request).ifPresent(this::publishDiagnosis);
    }

    private void publishDiagnosis(EcuWindow window) {
        DiagnosisResult diagnosisResult = diagnosisClient.requestDiagnosis(window);
        Optional<WatchGuidance> watchGuidance = gptEnrichmentService.enrichIfWatch(diagnosisResult, window);

        dashboardPushService.pushDiagnosis(
                new DiagnosisPushMessage(null, diagnosisResult, watchGuidance.orElse(null))
        );
    }
}
