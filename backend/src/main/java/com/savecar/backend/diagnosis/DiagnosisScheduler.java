package com.savecar.backend.diagnosis;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DiagnosisScheduler {

    @Scheduled(fixedRateString = "${savecar.simulator.poll-interval-ms:10000}")
    public void requestTrackBWindowEveryTenSeconds() {
        // Current simulator pushes Track B snapshots to POST /sensor/data.
        // Backend does not poll for Track B in the current integration shape.
    }
}
