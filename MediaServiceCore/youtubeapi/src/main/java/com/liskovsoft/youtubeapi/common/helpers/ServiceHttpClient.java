package com.liskovsoft.youtubeapi.common.helpers;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

/**
 * Zero-dependency HTTPS client with bounded timeouts and gzip support.
 */
public final class ServiceHttpClient {
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 15_000;
    private static final int MAX_RESPONSE_CHARS = 2 * 1024 * 1024;
    private static final String USER_AGENT = "NewTube/1.0 (Android)";

    public static final class Response {
        public final int code;
        public final String body;

        public Response(int code, String body) {
            this.code = code;
            this.body = body != null ? body : "";
        }

        public boolean isSuccessful() {
            return code >= 200 && code < 300;
        }
    }

    public Response get(String urlString) throws IOException {
        return execute("GET", urlString, null, null);
    }

    public Response postJson(String urlString, String jsonBody) throws IOException {
        return execute("POST", urlString, jsonBody, "application/json; charset=UTF-8");
    }

    public Response postForm(String urlString, String formBody) throws IOException {
        return execute("POST", urlString, formBody, "application/x-www-form-urlencoded; charset=UTF-8");
    }

    private Response execute(String method, String urlString, String body, String contentType) throws IOException {
        URL url = new URL(urlString);
        if (!"https".equalsIgnoreCase(url.getProtocol())) {
            throw new IOException("Only HTTPS endpoints are permitted");
        }
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        conn.setRequestProperty("User-Agent", USER_AGENT);
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("Accept-Encoding", "gzip");
        conn.setUseCaches(false);

        try {
            if (body != null) {
                byte[] payload = body.getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);
                if (contentType != null) {
                    conn.setRequestProperty("Content-Type", contentType);
                }
                conn.setFixedLengthStreamingMode(payload.length);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(payload);
                }
            }

            int code = conn.getResponseCode();
            InputStream rawStream = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String responseBody = rawStream != null
                    ? readStream(rawStream, "gzip".equalsIgnoreCase(conn.getContentEncoding()))
                    : "";
            return new Response(code, responseBody);
        } finally {
            conn.disconnect();
        }
    }

    private static String readStream(InputStream rawStream, boolean gzip) throws IOException {
        InputStream stream = gzip ? new GZIPInputStream(rawStream) : rawStream;
        StringBuilder sb = new StringBuilder(1024);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            char[] buffer = new char[4096];
            int total = 0;
            int read;
            while ((read = reader.read(buffer)) != -1) {
                total += read;
                if (total > MAX_RESPONSE_CHARS) {
                    throw new IOException("Response exceeded maximum allowed size");
                }
                sb.append(buffer, 0, read);
            }
        }
        return sb.toString();
    }
}
