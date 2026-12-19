package org.bedrock2java.e01.adapter;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.Flow.Subscription;

/** Non-executing HTTPS retrieval of catalog URIs only. No home, cookies, authentication or arbitrary redirects. */
final class OfficialTransport implements ArtifactStore.Transport, AutoCloseable {
    private HttpClient client;
    private HttpClient client() throws BuildStop {
        if (client==null) client=HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(12)).proxy(networkRoute()).sslContext(PlatformTls.context())
                .version(HttpClient.Version.HTTP_1_1).build();
        return client;
    }
    @Override public void close() {
        if (client!=null) client.shutdownNow(); // no unbounded wait in HttpClient.close()
    }
    @Override public void fetch(ArtifactCatalog.Pin pin,OutputStream sink,Budget budget)
            throws IOException,InterruptedException {
        URI uri=pin.origin();
        var http=client();
            for (int hop=0;hop<2;hop++) {
                long ms=Math.min(budget.remainingMillis(),180_000);
                var request=HttpRequest.newBuilder(uri).timeout(Duration.ofMillis(ms))
                        .header("Accept-Encoding","identity").GET().build();
                var transfer=http.<Void>sendAsync(request,info -> {
                    if (Set.of(301,302,303,307,308).contains(info.statusCode()))
                        throw new Redirect(info.headers().firstValue("location").orElse(""));
                    if (info.statusCode()!=200 || info.headers().firstValueAsLong("content-length")
                            .orElse(pin.bytes())!=pin.bytes()) throw new Refused();
                    return new SinkSubscriber(sink);
                });
                try { transfer.get(ms,TimeUnit.MILLISECONDS); budget.check(); return; }
                catch (InterruptedException e) { transfer.cancel(true); throw e; }
                catch (TimeoutException e) { transfer.cancel(true); throw BuildStop.limit(); }
                catch (ExecutionException e) {
                    for (Throwable cause=e;cause!=null;cause=cause.getCause()) {
                        if (cause instanceof Redirect r && hop==0) {
                            uri=approvedReleaseRedirect(pin,r.location); break;
                        }
                        if (cause.getCause()==null)
                            throw new BuildStop("CACHE-001","Official retrieval failed for "+pin.id()+" ("+kind(e)+").",
                                    "Check the fixed release source and your anonymous HTTPS route.");
                    }
                }
            }
        throw BuildStop.download();
    }

    private static String kind(Throwable failure) {
        for (var t=failure;t!=null;t=t.getCause()) {
            if (t instanceof javax.net.ssl.SSLException) return "TLS";
            if (t instanceof java.net.http.HttpTimeoutException) return "timeout";
            if (t instanceof Refused) return "status or length";
            if (t instanceof java.net.ConnectException || t instanceof java.net.UnknownHostException)
                return "connection";
        }
        return "transport or size";
    }

    // The public HTTPS transport may traverse an anonymous operator-supplied HTTP CONNECT proxy.
    // Neither the build nor requests to dependency servers inherit proxy config or credentials.
    private static ProxySelector networkRoute() throws BuildStop {
        String val=System.getenv("HTTPS_PROXY");
        if (val==null || val.isBlank()) return HttpClient.Builder.NO_PROXY;
        try {
            URI u=URI.create(val);
            if (!"http".equals(u.getScheme()) || u.getHost()==null || u.getUserInfo()!=null
                    || u.getQuery()!=null || u.getFragment()!=null || !Set.of("","/").contains(u.getPath()))
                throw BuildStop.download();
            return ProxySelector.of(InetSocketAddress.createUnresolved(u.getHost(),u.getPort()==-1?80:u.getPort()));
        } catch (IllegalArgumentException bad) { throw BuildStop.download(); }
    }

    static URI approvedReleaseRedirect(ArtifactCatalog.Pin pin,String s) throws BuildStop {
        try {
            URI u=URI.create(s);
            if (pin.id().equals("gradle-dist") && pin.origin().getHost().equals("github.com")
                    && "https".equals(u.getScheme()) && "release-assets.githubusercontent.com".equals(u.getHost())
                    && u.getPort()==-1 && u.getUserInfo()==null && u.getFragment()==null
                    && u.getRawPath().startsWith("/github-production-release-asset/")
                    && u.getRawPath().matches("/[a-zA-Z0-9/_-]+") && u.getRawQuery()!=null) return u;
        } catch (IllegalArgumentException bad) { /* closed */ }
        throw BuildStop.download();
    }

    private static final class Redirect extends RuntimeException {
        final String location;
        Redirect(String location) { this.location=location; }
    }
    private static final class Refused extends RuntimeException {}

    private static final class SinkSubscriber implements HttpResponse.BodySubscriber<Void> {
        private final OutputStream out;
        private final CompletableFuture<Void> done=new CompletableFuture<>();
        private Subscription subscription;
        SinkSubscriber(OutputStream out) { this.out=out; }
        @Override public CompletionStage<Void> getBody() { return done; }
        @Override public void onSubscribe(Subscription s) { subscription=s; s.request(1); }
        @Override public void onNext(List<ByteBuffer> buffers) {
            try {
                byte[] scratch=new byte[16384];
                for (var buf:buffers) while (buf.hasRemaining()) {
                    int n=Math.min(buf.remaining(),scratch.length);
                    buf.get(scratch,0,n); out.write(scratch,0,n);
                }
                subscription.request(1);
            } catch (IOException | RuntimeException e) { subscription.cancel(); done.completeExceptionally(e); }
        }
        @Override public void onError(Throwable t) { done.completeExceptionally(t); }
        @Override public void onComplete() { done.complete(null); }
    }
}
