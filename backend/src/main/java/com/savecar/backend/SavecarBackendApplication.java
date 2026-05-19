package com.savecar.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
/**
 * Savecar backend의 Spring Boot 진입점이다.
 *
 * <p>이 애플리케이션은 Track A 실시간 주행값 수신, Track B 진단 요청 처리,
 * simulator 상태 조회, dashboard websocket push를 한곳에서 오케스트레이션한다.</p>
 */
public class SavecarBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(SavecarBackendApplication.class, args);
    }
}
