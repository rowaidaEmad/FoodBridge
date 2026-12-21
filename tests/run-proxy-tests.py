"""Run EventServiceProxy protection tests (or any test class) in a disposable PostgreSQL cluster.
Works on both Linux (uses a temp Unix socket dir, auto-detects /usr/lib/postgresql/*/bin) and Windows.
"""
import argparse
import os
from pathlib import Path
import shutil
import socket
import subprocess
import tempfile


def find_postgres_bin(explicit):
    suffix = ".exe" if os.name == "nt" else ""
    if explicit:
        return Path(explicit)
    exe = shutil.which("initdb")
    if exe:
        return Path(exe).parent
    if os.name == "nt":
        candidates = sorted((Path(os.environ.get("ProgramFiles", "C:/Program Files")) / "PostgreSQL").glob("*/bin/initdb.exe"))
        if candidates:
            return candidates[-1].parent
    else:
        candidates = sorted(Path("/usr/lib/postgresql").glob("*/bin/initdb"))
        if candidates:
            return candidates[-1].parent
    return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--test-class", default="EventServiceProxyTest", help="Java test class name under tests/")
    parser.add_argument("--module", default="proxy", help="Database name suffix (foodbridge_<module>_test)")
    parser.add_argument("--gui", action="store_true", help="Pass --gui to the Java test class")
    parser.add_argument("--postgres-bin", type=Path, help="Folder containing initdb, pg_ctl, createdb and psql")
    parser.add_argument("--jdbc-jar", type=Path,
                        default=Path.home() / ".m2/repository/org/postgresql/postgresql/42.7.8/postgresql-42.7.8.jar")
    args = parser.parse_args()

    root = Path(__file__).resolve().parent.parent
    suffix = ".exe" if os.name == "nt" else ""
    pg = find_postgres_bin(args.postgres_bin)
    if pg is None or not (pg / ("initdb" + suffix)).exists():
        parser.error("PostgreSQL tools not found. Supply --postgres-bin.")
    if not args.jdbc_jar.is_file():
        parser.error("PostgreSQL JDBC jar not found. Run `mvn compile` first or supply --jdbc-jar.")

    work = root / f"target/{args.module}-verification"
    classes = root / f"target/{args.module}-classes"
    work.mkdir(parents=True, exist_ok=True)
    shutil.rmtree(classes, ignore_errors=True)
    classes.mkdir(parents=True, exist_ok=True)

    # Ensure Maven generated-sources, compiled app classes, and full dependency classpath (PostgreSQL + gRPC) exist
    cp_file = root / "target/runtime.cp"
    pom_file = root / "pom.xml"
    mvn_cmd = "mvn.cmd" if os.name == "nt" else "mvn"
    if (not cp_file.is_file() or not (root / "target/classes").is_dir()
            or cp_file.stat().st_mtime < pom_file.stat().st_mtime):
        subprocess.run(
            [mvn_cmd, "-q", "compile", "dependency:build-classpath", f"-Dmdep.outputFile={cp_file}"],
            cwd=root, check=True)
    else:
        subprocess.run([mvn_cmd, "-q", "compile"], cwd=root, check=True)

    dep_cp = cp_file.read_text(encoding="utf-8").strip()
    app_classes = root / "target/classes"
    compile_cp = f"{app_classes}{os.pathsep}{dep_cp}" if dep_cp else f"{app_classes}{os.pathsep}{args.jdbc_jar}"

    test_sources = list((root / "tests").glob("*.java"))
    subprocess.run(["javac", "--release", "17", "-cp", compile_cp, "-d", str(classes), *[str(s) for s in test_sources]],
                   cwd=root, check=True)

    database = f"foodbridge_{args.module}_test"
    cluster = Path(tempfile.mkdtemp(prefix="postgres-", dir=work))
    sock_dir = Path(tempfile.mkdtemp(prefix="pgsock-", dir=work))
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        port = s.getsockname()[1]

    started = False
    try:
        subprocess.run([str(pg / ("initdb" + suffix)), "-D", str(cluster), "-U", "postgres", "-A", "trust",
                        "--encoding=UTF8", "--locale=C"], check=True, stdout=subprocess.DEVNULL)
        opts = f"-h 127.0.0.1 -p {port} -F" + ("" if os.name == "nt" else f" -k {sock_dir}")
        subprocess.run([str(pg / ("pg_ctl" + suffix)), "-D", str(cluster), "-l", str(work / "postgres.log"),
                        "-o", opts, "-w", "start"], check=True, stdout=subprocess.DEVNULL)
        started = True
        pg_env = {**os.environ, "PGHOST": "127.0.0.1", "PGPORT": str(port), "PGUSER": "postgres"}
        subprocess.run([str(pg / ("createdb" + suffix)), database], env=pg_env, check=True)
        for filename in ["schema.sql", "seed.sql"]:
            subprocess.run([str(pg / ("psql" + suffix)), "-v", "ON_ERROR_STOP=1", "-d", database,
                            "-f", str(root / "database" / filename)],
                           env=pg_env, check=True, stdout=subprocess.DEVNULL)

        java_env = {**os.environ,
                    "DB_URL": f"jdbc:postgresql://127.0.0.1:{port}/{database}",
                    "DB_USER": "postgres",
                    "DB_PASSWORD": "test-only-password"}
        cp = f"{classes}{os.pathsep}{compile_cp}"
        cmd = ["java", "-cp", cp, args.test_class] + (["--gui"] if args.gui else [])
        subprocess.run(cmd, cwd=root, env=java_env, check=True)
    finally:
        if started:
            subprocess.run([str(pg / ("pg_ctl" + suffix)), "-D", str(cluster), "-m", "immediate", "stop"],
                           stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        shutil.rmtree(cluster, ignore_errors=True)
        shutil.rmtree(sock_dir, ignore_errors=True)


if __name__ == "__main__":
    main()
