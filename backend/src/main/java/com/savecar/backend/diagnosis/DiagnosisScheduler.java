package com.savecar.backend.diagnosis;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
/**
 * 주기 진단 확장을 대비한 scheduler placeholder다.
 */
public class DiagnosisScheduler {

    @Scheduled(fixedRateString = "${savecar.simulator.poll-interval-ms:10000}")
    /**
     * 현재 구조에서는 simulator가 Track B를 push하므로 실제 polling은 하지 않는다.
     */
    public void requestTrackBWindowEveryTenSeconds() {
        // Current simulator pushes Track B snapshots to POST /sensor/data.
        // Backend does not poll for Track B in the current integration shape.
    }
}
