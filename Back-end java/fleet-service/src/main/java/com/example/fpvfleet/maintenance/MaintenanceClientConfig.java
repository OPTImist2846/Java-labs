package com.example.fpvfleet.maintenance;

import com.example.fpvfleet.maintenance.grpc.GrpcMaintenanceAdapter;
import com.example.fpvfleet.maintenance.http.HttpMaintenanceAdapter;
import com.example.fpvfleet.maintenance.http.MaintenanceHttpApi;
import io.grpc.ManagedChannelBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.net.http.HttpClient;

@Slf4j
@Configuration
@EnableConfigurationProperties(MaintenanceClientProperties.class)
public class MaintenanceClientConfig {

    @Bean
    public MaintenanceClient maintenanceClient(MaintenanceClientProperties properties) {
        MaintenanceClientProperties.Transport transport = properties.transport();
        if (transport == null) {
            throw new IllegalStateException("Не задано maintenance.client.transport: очікується http або grpc");
        }
        log.info("Клієнт сервісу обслуговування використовує транспорт {}", transport);
        return switch (transport) {
            case HTTP -> httpClient(requireConfigured(properties.http(), "maintenance.client.http"));
            case GRPC -> grpcClient(requireConfigured(properties.grpc(), "maintenance.client.grpc"));
        };
    }

    static HttpMaintenanceAdapter httpClient(MaintenanceClientProperties.Http http) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(http.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(http.readTimeout());
        RestClient restClient = RestClient.builder()
                .baseUrl(http.baseUrl())
                .requestFactory(requestFactory)
                .build();
        MaintenanceHttpApi api = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(MaintenanceHttpApi.class);
        return new HttpMaintenanceAdapter(api);
    }

    static GrpcMaintenanceAdapter grpcClient(MaintenanceClientProperties.Grpc grpc) {
        return new GrpcMaintenanceAdapter(
                ManagedChannelBuilder.forTarget(grpc.target()).usePlaintext().build(),
                grpc.deadline());
    }

    private static <T> T requireConfigured(T value, String prefix) {
        if (value == null) {
            throw new IllegalStateException("Не задано налаштування " + prefix);
        }
        return value;
    }
}
