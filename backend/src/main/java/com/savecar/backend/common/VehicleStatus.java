package com.savecar.backend.common;

/**
 * Savecar 전체에서 사용하는 차량 상태 enum이다.
 *
 * <p>현재 프로젝트 규칙상 상태는 NORMAL과 WATCH만 사용하며,
 * RISK, CRITICAL, DANGER는 도입하지 않는다.</p>
 */
public enum VehicleStatus {
    NORMAL,
    WATCH
}
