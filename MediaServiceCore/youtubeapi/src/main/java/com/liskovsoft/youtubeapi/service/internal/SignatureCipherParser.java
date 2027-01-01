package com.liskovsoft.youtubeapi.service.internal;

import com.liskovsoft.sharedutils.helpers.Helpers;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.HashMap;
import java.util.Map;

/**
 * Lightweight parser for YouTube signatureCipher / cipher fields and throttling 'n' parameters.
 * Does NOT bundle a heavy JavaScript runtime; provides an optional hook if a decipherer is wired later.
 * Never returns unresolved cipher URLs as playable URLs.
 */
public final class SignatureCipherParser {
    public interface SignatureDecipherer {
        String decipherSignature(String obfuscatedSig);
        String transformNParam(String nValue);
    }

    public static final class CipherComponents {
        public final String url;
        public final String obfuscatedSignature;
        public final String signatureParam;
        public final boolean hasNParam;

        public CipherComponents(String url, String obfuscatedSignature, String signatureParam, boolean hasNParam) {
            this.url = url != null ? url : "";
            this.obfuscatedSignature = obfuscatedSignature != null ? obfuscatedSignature : "";
            this.signatureParam = !Helpers.isNullOrBlank(signatureParam) ? signatureParam : "sig";
            this.hasNParam = hasNParam;
        }
    }

    private SignatureCipherParser() {}

    public static CipherComponents parseCipher(String rawCipher) {
        if (Helpers.isNullOrBlank(rawCipher)) {
            return null;
        }
        Map<String, String> params = parseQueryString(rawCipher);
        String baseUrl = params.getOrDefault("url", "");
        String sig = params.getOrDefault("s", "");
        String sp = params.getOrDefault("sp", "sig");
        return new CipherComponents(baseUrl, sig, sp, hasNParam(baseUrl));
    }

    public static String tryResolveCipherUrl(CipherComponents cipher, SignatureDecipherer decipherer) {
        if (cipher == null || decipherer == null || !cipher.url.startsWith("https://")) {
            return null;
        }
        if (Helpers.isNullOrBlank(cipher.obfuscatedSignature)) {
            return null;
        }
        String decodedSig = decipherer.decipherSignature(cipher.obfuscatedSignature);
        if (Helpers.isNullOrBlank(decodedSig)) {
            return null;
        }
        String separator = cipher.url.contains("?") ? "&" : "?";
        String resolved = cipher.url + separator + cipher.signatureParam + "=" + decodedSig;
        if (cipher.hasNParam) {
            String nVal = extractQueryParam(resolved, "n");
            if (!Helpers.isNullOrBlank(nVal)) {
                String transformed = decipherer.transformNParam(nVal);
                if (!Helpers.isNullOrBlank(transformed)) {
                    resolved = replaceQueryParam(resolved, "n", transformed);
                }
            }
        }
        return resolved;
    }

    public static boolean hasNParam(String url) {
        return !Helpers.isNullOrBlank(extractQueryParam(url, "n"));
    }

    public static String extractQueryParam(String url, String key) {
        if (Helpers.isNullOrBlank(url) || Helpers.isNullOrBlank(key)) {
            return null;
        }
        int qIdx = url.indexOf('?');
        if (qIdx < 0 || qIdx + 1 >= url.length()) {
            return null;
        }
        return parseQueryString(url.substring(qIdx + 1)).get(key);
    }

    private static String replaceQueryParam(String url, String key, String newValue) {
        String marker = key + "=";
        int idx = url.indexOf("?" + marker);
        if (idx < 0) idx = url.indexOf("&" + marker);
        if (idx < 0) return url;
        int valStart = idx + 1 + marker.length();
        int valEnd = url.indexOf('&', valStart);
        if (valEnd < 0) valEnd = url.length();
        return url.substring(0, valStart) + newValue + url.substring(valEnd);
    }

    private static Map<String, String> parseQueryString(String query) {
        Map<String, String> out = new HashMap<>();
        String[] pairs = query.split("&");
        for (String pair : pairs) {
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            try {
                String key = URLDecoder.decode(pair.substring(0, eq), "UTF-8");
                String val = URLDecoder.decode(pair.substring(eq + 1), "UTF-8");
                out.put(key, val);
            } catch (UnsupportedEncodingException ignored) {
                // UTF-8 is guaranteed on Android/JVM.
            }
        }
        return out;
    }
}
