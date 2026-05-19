package com.savecar.backend.common;

/**
 * Track A와 simulator 상태 조회에서 공통으로 사용하는 기어 값이다.
 *
 * <p>현재 시스템은 주행 상태를 단순화해서 P, R, N, D만 허용한다.</p>
 */
public enum GearPosition {
    P,
    R,
    N,
    D
}
