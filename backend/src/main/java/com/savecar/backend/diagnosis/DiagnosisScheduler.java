package com.savecar.backend.diagnosis;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class DiagnosisScheduler {

    @Scheduled(fixedRateString = "${savecar.simulator.poll-interval-ms:10000}")
    public void requestTrackBWindowEveryTenSeconds() {
        // Scheduler skeleton for the periodic simulator Track B request flow.
    }
}
