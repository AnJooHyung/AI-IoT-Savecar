package com.savecar.backend.diagnosis;

import com.savecar.backend.diagnosis.dto.CauseCandidate;
import com.savecar.backend.diagnosis.dto.ManualSymptomDiagnosisRequest;
import com.savecar.backend.diagnosis.dto.ManualSymptomDiagnosisResponse;
import com.savecar.backend.gpt.GptDiagnosisService;
import com.savecar.backend.gpt.dto.GptRankedCause;
import com.savecar.backend.gpt.dto.StructuredDiagnosisGptResponse;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class DefaultManualSymptomDiagnosisService implements ManualSymptomDiagnosisService {

    private static final String DEFAULT_VEHICLE_ID = "DIESEL-001";

    private final GptDiagnosisService gptDiagnosisService;

    public DefaultManualSymptomDiagnosisService(GptDiagnosisService gptDiagnosisService) {
        this.gptDiagnosisService = gptDiagnosisService;
    }

    @Override
    public ManualSymptomDiagnosisResponse diagnose(ManualSymptomDiagnosisRequest request) {
        StructuredDiagnosisGptResponse response = gptDiagnosisService.createManualDiagnosis(
                request.vehicleId() == null || request.vehicleId().isBlank() ? DEFAULT_VEHICLE_ID : request.vehicleId(),
                request.userSymptom()
        );
        return new ManualSymptomDiagnosisResponse(
                response.diagnosisType(),
                response.status(),
                response.userSymptom(),
                response.summary(),
                mapRankedCauses(response.rankedCauses()),
                response.actionGuide(),
                Boolean.TRUE.equals(response.needRepairShop()),
                response.disclaimer()
        );
    }

    private List<CauseCandidate> mapRankedCauses(List<GptRankedCause> rankedCauses) {
        if (rankedCauses == null) {
            return List.of();
        }
        return rankedCauses.stream()
                .map(cause -> new CauseCandidate(
                        normalizeCauseCode(cause.cause()),
                        cause.cause(),
                        resolvePrimaryScore(cause),
                        cause.rank(),
                        cause.priorityScore(),
                        cause.severityScore(),
                        cause.suspicionScore(),
                        cause.reason(),
                        cause.evidence() == null ? List.of() : cause.evidence(),
                        cause.checkItems() == null ? List.of() : cause.checkItems()
                ))
                .toList();
    }

    private double resolvePrimaryScore(GptRankedCause cause) {
        if (cause.priorityScore() != null) {
            return cause.priorityScore();
        }
        if (cause.suspicionScore() != null) {
            return cause.suspicionScore();
        }
        if (cause.severityScore() != null) {
            return cause.severityScore();
        }
        return 0.0;
    }

    private String normalizeCauseCode(String cause) {
        if (cause == null || cause.isBlank()) {
            return "unknown";
        }
        return cause.trim().toLowerCase()
                .replace('/', '-')
                .replace(' ', '-');
    }
}
