package com.example.fpvmaintenance.grpc;

import io.grpc.BindableService;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.TimeUnit;

@Slf4j
public class GrpcServerLifecycle implements SmartLifecycle {

    private final int port;
    private final BindableService service;
    private Server server;

    public GrpcServerLifecycle(int port, BindableService service) {
        this.port = port;
        this.service = service;
    }

    @Override
    public synchronized void start() {
        try {
            server = ServerBuilder.forPort(port).addService(service).build().start();
            log.info("gRPC-сервер обслуговування запущено на порту {}", server.getPort());
        } catch (IOException e) {
            throw new UncheckedIOException("Не вдалося запустити gRPC-сервер на порту " + port, e);
        }
    }

    @Override
    public synchronized void stop() {
        if (server == null) {
            return;
        }
        server.shutdown();
        try {
            if (!server.awaitTermination(5, TimeUnit.SECONDS)) {
                server.shutdownNow();
            }
        } catch (InterruptedException e) {
            server.shutdownNow();
            Thread.currentThread().interrupt();
        }
        log.info("gRPC-сервер обслуговування зупинено");
        server = null;
    }

    @Override
    public synchronized boolean isRunning() {
        return server != null && !server.isShutdown();
    }

    public synchronized int getPort() {
        return server == null ? -1 : server.getPort();
    }
}
