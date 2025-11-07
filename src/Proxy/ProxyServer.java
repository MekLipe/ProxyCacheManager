package Proxy;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ProxyServer: escuta em uma porta e delega cada conexão a um ProxyHandler.
 */
public class ProxyServer {
    private final int port;
    private final ExecutorService threadPool;
    private final CacheManager cacheManager;

    public ProxyServer(int port) {
        this.port = port;
        this.threadPool = Executors.newCachedThreadPool();
        this.cacheManager = CacheManager.getInstance();
    }

    public CacheManager getCacheManager() {
        return cacheManager;
    }

    public void start() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("ProxyServer ouvindo na porta " + port);
            while (true) {
                Socket clientSocket = serverSocket.accept();
                threadPool.submit(new ProxyHandler(clientSocket, cacheManager));
            }
        }
    }
}
