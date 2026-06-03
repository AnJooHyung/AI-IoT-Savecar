package com.savecar.backend.diagnosis.detail;

import java.util.Optional;

public interface DetailedDiagnosisSessionService {

    DetailedDiagnosisSession save(DetailedDiagnosisSession session);

    Optional<DetailedDiagnosisSession> findByDiagnosisId(String diagnosisId);
}
