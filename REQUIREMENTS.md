# FoodBridge Requirements & Dependencies

## System Prerequisites
- **Java JDK:** 17 or higher (compiles with `--release 17`)
- **Apache Maven:** 3.8+ (automatically resolves Java dependencies and downloads `protoc` + `protoc-gen-grpc-java` via `os-maven-plugin`)
- **PostgreSQL:** 14+ (running locally or on a remote server/VPS)
- **Python:** 3.9+ *(optional, only needed to run isolated PostgreSQL automated test runners under `tests/`)*

## Maven Dependencies (`pom.xml`)
All Java libraries are declared in `pom.xml` and fetched automatically on `mvn compile`:

| Artifact | Version | Purpose |
|---|---|---|
| `org.postgresql:postgresql` | `42.7.8` | PostgreSQL JDBC driver |
| `io.grpc:grpc-netty-shaded` | `1.68.1` | gRPC Netty HTTP/2 transport (client + server) |
| `io.grpc:grpc-protobuf` | `1.68.1` | Protocol Buffers serialization for gRPC |
| `io.grpc:grpc-stub` | `1.68.1` | Generated gRPC blocking client stub (`AdminOperationsRpcGrpc`) |
| `com.google.protobuf:protoc` | `3.25.5` | Auto-fetched by `protobuf-maven-plugin` to compile `src/proto/*.proto` |
| `javax.annotation:javax.annotation-api` | `1.3.2` | `@Generated` annotations used by generated gRPC stubs on JDK 17+ |

## Environment Variables

| Variable | Required | Default | Description |
|---|---|---|---|
| `DB_URL` | No | `jdbc:postgresql://localhost:5432/nonprofit_db` | PostgreSQL JDBC connection URL |
| `DB_USER` | No | `postgres` | PostgreSQL username |
| `DB_PASSWORD` | **Yes** | *(none)* | PostgreSQL password |
| `REMOTE_ADMIN_HOST` | No | *(unset = local mode)* | Host/IP of `AdminGrpcServer` (e.g., `localhost` or VPS IP) to enable Remote Proxy for `AdminOperations` |
| `REMOTE_ADMIN_PORT` | No | `50051` | TCP port of `AdminGrpcServer` |

*(Alternative JVM system properties: `-Dfoodbridge.remote.admin.host=...` and `-Dfoodbridge.remote.admin.port=...`.)*

## Running Local vs. 2-JVM Remote Proxy Mode

### 1. Local Mode (1 JVM — default)
```bash
mvn compile exec:java
```

### 2. Remote Proxy Mode (2 Local JVMs over gRPC)
Terminal 1 (JVM #2 — gRPC Admin Server):
```bash
mvn compile exec:java -Dexec.mainClass=foodbridge.patterns.proxy.remote.AdminGrpcServer
```
Terminal 2 (JVM #1 — Swing Desktop Client):
```bash
REMOTE_ADMIN_HOST=localhost mvn exec:java
```

### 3. Remote Proxy on a VPS
Run `AdminGrpcServer` on the VPS (port `50051`), then either point directly to `<vps-ip>` or tunnel securely over SSH:
```bash
ssh -L 50051:localhost:50051 user@<vps-ip>
REMOTE_ADMIN_HOST=localhost mvn exec:java
```
