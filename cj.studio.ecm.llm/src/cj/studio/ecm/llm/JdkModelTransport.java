package cj.studio.ecm.llm;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Bounded byte transport shared by the two adapters. Never follows redirects or logs bodies. */
final class JdkModelTransport implements HttpModelProvider.Transport {
    private static final int MAX_RESPONSE_BYTES = 1024 * 1024;
    private final int connectMillis;
    private final int readMillis;

    JdkModelTransport() { this(5000, 15000); }

    JdkModelTransport(int connectMillis, int readMillis) {
        if (connectMillis < 1 || readMillis < 1) { throw new IllegalArgumentException("Invalid timeout"); }
        this.connectMillis = connectMillis;
        this.readMillis = readMillis;
    }

    @Override
    public String post(URI endpoint, Map<String, String> headers, byte[] body) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) endpoint.toURL().openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setConnectTimeout(connectMillis);
            connection.setReadTimeout(readMillis);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            for (Map.Entry<String, String> header : headers.entrySet()) {
                connection.setRequestProperty(header.getKey(), header.getValue());
            }
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(body.length);
            try (OutputStream output = connection.getOutputStream()) { output.write(body); }
            if (connection.getResponseCode() != 200) {
                throw new IOException("Provider HTTP request failed");
            }
            if (connection.getContentLengthLong() > MAX_RESPONSE_BYTES) {
                throw new IOException("Provider response too large");
            }
            try (InputStream source = connection.getInputStream();
                 ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
                byte[] chunk = new byte[8192];
                int count;
                while ((count = source.read(chunk)) != -1) {
                    if (count > MAX_RESPONSE_BYTES - buffer.size()) {
                        throw new IOException("Provider response too large");
                    }
                    buffer.write(chunk, 0, count);
                }
                return StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(buffer.toByteArray())).toString();
            }
        } finally {
            connection.disconnect();
        }
    }
}
