package foodbridge.patterns.proxy.remote;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import foodbridge.models.users.Admin;
import foodbridge.patterns.proxy.AdminOperations;

import foodbridge.patterns.proxy.remote.grpc.AdminIdRequest;
import foodbridge.patterns.proxy.remote.grpc.AdminOperationsRpcGrpc;
import foodbridge.patterns.proxy.remote.grpc.BoolReply;
import foodbridge.patterns.proxy.remote.grpc.IntReply;
import foodbridge.patterns.proxy.remote.grpc.PermissionRequest;
import foodbridge.patterns.proxy.remote.grpc.PermissionsCheckRequest;
import foodbridge.patterns.proxy.remote.grpc.PermissionsReply;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

// Remote Proxy - Proxy Pattern

public class RemoteAdminServiceProxy
        implements AdminOperations, AutoCloseable {

    private static final long DEADLINE_SECONDS = 5;

    private final String host;
    private final int port;

    private final ManagedChannel channel;

    private final AdminOperationsRpcGrpc.AdminOperationsRpcBlockingStub stub;

    public RemoteAdminServiceProxy(String host, int port) {

        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException(
                    "Remote host is required."
            );
        }

        if (port <= 0 || port > 65535) {
            throw new IllegalArgumentException(
                    "Invalid remote port: " + port
            );
        }

        this.host = host.trim();
        this.port = port;

        // Create the communication channel
        this.channel = ManagedChannelBuilder
                .forAddress(this.host, this.port)
                .usePlaintext()
                .build();

        // Create the client-side gRPC stub
        this.stub = AdminOperationsRpcGrpc.newBlockingStub(channel);
    }

    @Override
    public boolean isAdmin(int adminId) {

        AdminIdRequest request = AdminIdRequest.newBuilder()
                .setAdminId(adminId)
                .build();

        try {
            BoolReply reply = blockingStub().isAdmin(request);

            return reply.getValue();

        } catch (StatusRuntimeException e) {
            throw translateException(e);
        }
    }

    @Override
    public Set<String> getPermissions(int adminId) {

        AdminIdRequest request = AdminIdRequest.newBuilder()
                .setAdminId(adminId)
                .build();

        try {
            PermissionsReply reply =
                    blockingStub().getPermissions(request);

            return new LinkedHashSet<>(
                    reply.getPermissionsList()
            );

        } catch (StatusRuntimeException e) {
            throw translateException(e);
        }
    }

    @Override
    public boolean hasPermission(int adminId, String permission) {

        if (permission == null) {
            permission = "";
        }

        PermissionRequest request = PermissionRequest.newBuilder()
                .setAdminId(adminId)
                .setPermission(permission)
                .build();

        try {
            BoolReply reply =
                    blockingStub().hasPermission(request);

            return reply.getValue();

        } catch (StatusRuntimeException e) {
            throw translateException(e);
        }
    }

    @Override
    public boolean addPermission(int adminId, String permission) {

        if (permission == null) {
            permission = "";
        }

        PermissionRequest request = PermissionRequest.newBuilder()
                .setAdminId(adminId)
                .setPermission(permission)
                .build();

        try {
            BoolReply reply =
                    blockingStub().addPermission(request);

            return reply.getValue();

        } catch (StatusRuntimeException e) {
            throw translateException(e);
        }
    }

    @Override
    public boolean removePermission(int adminId, String permission) {

        if (permission == null) {
            permission = "";
        }

        PermissionRequest request = PermissionRequest.newBuilder()
                .setAdminId(adminId)
                .setPermission(permission)
                .build();

        try {
            BoolReply reply =
                    blockingStub().removePermission(request);

            return reply.getValue();

        } catch (StatusRuntimeException e) {
            throw translateException(e);
        }
    }

    @Override
    public int getPermissionCount(int adminId) {

        AdminIdRequest request = AdminIdRequest.newBuilder()
                .setAdminId(adminId)
                .build();

        try {
            IntReply reply =
                    blockingStub().getPermissionCount(request);

            return reply.getValue();

        } catch (StatusRuntimeException e) {
            throw translateException(e);
        }
    }

    @Override
    public boolean hasAnyPermission(
            int adminId,
            Set<String> permissions) {

        PermissionsCheckRequest.Builder builder =
                PermissionsCheckRequest.newBuilder();

        builder.setAdminId(adminId);

        if (permissions != null) {

            for (String permission : permissions) {

                if (permission != null) {
                    builder.addPermissions(permission);
                }
            }
        }

        PermissionsCheckRequest request = builder.build();

        try {
            BoolReply reply =
                    blockingStub().hasAnyPermission(request);

            return reply.getValue();

        } catch (StatusRuntimeException e) {
            throw translateException(e);
        }
    }

    @Override
    public void loadPermissions(Admin admin) {

        Objects.requireNonNull(admin, "Admin is required.");

        // Retrieve permissions from the remote server
        Set<String> remotePermissions =
                getPermissions(admin.getId());

        // Copy the old permissions before removing them
        Set<String> oldPermissions =
                Set.copyOf(admin.getPermissions());

        for (String permission : oldPermissions) {
            admin.removePermission(permission);
        }

        // Add the permissions received from the server
        for (String permission : remotePermissions) {
            admin.addPermission(permission);
        }
    }

    @Override
    public void close() {

        channel.shutdown();

        try {
            boolean terminated =
                    channel.awaitTermination(3, TimeUnit.SECONDS);

            if (!terminated) {
                channel.shutdownNow();
            }

        } catch (InterruptedException e) {
            channel.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private AdminOperationsRpcGrpc.AdminOperationsRpcBlockingStub
    blockingStub() {

        return stub.withDeadlineAfter(
                DEADLINE_SECONDS,
                TimeUnit.SECONDS
        );
    }

    private RuntimeException translateException(
            StatusRuntimeException exception) {

        Status status = exception.getStatus();

        String description = status.getDescription();

        if (description == null) {
            description = status.getCode().name();
        }

        switch (status.getCode()) {

            case INVALID_ARGUMENT:
                return new IllegalArgumentException(
                        description, exception
                );

            case FAILED_PRECONDITION:
                return new IllegalStateException(
                        description, exception
                );

            case PERMISSION_DENIED:
                return new SecurityException(
                        description, exception
                );

            case UNAVAILABLE:
            case DEADLINE_EXCEEDED:
                return new IllegalStateException(
                        "Remote AdminOperations gRPC server unreachable at "
                                + host + ":" + port
                                + " (" + status.getCode() + "). "
                                + "Start AdminGrpcServer first.",
                        exception
                );

            default:
                return new RuntimeException(
                        "Remote AdminOperations RPC failed: "
                                + description,
                        exception
                );
        }
    }
}