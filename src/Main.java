import Proxy.ProxyServer;
import UI.CacheViewer;

public class Main {
    public static void main(String[] args) throws Exception {
        int proxyPort = 8085; // porta onde o proxy ficará escutando
        ProxyServer proxy = new ProxyServer(proxyPort);
        // Start GUI (opens a window)
        CacheViewer viewer = new CacheViewer(proxy.getCacheManager());
        viewer.showGui();

        // Start proxy (blocking)
        proxy.start();
    }
}
