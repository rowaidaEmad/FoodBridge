package foodbridge.patterns.proxy.remote;

import java.util.HashMap;
import java.util.Map;

import foodbridge.patterns.proxy.AdminOperations;
import foodbridge.services.AdminService;

public final class AdminOperationsFactory {

    private static final Map<String, RemoteAdminServiceProxy> CHANNELS =
            new HashMap<>();

    static {
        Runtime.getRuntime().addShutdownHook(
                new Thread(AdminOperationsFactory::shutdownAll)
        );
    }

    private AdminOperationsFactory() {
    }

    public static synchronized AdminOperations create() {

        String host = configuredHost();

        // Local mode
        if (host == null) {
            return new AdminService();
        }

        // Remote mode
        int port = configuredPort();

        String key = host + ":" + port;

        // Check if a proxy already exists
        RemoteAdminServiceProxy proxy = CHANNELS.get(key);

        if (proxy == null) {
            System.out.println(
                    "[REMOTE-PROXY] Routing AdminOperations to "
                            + "gRPC server at " + key
            );
            proxy = new RemoteAdminServiceProxy(host, port);
            CHANNELS.put(key, proxy);
        }

        return proxy;
    }

    public static boolean isRemoteMode() {

        return configuredHost() != null;
    }

    public static synchronized void shutdownAll() {

        for (RemoteAdminServiceProxy proxy : CHANNELS.values()) {
            proxy.close();
        }

        CHANNELS.clear();
    }

    private static String configuredHost() {

        String property =
                System.getProperty("foodbridge.remote.admin.host");

        if (property != null && !property.isBlank()) {
            return property.trim();
        }

        String environment = System.getenv("REMOTE_ADMIN_HOST");

        if (environment != null && !environment.isBlank()) {
            return environment.trim();
        }

        return null;
    }

    private static int configuredPort() {

        String property =
                System.getProperty("foodbridge.remote.admin.port");

        if (property != null && !property.isBlank()) {
            return Integer.parseInt(property.trim());
        }

        String environment = System.getenv("REMOTE_ADMIN_PORT");

        if (environment != null && !environment.isBlank()) {
            return Integer.parseInt(environment.trim());
        }

        return AdminGrpcServer.DEFAULT_PORT;
    }
}