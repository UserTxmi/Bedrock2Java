#!/usr/bin/env python3
"""Print process-local Gradle JVM options for this cloud's credential-free loopback proxy."""
import os
from pathlib import Path
from urllib.parse import urlsplit

def main():
    proxy = urlsplit(os.environ.get("HTTPS_PROXY", ""))
    if (proxy.scheme != "http" or proxy.hostname not in {"127.0.0.1", "localhost", "::1"}
            or proxy.port is None or proxy.username or proxy.password):
        raise SystemExit("Expected a credential-free loopback HTTP proxy; configure your approved route manually.")
    trust = Path("/etc/ssl/certs/java/cacerts")
    if not trust.is_file():
        raise SystemExit("System Java CA store unavailable; do not bypass certificate validation.")
    for scheme in ("http", "https"):
        print(f"-D{scheme}.proxyHost={proxy.hostname} -D{scheme}.proxyPort={proxy.port}", end=" ")
    print(f"-Djavax.net.ssl.trustStore={trust}")

if __name__ == "__main__":
    main()
