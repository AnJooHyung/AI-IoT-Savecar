package com.savecar.backend.common;

/**
 * diagnosis가 어떤 경로로 생성됐는지 구분하는 공통 enum이다.
 * dashboard는 AUTO 결과와 MANUAL 결과를 같은 topic에서 받기 때문에 이 값으로 흐름을 구분한다.
 */
public enum DiagnosisTriggerType {
    AUTO,
    MANUAL
}
