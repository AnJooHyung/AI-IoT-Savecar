package com.savecar.backend.diagnosis;

import java.util.concurrent.Executor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class DiagnosisExecutionConfig {

    @Bean(name = "autoDiagnosisExecutor")
    public Executor autoDiagnosisExecutor(
            @Value("${savecar.diagnosis.auto-executor-core-pool-size:1}") int corePoolSize,
            @Value("${savecar.diagnosis.auto-executor-max-pool-size:1}") int maxPoolSize,
            @Value("${savecar.diagnosis.auto-executor-queue-capacity:64}") int queueCapacity
    ) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("savecar-auto-diagnosis-");
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.initialize();
        return executor;
    }
}
