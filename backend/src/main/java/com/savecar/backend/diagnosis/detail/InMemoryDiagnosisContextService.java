package com.savecar.backend.diagnosis.detail;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
public class InMemoryDiagnosisContextService implements DiagnosisContextService {

    private final ConcurrentHashMap<String, DiagnosisContext> contexts = new ConcurrentHashMap<>();

    @Override
    public void save(DiagnosisContext context) {
        contexts.put(context.diagnosisId(), context);
    }

    @Override
    public Optional<DiagnosisContext> findByDiagnosisId(String diagnosisId) {
        return Optional.ofNullable(contexts.get(diagnosisId));
    }
}
