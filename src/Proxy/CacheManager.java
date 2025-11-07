package Proxy;

import javax.crypto.SecretKey;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * CacheManager: gerencia armazenamento no disco (arquivos criptografados) e metadados em memória.
 * Notifica listeners (GUI) sobre novos eventos.
 */
public class CacheManager {
    private static final CacheManager INSTANCE = new CacheManager();
    private final Map<String, CacheEntry> index = new ConcurrentHashMap<>();
    private final List<CacheListener> listeners = Collections.synchronizedList(new ArrayList<>());
    private final Path cacheDir;
    private final SecretKey aesKey;

    private CacheManager() {
        this.cacheDir = Path.of("cache");
        if (!Files.exists(cacheDir)) {
            try { Files.createDirectories(cacheDir); } catch (IOException ignored) {}
        }
        this.aesKey = CryptoUtils.deriveKeyFromPassword("sua-senha-secreta-1234"); // troque a senha se quiser
    }

    public static CacheManager getInstance() {
        return INSTANCE;
    }

    public void addListener(CacheListener l) {
        listeners.add(l);
    }

    public void removeListener(CacheListener l) {
        listeners.remove(l);
    }

    public byte[] get(String key) {
        try {
            CacheEntry e = index.get(key);
            if (e == null) {
                Path p = cacheDir.resolve(key + ".aes");
                if (!Files.exists(p)) return null;
                byte[] enc = Files.readAllBytes(p);
                byte[] dec = CryptoUtils.decrypt(enc, aesKey);
                // reconstruir entry (dados básicos)
                CacheEntry re = new CacheEntry(key, eFilenameToUrl(key), Instant.now(), dec.length);
                index.put(key, re);
                return dec;
            } else {
                Path p = cacheDir.resolve(key + ".aes");
                if (!Files.exists(p)) return null;
                byte[] enc = Files.readAllBytes(p);
                return CryptoUtils.decrypt(enc, aesKey);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            return null;
        }
    }

    public void put(String key, String url, byte[] responseBytes) {
        try {
            byte[] enc = CryptoUtils.encrypt(responseBytes, aesKey);
            Path p = cacheDir.resolve(key + ".aes");
            Files.write(p, enc);

            CacheEntry entry = new CacheEntry(key, url, Instant.now(), responseBytes.length);
            index.put(key, entry);
            notifyAdded(entry);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // notificações para a GUI
    public void notifyHit(String url, int size) {
        for (CacheListener l : listeners) l.onCacheHit(url, size);
    }
    public void notifyMiss(String url, int size) {
        for (CacheListener l : listeners) l.onCacheMiss(url, size);
    }
    public void notifyAdded(CacheEntry entry) {
        for (CacheListener l : listeners) l.onEntryAdded(entry);
    }

    public Collection<CacheEntry> listEntries() {
        return index.values();
    }

    public void clearAll() {
        try {
            Files.list(cacheDir).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) {}
            });
            index.clear();
            for (CacheListener l : listeners) l.onCacheCleared();
        } catch (IOException e) { e.printStackTrace(); }
    }

    private String eFilenameToUrl(String key) {
        // chave é hash; para simplicidade retornamos hash — o real url é armazenado no CacheEntry apenas quando put é chamado.
        return key;
    }

    // metadado simples
    public static class CacheEntry {
        public final String key;
        public final String url;
        public final Instant timestamp;
        public final long size;

        public CacheEntry(String key, String url, Instant timestamp, long size) {
            this.key = key;
            this.url = url;
            this.timestamp = timestamp;
            this.size = size;
        }
    }

    public interface CacheListener {
        void onCacheHit(String url, int size);
        void onCacheMiss(String url, int size);
        void onEntryAdded(CacheEntry entry);
        void onCacheCleared();
    }
}
