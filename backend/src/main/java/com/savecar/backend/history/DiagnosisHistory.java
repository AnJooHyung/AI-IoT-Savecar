package com.savecar.backend.history;

import com.savecar.backend.common.VehicleStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
/**
 * 향후 Track B 진단 이력을 저장하기 위한 JPA 엔티티다.
 */
public class DiagnosisHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String vehicleId;

    private Instant diagnosedAt;

    @Enumerated(EnumType.STRING)
    private VehicleStatus status;

    private Double anomalyScore;

    private Double thresholdExcess;

    protected DiagnosisHistory() {
    }

    public DiagnosisHistory(
            String vehicleId,
            Instant diagnosedAt,
            VehicleStatus status,
            Double anomalyScore,
            Double thresholdExcess
    ) {
        this.vehicleId = vehicleId;
        this.diagnosedAt = diagnosedAt;
        this.status = status;
        this.anomalyScore = anomalyScore;
        this.thresholdExcess = thresholdExcess;
    }

    public Long getId() {
        return id;
    }

    public String getVehicleId() {
        return vehicleId;
    }

    public Instant getDiagnosedAt() {
        return diagnosedAt;
    }

    public VehicleStatus getStatus() {
        return status;
    }

    public Double getAnomalyScore() {
        return anomalyScore;
    }

    public Double getThresholdExcess() {
        return thresholdExcess;
    }
}
