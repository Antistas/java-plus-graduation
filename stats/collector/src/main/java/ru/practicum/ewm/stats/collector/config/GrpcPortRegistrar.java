package ru.practicum.ewm.stats.collector.config;

import com.netflix.appinfo.ApplicationInfoManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.event.GrpcServerStartedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * gRPC-сервер стартует на случайном порту, а клиенты ищут адрес через Eureka
 * (discovery:///collector). Клиентская библиотека берёт порт из метаданных экземпляра
 * с ключом gRPC_port, поэтому после старта сервера порт публикуется в Eureka.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GrpcPortRegistrar {
    private static final String GRPC_PORT_KEY = "gRPC_port";

    private final ApplicationInfoManager applicationInfoManager;

    @EventListener
    public void onGrpcServerStarted(GrpcServerStartedEvent event) {
        String port = String.valueOf(event.getServer().getPort());
        applicationInfoManager.registerAppMetadata(Map.of(GRPC_PORT_KEY, port));
        log.info("gRPC server started on port {}, port published to Eureka", port);
    }
}
