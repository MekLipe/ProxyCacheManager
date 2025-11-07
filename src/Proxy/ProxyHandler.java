package Proxy;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * ProxyHandler: processa uma única conexão cliente.
 * Suporta apenas métodos GET (para simplificar) e espera requisições no formato "proxy" (linha de requisição com URL absoluta).
 *
 * Exemplo de linha de requisição que o curl -x envia:
 * GET http://example.com/path HTTP/1.1
 */
public class ProxyHandler implements Runnable {
    private final Socket clientSocket;
    private final CacheManager cache;

    public ProxyHandler(Socket clientSocket, CacheManager cache) {
        this.clientSocket = clientSocket;
        this.cache = cache;
    }

    @Override
    public void run() {
        try (InputStream clientIn = clientSocket.getInputStream();
             OutputStream clientOut = clientSocket.getOutputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(clientIn, StandardCharsets.ISO_8859_1))) {

            // Ler linha de requisição
            String requestLine = reader.readLine();
            if (requestLine == null || requestLine.isEmpty()) return;

            String[] requestParts = requestLine.split(" ");
            if (requestParts.length < 3) return;

            String method = requestParts[0];
            String urlStr = requestParts[1];

            // Só implementamos GET
            if (!"GET".equalsIgnoreCase(method)) {
                String resp = "HTTP/1.1 405 Method Not Allowed\r\n\r\nMethod Not Allowed";
                clientOut.write(resp.getBytes(StandardCharsets.ISO_8859_1));
                return;
            }

            URL url = new URL(urlStr);
            String cacheKey = sha256(urlStr);

            // Ler headers do cliente (copiamos para encaminhar)
            Map<String, String> headers = new LinkedHashMap<>();
            String line;
            while (!(line = reader.readLine()).isEmpty()) {
                int idx = line.indexOf(":");
                if (idx > 0) {
                    String name = line.substring(0, idx).trim();
                    String value = line.substring(idx + 1).trim();
                    headers.put(name, value);
                }
            }

            // Verifica cache
            byte[] cached = cache.get(cacheKey);
            if (cached != null) {
                // cache hit
                cache.notifyHit(urlStr, cached.length);
                clientOut.write(cached);
                clientOut.flush();
                return;
            }

            // cache miss -> abrir conexão com servidor remoto
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            // encaminhar alguns headers úteis
            if (headers.containsKey("User-Agent")) conn.setRequestProperty("User-Agent", headers.get("User-Agent"));
            if (headers.containsKey("Accept")) conn.setRequestProperty("Accept", headers.get("Accept"));

            conn.setInstanceFollowRedirects(true);
            conn.connect();

            int status = conn.getResponseCode();
            InputStream remoteIn;
            try {
                remoteIn = conn.getInputStream();
            } catch (IOException ioe) {
                remoteIn = conn.getErrorStream();
            }

            ByteArrayOutputStream buffer = new ByteArrayOutputStream();

            // Escrever status/status-line + headers para o client e também para o cache
            String statusLine = "HTTP/1.1 " + status + " " + conn.getResponseMessage() + "\r\n";
            buffer.write(statusLine.getBytes(StandardCharsets.ISO_8859_1));

            // Headers
            Map<String, List<String>> remoteHeaders = conn.getHeaderFields();
            for (Map.Entry<String, List<String>> e : remoteHeaders.entrySet()) {
                String key = e.getKey();
                if (key == null) continue;
                for (String val : e.getValue()) {
                    String h = key + ": " + val + "\r\n";
                    buffer.write(h.getBytes(StandardCharsets.ISO_8859_1));
                }
            }
            // separador de headers e body
            buffer.write("\r\n".getBytes(StandardCharsets.ISO_8859_1));

            // body
            if (remoteIn != null) {
                byte[] tmp = new byte[8192];
                int read;
                while ((read = remoteIn.read(tmp)) != -1) {
                    buffer.write(tmp, 0, read);
                }
            }

            byte[] responseBytes = buffer.toByteArray();

            // Salvar no cache (criptografado internamente)
            cache.put(cacheKey, urlStr, responseBytes);

            // Notificar miss
            cache.notifyMiss(urlStr, responseBytes.length);

            // Enviar ao cliente
            clientOut.write(responseBytes);
            clientOut.flush();

        } catch (Exception ex) {
            System.err.println("Erro no handler: " + ex.getMessage());
            ex.printStackTrace();
        } finally {
            try { clientSocket.close(); } catch (IOException ignored) {}
        }
    }

    private static String sha256(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(s.hashCode());
        }
    }
}
