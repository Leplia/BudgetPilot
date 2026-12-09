package org.budget.authservice.grpc;

import io.grpc.BindableService;
import org.budget.commonaudit.grpc.GrpcChannel;
import org.budget.commonaudit.grpc.GrpcServerRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/** gRPC-сервер authservice и канал к groupservice. */
@Configuration
public class GrpcConfig {

    @Bean
    public GrpcServerRunner grpcServer(@Value("${grpc.server.port}") int port,
                                       @Value("${grpc.server.in-process-name:}") String inProcessName,
                                       List<BindableService> services) {
        return new GrpcServerRunner(port, inProcessName, services);
    }

    @Bean
    public GrpcChannel groupServiceChannel(@Value("${grpc.client.group.address}") String address,
                                           @Value("${grpc.client.timeout-ms:2000}") long timeoutMs,
                                           @Value("${grpc.client.max-attempts:3}") int maxAttempts) {
        return new GrpcChannel(address, "budget.group.v1.GroupService", timeoutMs, maxAttempts);
    }
}
