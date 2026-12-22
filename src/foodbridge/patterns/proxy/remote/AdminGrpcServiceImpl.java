package foodbridge.patterns.proxy.remote;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import foodbridge.patterns.proxy.AdminOperations;

import foodbridge.patterns.proxy.remote.grpc.AdminIdRequest;
import foodbridge.patterns.proxy.remote.grpc.AdminOperationsRpcGrpc;
import foodbridge.patterns.proxy.remote.grpc.BoolReply;
import foodbridge.patterns.proxy.remote.grpc.IntReply;
import foodbridge.patterns.proxy.remote.grpc.PermissionRequest;
import foodbridge.patterns.proxy.remote.grpc.PermissionsCheckRequest;
import foodbridge.patterns.proxy.remote.grpc.PermissionsReply;

import io.grpc.Status;
import io.grpc.stub.StreamObserver;

public class AdminGrpcServiceImpl
        extends AdminOperationsRpcGrpc.AdminOperationsRpcImplBase {

    private final AdminOperations realService;

    public AdminGrpcServiceImpl(AdminOperations realService) {
        this.realService = Objects.requireNonNull(
                realService,
                "Real AdminOperations service is required."
        );
    }

    @Override
    public void isAdmin(
            AdminIdRequest request,
            StreamObserver<BoolReply> responseObserver) {

        try {
            int adminId = request.getAdminId();

            boolean result = realService.isAdmin(adminId);

            System.out.println(
                    "[gRPC-SERVER] isAdmin(" + adminId + ") -> " + result
            );

            BoolReply reply = BoolReply.newBuilder()
                    .setValue(result)
                    .build();

            responseObserver.onNext(reply);
            responseObserver.onCompleted();

        } catch (RuntimeException e) {
            handleError(responseObserver, e);
        }
    }

    @Override
    public void getPermissions(
            AdminIdRequest request,
            StreamObserver<PermissionsReply> responseObserver) {

        try {
            int adminId = request.getAdminId();

            Set<String> permissions =
                    realService.getPermissions(adminId);

            System.out.println(
                    "[gRPC-SERVER] getPermissions(" + adminId + ") -> "
                            + permissions.size() + " permissions"
            );

            PermissionsReply reply = PermissionsReply.newBuilder()
                    .addAllPermissions(permissions)
                    .build();

            responseObserver.onNext(reply);
            responseObserver.onCompleted();

        } catch (RuntimeException e) {
            handleError(responseObserver, e);
        }
    }

    @Override
    public void hasPermission(
            PermissionRequest request,
            StreamObserver<BoolReply> responseObserver) {

        try {
            int adminId = request.getAdminId();
            String permission = request.getPermission();

            boolean result =
                    realService.hasPermission(adminId, permission);

            System.out.println(
                    "[gRPC-SERVER] hasPermission(" + adminId
                            + ", " + permission + ") -> " + result
            );

            BoolReply reply = BoolReply.newBuilder()
                    .setValue(result)
                    .build();

            responseObserver.onNext(reply);
            responseObserver.onCompleted();

        } catch (RuntimeException e) {
            handleError(responseObserver, e);
        }
    }

    @Override
    public void addPermission(
            PermissionRequest request,
            StreamObserver<BoolReply> responseObserver) {

        try {
            int adminId = request.getAdminId();
            String permission = request.getPermission();

            boolean added =
                    realService.addPermission(adminId, permission);

            System.out.println(
                    "[gRPC-SERVER] addPermission(" + adminId
                            + ", " + permission + ") -> " + added
            );

            BoolReply reply = BoolReply.newBuilder()
                    .setValue(added)
                    .build();

            responseObserver.onNext(reply);
            responseObserver.onCompleted();

        } catch (RuntimeException e) {
            handleError(responseObserver, e);
        }
    }

    @Override
    public void removePermission(
            PermissionRequest request,
            StreamObserver<BoolReply> responseObserver) {

        try {
            int adminId = request.getAdminId();
            String permission = request.getPermission();

            boolean removed =
                    realService.removePermission(adminId, permission);

            System.out.println(
                    "[gRPC-SERVER] removePermission(" + adminId
                            + ", " + permission + ") -> " + removed
            );

            BoolReply reply = BoolReply.newBuilder()
                    .setValue(removed)
                    .build();

            responseObserver.onNext(reply);
            responseObserver.onCompleted();

        } catch (RuntimeException e) {
            handleError(responseObserver, e);
        }
    }

    @Override
    public void getPermissionCount(
            AdminIdRequest request,
            StreamObserver<IntReply> responseObserver) {

        try {
            int adminId = request.getAdminId();

            int count = realService.getPermissionCount(adminId);

            System.out.println(
                    "[gRPC-SERVER] getPermissionCount(" + adminId
                            + ") -> " + count
            );

            IntReply reply = IntReply.newBuilder()
                    .setValue(count)
                    .build();

            responseObserver.onNext(reply);
            responseObserver.onCompleted();

        } catch (RuntimeException e) {
            handleError(responseObserver, e);
        }
    }

    @Override
    public void hasAnyPermission(
            PermissionsCheckRequest request,
            StreamObserver<BoolReply> responseObserver) {

        try {
            int adminId = request.getAdminId();

            Set<String> permissions =
                    new LinkedHashSet<>(request.getPermissionsList());

            boolean result =
                    realService.hasAnyPermission(adminId, permissions);

            System.out.println(
                    "[gRPC-SERVER] hasAnyPermission(" + adminId
                            + ", " + permissions + ") -> " + result
            );

            BoolReply reply = BoolReply.newBuilder()
                    .setValue(result)
                    .build();

            responseObserver.onNext(reply);
            responseObserver.onCompleted();

        } catch (RuntimeException e) {
            handleError(responseObserver, e);
        }
    }

    private void handleError(
            StreamObserver<?> responseObserver,
            RuntimeException exception) {

        Status status;

        if (exception instanceof IllegalArgumentException) {

            status = Status.INVALID_ARGUMENT;

        } else if (exception instanceof IllegalStateException) {

            status = Status.FAILED_PRECONDITION;

        } else if (exception instanceof SecurityException) {

            status = Status.PERMISSION_DENIED;

        } else {

            System.err.println(
                    "[gRPC-SERVER] Error: " + exception.getMessage()
            );

            status = Status.INTERNAL;
        }

        responseObserver.onError(
                status.withDescription(exception.getMessage())
                        .asRuntimeException()
        );
    }
}