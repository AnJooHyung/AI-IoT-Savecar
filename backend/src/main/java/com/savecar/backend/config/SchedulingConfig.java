package com.savecar.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
/**
 * scheduler 기반 배치 작업을 켜는 설정이다.
 *
 * <p>현재는 Track B 진단용 주기 작업이나 향후 상태 polling 확장을 위해
 * scheduling 인프라를 준비해 두는 역할을 한다.</p>
 */
public class SchedulingConfig {
}
