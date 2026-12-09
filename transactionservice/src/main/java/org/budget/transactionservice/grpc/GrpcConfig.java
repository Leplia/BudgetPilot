package org.budget.transactionservice.grpc;

import org.budget.commonaudit.grpc.GrpcChannel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** gRPC-канал к groupservice: timeout на вызов и ограниченное число повторов при UNAVAILABLE. */
@Configuration
public class GrpcConfig {

    @Bean
    public GrpcChannel groupServiceChannel(@Value("${grpc.client.group.address}") String address,
                                           @Value("${grpc.client.timeout-ms:2000}") long timeoutMs,
                                           @Value("${grpc.client.max-attempts:3}") int maxAttempts) {
        return new GrpcChannel(address, "budget.group.v1.GroupService", timeoutMs, maxAttempts);
    }
}
