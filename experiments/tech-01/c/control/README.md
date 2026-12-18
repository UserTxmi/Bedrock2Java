# Control project: TECH-02 / TECH-01 C1

A no-op Fabric mod with a common entrypoint, adapted from the official example at
[2ae3675](https://github.com/FabricMC/fabric-example-mod/tree/2ae3675a718835ca03da63c7d5da92766e26ddbb).
The control isolates toolchain and dependency resolution from the emitter. No source or
assets from the game are distributed. Its build starts neither a client nor a server.
Do not install this control alongside an emitted mod: all use the same probe mod ID.

1. On Linux x86_64, use `../tools/bootstrap-linux.sh ABSENT_DIRECTORY` from a copy
   of this research section. Follow its printed JAVA_HOME, PATH and GRADLE_USER_HOME.
   On another OS use a separately verified full JDK 25; that is not a tested port.
2. If your infrastructure requires an outbound proxy, configure the approved proxy host,
   port and system CA in that **private** Gradle user home, per Gradle's networking docs.
   The Java process may not honor HTTPS_PROXY automatically. Do not disable TLS or place
   trust settings, hostnames or credentials in projects or logs.
3. Copy the control to a fresh directory outside the repository. Verify the wrapper against
   the Gradle-published SHA-256 and execute the build from that copy:

       echo '3b8a25775a69158b5ad2b1d17a80a88dc7b40a352a73eb27d06c612a7ce68e98  gradle/wrapper/gradle-wrapper.jar' | sha256sum -c -
       ./gradlew --no-daemon --console=plain clean build
       ./gradlew --offline --no-daemon --console=plain clean build

The official 9.8.2 binary distribution is checked with `distributionSha256Sum`.
Gradle's offline mode is not a network sandbox. Re-running after warm-up may still
require artifacts that were never cached. Do not infer server startup, client rendering,
real registry mutation or gameplay from this build.
