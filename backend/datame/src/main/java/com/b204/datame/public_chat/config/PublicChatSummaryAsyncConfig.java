package com.b204.datame.public_chat.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class PublicChatSummaryAsyncConfig {
    public static final String SUMMARY_EXECUTOR = "publicChatSummaryExecutor";

    @Bean(SUMMARY_EXECUTOR)
    public ThreadPoolTaskExecutor publicChatSummaryExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("public-chat-summary-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(210);
        return executor;
    }
}
