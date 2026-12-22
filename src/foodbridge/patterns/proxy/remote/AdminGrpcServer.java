package foodbridge.patterns.proxy.remote;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import foodbridge.patterns.proxy.AdminOperations;
import foodbridge.services.AdminService;

import io.grpc.Server;
import io.grpc.ServerBuilder;

public class AdminGrpcServer {

    public static final int DEFAULT_PORT = 50051;

    private final int requestedPort;
    private final AdminOperations realService;

    private Server server;

    public AdminGrpcServer(int port) {
        this(port, new AdminService());
    }

    public AdminGrpcServer(int port, AdminOperations realService) {
        this.requestedPort = port;
        this.realService = realService;
    }

    public int start() throws IOException {

        AdminGrpcServiceImpl grpcService =
                new AdminGrpcServiceImpl(realService);

        server = ServerBuilder.forPort(requestedPort)
                .addService(grpcService)
                .build();

        server.start();

        int boundPort = server.getPort();

        System.out.println(
                "[gRPC-SERVER] Listening on port " + boundPort
        );

        Runtime.getRuntime().addShutdownHook(
                new Thread(this::stop)
        );

        return boundPort;
    }

    public void stop() {

        if (server == null || server.isShutdown()) {
            return;
        }

        server.shutdown();

        try {
            boolean terminated =
                    server.awaitTermination(3, TimeUnit.SECONDS);

            if (!terminated) {
                server.shutdownNow();
            }

        } catch (InterruptedException e) {
            server.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public void blockUntilShutdown() throws InterruptedException {

        if (server != null) {
            server.awaitTermination();
        }
    }

    public static void main(String[] args)
            throws IOException, InterruptedException {

        int port = resolvePort(args);

        AdminGrpcServer grpcServer = new AdminGrpcServer(port);

        grpcServer.start();
        grpcServer.blockUntilShutdown();
    }

    private static int resolvePort(String[] args) {

        if (args.length > 0 && !args[0].isBlank()) {
            return Integer.parseInt(args[0].trim());
        }

        String envPort = System.getenv("REMOTE_ADMIN_PORT");

        if (envPort != null && !envPort.isBlank()) {
            return Integer.parseInt(envPort.trim());
        }

        String propPort =
                System.getProperty("foodbridge.remote.admin.port");

        if (propPort != null && !propPort.isBlank()) {
            return Integer.parseInt(propPort.trim());
        }

        return DEFAULT_PORT;
    }
}