package org.budget.commonaudit.grpc;

import io.grpc.*;
import io.grpc.inprocess.InProcessServerBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * gRPC-сервер сервиса: стартует и останавливается вместе с приложением.
 * Если задано inProcessName (тесты), сервер работает внутри JVM без сети.
 */
public class GrpcServerRunner implements SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(GrpcServerRunner.class);

    private final int port;
    private final String inProcessName;
    private final List<BindableService> services;
    private Server server;

    public GrpcServerRunner(int port, String inProcessName, List<BindableService> services) {
        this.port = port;
        this.inProcessName = inProcessName;
        this.services = services;
    }

    @Override
    public void start() {
        ServerBuilder<?> builder = inProcessName == null || inProcessName.isBlank()
                ? Grpc.newServerBuilderForPort(port, InsecureServerCredentials.create())
                : InProcessServerBuilder.forName(inProcessName).directExecutor(); // тесты: вызов в потоке теста и его транзакции
        GrpcServerInterceptor interceptor = new GrpcServerInterceptor();
        services.forEach(s -> builder.addService(ServerInterceptors.intercept(s, interceptor)));
        try {
            server = builder.build().start();
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось запустить gRPC-сервер на порту " + port, e);
        }
        log.info("gRPC-сервер запущен ({}), сервисы: {}",
                inProcessName == null || inProcessName.isBlank() ? "порт " + port : "in-process " + inProcessName,
                services.stream().map(s -> s.bindService().getServiceDescriptor().getName()).toList());
    }

    @Override
    public void stop() {
        if (server != null) {
            server.shutdown();
            try {
                server.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            server = null;
        }
    }

    @Override
    public boolean isRunning() {
        return server != null;
    }
}
