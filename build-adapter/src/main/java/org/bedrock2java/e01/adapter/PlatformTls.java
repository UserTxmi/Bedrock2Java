package org.bedrock2java.e01.adapter;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.security.cert.CertificateFactory;
import java.util.*;
import javax.net.ssl.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Use the system CA bundle on supported Linux layouts (including managed TLS gateways).
 * Never read a profile, per-user file, environment-selected CA, proxy credentials, or accept-all manager. */
final class PlatformTls {
    private static final List<Path> SYSTEM=List.of(Path.of("/etc/ssl/certs/ca-certificates.crt"),
            Path.of("/etc/pki/ca-trust/extracted/pem/tls-ca-bundle.pem"));
    private PlatformTls() {}
    static SSLContext context() throws BuildStop {
        try {
            for (Path p:SYSTEM) if (safeSystemFile(p)) {
                byte[] pem;
                try (var in=Files.newInputStream(p,NOFOLLOW_LINKS)) { pem=in.readNBytes(2097153); }
                if (pem.length>2097152) throw BuildStop.download();
                var certs=CertificateFactory.getInstance("X.509").generateCertificates(new ByteArrayInputStream(pem));
                if (certs.isEmpty() || certs.size()>2048) throw BuildStop.download();
                var ks=KeyStore.getInstance("PKCS12"); ks.load(null,null); int i=0;
                for (var cert:certs) ks.setCertificateEntry("os-"+(++i),cert);
                return context(ks);
            }
            // Explicit JDK installation store, not javax.net.ssl.trustStore supplied by a personal profile.
            var root=Path.of(System.getProperty("java.home")).toRealPath();
            var p=root.resolve("lib/security/cacerts");
            if (!Files.isRegularFile(p,NOFOLLOW_LINKS) || !p.toRealPath().equals(p)) throw BuildStop.download();
            byte[] bytes;
            try (var in=Files.newInputStream(p,NOFOLLOW_LINKS)) { bytes=in.readNBytes(152821); }
            if (bytes.length!=152820 || !VerifiedCache.hex(VerifiedCache.digest().digest(bytes))
                    .equals("868c92b50f99bcb97b1b84b87850a69623264972b3e18e868646a894535980a5"))
                throw BuildStop.download();
            var store=KeyStore.getInstance("PKCS12");
            store.load(new ByteArrayInputStream(bytes),null);
            return context(store);
        } catch (IOException | GeneralSecurityException | UnsupportedOperationException e) { throw BuildStop.download(); }
    }
    private static SSLContext context(KeyStore ks) throws GeneralSecurityException {
        var tm=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()); tm.init(ks);
        var tls=SSLContext.getInstance("TLS"); tls.init(null,tm.getTrustManagers(),null); return tls;
    }
    private static boolean safeSystemFile(Path p) throws IOException {
        if (!Files.isRegularFile(p,NOFOLLOW_LINKS) || !p.toRealPath().equals(p)) return false;
        var trustOwner=Files.getOwner(Path.of("/etc"),NOFOLLOW_LINKS);
        for (Path a=p; a!=null && a.startsWith("/etc");a=a.getParent()) {
            int mode=(int)Files.getAttribute(a,"unix:mode",NOFOLLOW_LINKS);
            if ((mode&0022)!=0 || !Files.getOwner(a,NOFOLLOW_LINKS).equals(trustOwner)) return false;
        }
        return true;
    }
}
