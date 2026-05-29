package com.savecar.backend.diagnosis.detail;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
public class InMemoryDetailedDiagnosisSessionService implements DetailedDiagnosisSessionService {

    private final ConcurrentHashMap<String, DetailedDiagnosisSession> sessions = new ConcurrentHashMap<>();

    @Override
    public DetailedDiagnosisSession save(DetailedDiagnosisSession session) {
        sessions.put(session.diagnosisId(), session);
        return session;
    }

    @Override
    public Optional<DetailedDiagnosisSession> findByDiagnosisId(String diagnosisId) {
        return Optional.ofNullable(sessions.get(diagnosisId));
    }
}
