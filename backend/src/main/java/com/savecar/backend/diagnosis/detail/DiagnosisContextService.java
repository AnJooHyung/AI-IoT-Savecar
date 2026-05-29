package com.savecar.backend.diagnosis.detail;

import java.util.Optional;

public interface DiagnosisContextService {

    void save(DiagnosisContext context);

    Optional<DiagnosisContext> findByDiagnosisId(String diagnosisId);
}
