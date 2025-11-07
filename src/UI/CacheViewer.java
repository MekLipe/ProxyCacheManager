package UI;

import Proxy.CacheManager;
import Proxy.CacheManager.CacheEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;

/**
 * CacheViewer: GUI Swing simples que mostra eventos de cache.
 * Registra-se como listener do CacheManager para atualizações em tempo real.
 */
public class CacheViewer implements CacheManager.CacheListener {
    private final CacheManager cache;
    private final JFrame frame;
    private final DefaultTableModel tableModel;

    public CacheViewer(CacheManager cache) {
        this.cache = cache;
        this.frame = new JFrame("Cache Viewer");
        this.tableModel = new DefaultTableModel(new Object[]{"URL / Key", "Timestamp", "Size (bytes)","Event"}, 0);
        cache.addListener(this);
    }

    public void showGui() {
        SwingUtilities.invokeLater(() -> {
            JTable table = new JTable(tableModel);
            table.setFillsViewportHeight(true);

            JPanel top = new JPanel(new FlowLayout(FlowLayout.CENTER));
            JButton btnClear = new JButton("Limpar Cache");
            btnClear.addActionListener(e -> {
                cache.clearAll();
            });
            JButton btnRefresh = new JButton("Atualizar");
            btnRefresh.addActionListener(e -> reloadEntries());
            top.add(btnRefresh);
            top.add(btnClear);

            frame.setLayout(new BorderLayout());
            frame.add(top, BorderLayout.NORTH);
            frame.add(new JScrollPane(table), BorderLayout.CENTER);
            frame.setSize(800, 400);
            frame.setLocationRelativeTo(null);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setVisible(true);

            // carrega entradas já existentes
            reloadEntries();
        });
    }

    private void reloadEntries() {
        SwingUtilities.invokeLater(() -> {
            tableModel.setRowCount(0);
            for (CacheEntry e : cache.listEntries()) {
                tableModel.addRow(new Object[]{
                        e.url != null ? e.url : e.key,
                        e.timestamp != null ? e.timestamp.toString() : "-",
                        e.size,
                        "stored"
                });
            }
        });
    }

    @Override
    public void onCacheHit(String url, int size) {
        SwingUtilities.invokeLater(() -> tableModel.addRow(new Object[]{url, "-", size, "HIT"}));
    }

    @Override
    public void onCacheMiss(String url, int size) {
        SwingUtilities.invokeLater(() -> tableModel.addRow(new Object[]{url, "-", size, "MISS"}));
    }

    @Override
    public void onEntryAdded(CacheEntry entry) {
        SwingUtilities.invokeLater(() -> tableModel.addRow(new Object[]{entry.url != null ? entry.url : entry.key, entry.timestamp.toString(), entry.size, "ADDED"}));
    }

    @Override
    public void onCacheCleared() {
        SwingUtilities.invokeLater(() -> tableModel.setRowCount(0));
    }
}
