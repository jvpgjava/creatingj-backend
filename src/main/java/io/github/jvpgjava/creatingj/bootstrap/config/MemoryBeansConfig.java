package io.github.jvpgjava.creatingj.bootstrap.config;

import io.github.jvpgjava.creatingj.audit.application.port.out.AuditPort;
import io.github.jvpgjava.creatingj.common.application.port.out.ClockPort;
import io.github.jvpgjava.creatingj.memory.adapter.in.web.mapper.v1.MemoryHttpMapper;
import io.github.jvpgjava.creatingj.memory.application.port.out.UserMemoryStorePort;
import io.github.jvpgjava.creatingj.memory.application.usecase.ManageUserMemoriesInteractor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class MemoryBeansConfig {

    @Bean
    public ManageUserMemoriesInteractor manageUserMemoriesUseCase(
            UserMemoryStorePort memoryStore,
            AuditPort auditPort,
            ClockPort clock
    ) {
        return new ManageUserMemoriesInteractor(memoryStore, auditPort, clock);
    }

    @Bean
    public MemoryHttpMapper memoryHttpMapper(ObjectMapper objectMapper) {
        return new MemoryHttpMapper(objectMapper);
    }
}
