package com.quzhijie.server.features.resources.service;

import jakarta.annotation.PreDestroy;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.protocol.HttpClientContext;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.util.Timeout;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import javax.swing.text.MutableAttributeSet;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.StringReader;
import java.net.InetAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class WebsiteIconService {
    private static final int HTML_LIMIT = 256 * 1024;
    private static final int MAX_LINKS = 4;
    private static final int MAX_REDIRECTS = 3;
    private static final Timeout SOCKET_TIMEOUT = Timeout.ofSeconds(2);

    private final ThreadPoolExecutor workers = new ThreadPoolExecutor(0, 4, 15, TimeUnit.SECONDS,
            new SynchronousQueue<>());
    private final CloseableHttpClient client = HttpClients.custom()
            .setConnectionManager(PoolingHttpClientConnectionManagerBuilder.create()
                    .setDnsResolver(new PublicWebsiteDns())
                    .setDefaultConnectionConfig(ConnectionConfig.custom().setConnectTimeout(SOCKET_TIMEOUT)
                            .setSocketTimeout(SOCKET_TIMEOUT).build())
                    .build())
            .setDefaultRequestConfig(RequestConfig.custom().setConnectionRequestTimeout(SOCKET_TIMEOUT)
                    .setResponseTimeout(SOCKET_TIMEOUT).build())
            .disableRedirectHandling()
            .disableAutomaticRetries()
            .disableCookieManagement()
            .disableAuthCaching()
            .disableContentCompression()
            .build();

    public byte[] fetch(String website) {
        URI address;
        try {
            address = publicUri(URI.create(website.trim()));
        } catch (IOException | IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请输入可公开访问的 HTTP 或 HTTPS 地址");
        }

        try {
            var lookup = workers.submit(() -> findIcon(address));
            try {
                return lookup.get(8, TimeUnit.SECONDS);
            } catch (TimeoutException timeout) {
                lookup.cancel(true);
                throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "网站响应超时，请稍后重试");
            } catch (InterruptedException interrupted) {
                lookup.cancel(true);
                Thread.currentThread().interrupt();
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "图标获取已中断，请重试");
            } catch (ExecutionException failed) {
                if (failed.getCause() instanceof ResponseStatusException response) throw response;
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "无法访问网站，请检查地址后重试");
            }
        } catch (RejectedExecutionException busy) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "图标获取繁忙，请稍后重试");
        }
    }

    private byte[] findIcon(URI address) {
        var candidates = new LinkedHashSet<URI>();
        URI page = address;
        try {
            var html = download(address, true);
            page = html.address();
            candidates.addAll(iconLinks(page, html.body()));
        } catch (IOException | IllegalArgumentException ignored) {
            // Try the conventional favicon location even when the page cannot be read.
        }
        candidates.add(page.resolve("/favicon.ico"));
        for (URI candidate : candidates) {
            try {
                return ToolIconImage.normalizeWebsiteIcon(download(candidate, false).body());
            } catch (IOException | IllegalArgumentException ignored) {
                // A website can provide several sizes and formats.
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "未找到可用的网站图标，请检查地址或手动上传图标");
    }

    private Download download(URI address, boolean html) throws IOException {
        URI current = address;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            current = publicUri(current);
            var request = new HttpGet(current);
            request.setHeader("Accept", html ? "text/html, application/xhtml+xml" : "image/png, image/x-icon, image/jpeg, image/gif");
            request.setHeader("Accept-Encoding", "identity");
            try (var response = client.executeOpen(null, request, HttpClientContext.create())) {
                try {
                    int status = response.getCode();
                    if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                        var location = response.getFirstHeader("Location");
                        if (location == null) throw new IOException("Missing redirect destination");
                        current = current.resolve(location.getValue());
                        continue;
                    }
                    if (status != 200 || response.getEntity() == null) throw new IOException("Website unavailable");
                    return new Download(current, readBody(response.getEntity(), html));
                } finally {
                    // Discard the connection without draining an oversized or redirect response.
                    request.cancel();
                }
            }
        }
        throw new IOException("Too many website redirects");
    }

    private byte[] readBody(HttpEntity entity, boolean html) throws IOException {
        int limit = html ? HTML_LIMIT : ToolIconImage.MAX_BYTES;
        if (!html && entity.getContentLength() > limit) throw new IOException("Icon is too large");
        if (entity.getContentEncoding() != null && !"identity".equalsIgnoreCase(entity.getContentEncoding())) {
            throw new IOException("Unexpected response encoding");
        }
        var body = entity.getContent();
        var bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        while (bytes.size() < limit + 1) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            int count = body.read(buffer, 0, Math.min(buffer.length, limit + 1 - bytes.size()));
            if (count < 0) break;
            bytes.write(buffer, 0, count);
        }
        if (!html && bytes.size() > limit) throw new IOException("Icon is too large");
        return bytes.toByteArray();
    }

    static URI publicUri(URI address) throws IOException {
        String host = address.getHost();
        String scheme = address.getScheme();
        boolean https = "https".equalsIgnoreCase(scheme);
        if ((!https && !"http".equalsIgnoreCase(scheme)) || host == null || host.contains("%")
                || address.getRawUserInfo() != null || (address.getPort() != -1 && address.getPort() != (https ? 443 : 80))) {
            throw new IOException("Invalid public website address");
        }
        // The HTTP client can connect to literals without invoking its DNS resolver.
        if ((host.startsWith("[") || host.matches("[0-9.]+"))
                && !PublicWebsiteDns.isPublic(InetAddress.getByName(host))) {
            throw new IOException("Invalid public IP address");
        }
        return URI.create(address.toASCIIString().split("#", 2)[0]);
    }

    static List<URI> iconLinks(URI page, byte[] body) throws IOException {
        List<String> links = new ArrayList<>();
        List<String> base = new ArrayList<>(1);
        var callback = new HTMLEditorKit.ParserCallback() {
            @Override
            public void handleSimpleTag(HTML.Tag tag, MutableAttributeSet attributes, int position) {
                if (!(attributes.getAttribute(HTML.Attribute.HREF) instanceof String href) || href.isBlank()) return;
                if (tag == HTML.Tag.BASE && base.isEmpty()) base.add(href);
                if (tag != HTML.Tag.LINK || links.size() >= MAX_LINKS) return;
                String rel = String.valueOf(attributes.getAttribute(HTML.Attribute.REL));
                String type = String.valueOf(attributes.getAttribute(HTML.Attribute.TYPE));
                if ("image/svg+xml".equalsIgnoreCase(type)) return;
                for (String name : rel.split("\\s+")) {
                    if (name.equalsIgnoreCase("icon") || name.equalsIgnoreCase("apple-touch-icon")) {
                        links.add(href);
                        break;
                    }
                }
            }
        };
        new ParserDelegator().parse(new StringReader(new String(body, StandardCharsets.UTF_8)), callback, true);
        URI root = base.isEmpty() ? page : resolve(page, base.get(0));
        if (root == null) root = page;
        List<URI> icons = new ArrayList<>();
        for (String link : links) {
            URI icon = resolve(root, link);
            if (icon != null) icons.add(icon);
        }
        return icons;
    }

    private static URI resolve(URI base, String href) {
        try {
            return base.resolve(href.trim());
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    @PreDestroy
    void close() throws IOException {
        workers.shutdownNow();
        client.close();
    }

    private record Download(URI address, byte[] body) {
    }
}
