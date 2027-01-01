package com.liskovsoft.youtubeapi.common.helpers;

import com.liskovsoft.mediaserviceinterfaces.data.FeedErrorKind;
import com.liskovsoft.mediaserviceinterfaces.data.FeedException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight zero-dependency HTTP client with injectable transport for deterministic testing.
 * Preserves Response(code, body) API for all existing services while adding header support.
 * Never logs Authorization headers or credential-bearing request/response bodies.
 */
public final class ServiceHttpClient {
    public static final String DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";

    private static final int DEFAULT_CONNECT_TIMEOUT_MS = 12_000;
    private static final int DEFAULT_READ_TIMEOUT_MS = 15_000;

    public static final class Response {
        public final int code;
        public final String body;
        private final Map<String, List<String>> mHeaders;

        public Response(int code, String body) {
            this(code, body, Collections.emptyMap());
        }

        public Response(int code, String body, Map<String, List<String>> headers) {
            this.code = code;
            this.body = body != null ? body : "";
            this.mHeaders = headers != null
                    ? Collections.unmodifiableMap(new HashMap<>(headers))
                    : Collections.emptyMap();
        }

        public boolean isSuccessful() {
            return code >= 200 && code < 300;
        }

        public Map<String, List<String>> getHeaders() {
            return mHeaders;
        }

        public String getHeader(String name) {
            if (name == null) {
                return null;
            }
            for (Map.Entry<String, List<String>> entry : mHeaders.entrySet()) {
                if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name)) {
                    List<String> values = entry.getValue();
                    if (values != null && !values.isEmpty()) {
                        return values.get(0);
                    }
                }
            }
            return null;
        }
    }

    public interface HttpTransport {
        Response execute(
                String method,
                String url,
                String contentType,
                String body,
                Map<String, String> headers
        ) throws IOException;
    }

    private final HttpTransport mTransport;

    public ServiceHttpClient() {
        this(new DefaultHttpTransport());
    }

    public ServiceHttpClient(HttpTransport transport) {
        mTransport = transport != null ? transport : new DefaultHttpTransport();
    }

    public Response get(String url) throws IOException {
        return get(url, Collections.emptyMap());
    }

    public Response get(String url, Map<String, String> headers) throws IOException {
        return execute("GET", url, null, null, headers);
    }

    public Response postJson(String url, String jsonBody) throws IOException {
        return postJson(url, jsonBody, Collections.emptyMap());
    }

    public Response postJson(String url, String jsonBody, Map<String, String> headers) throws IOException {
        return execute("POST", url, "application/json; charset=UTF-8", jsonBody, headers);
    }

    public Response postForm(String url, String formBody) throws IOException {
        return postForm(url, formBody, Collections.emptyMap());
    }

    public Response postForm(String url, String formBody, Map<String, String> headers) throws IOException {
        return execute("POST", url, "application/x-www-form-urlencoded; charset=UTF-8", formBody, headers);
    }

    public Response execute(
            String method,
            String url,
            String contentType,
            String body,
            Map<String, String> headers
    ) throws IOException {
        try {
            return mTransport.execute(
                    method,
                    url,
                    contentType,
                    body,
                    headers != null ? headers : Collections.emptyMap()
            );
        } catch (FeedException e) {
            throw e;
        } catch (SocketTimeoutException e) {
            throw new FeedException(FeedErrorKind.NETWORK, 0, "Request timed out", e);
        } catch (UnknownHostException e) {
            throw new FeedException(FeedErrorKind.NETWORK, 0, "No internet connection or DNS lookup failed", e);
        } catch (IOException e) {
            throw new FeedException(
                    FeedErrorKind.NETWORK,
                    0,
                    e.getMessage() != null && !e.getMessage().isEmpty() ? e.getMessage() : "Network error",
                    e
            );
        }
    }

    private static final class DefaultHttpTransport implements HttpTransport {
        @Override
        public Response execute(
                String method,
                String url,
                String contentType,
                String body,
                Map<String, String> headers
        ) throws IOException {
            HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
            try {
                connection.setRequestMethod(method);
                connection.setConnectTimeout(DEFAULT_CONNECT_TIMEOUT_MS);
                connection.setReadTimeout(DEFAULT_READ_TIMEOUT_MS);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty("User-Agent", DEFAULT_USER_AGENT);
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9");

                if (headers != null) {
                    for (Map.Entry<String, String> entry : headers.entrySet()) {
                        if (entry.getKey() != null && entry.getValue() != null) {
                            connection.setRequestProperty(entry.getKey(), entry.getValue());
                        }
                    }
                }

                if (body != null) {
                    connection.setDoOutput(true);
                    if (contentType != null) {
                        connection.setRequestProperty("Content-Type", contentType);
                    }
                    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                    connection.setFixedLengthStreamingMode(bytes.length);
                    try (OutputStream os = connection.getOutputStream()) {
                        os.write(bytes);
                    }
                }

                int status = connection.getResponseCode();
                InputStream stream = (status >= 200 && status < 300)
                        ? connection.getInputStream()
                        : connection.getErrorStream();
                String responseBody = readAll(stream);
                Map<String, List<String>> responseHeaders = new HashMap<>(connection.getHeaderFields());
                return new Response(status, responseBody, responseHeaders);
            } finally {
                connection.disconnect();
            }
        }

        private static String readAll(InputStream stream) throws IOException {
            if (stream == null) {
                return "";
            }
            StringBuilder sb = new StringBuilder(1024);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                char[] buf = new char[4096];
                int n;
                while ((n = reader.read(buf)) != -1) {
                    sb.append(buf, 0, n);
                }
            }
            return sb.toString();
        }
    }
}
