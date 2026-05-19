package com.savecar.backend.history;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 진단 이력 저장소 접근을 위한 repository skeleton이다.
 */
public interface DiagnosisHistoryRepository extends JpaRepository<DiagnosisHistory, Long> {
}
