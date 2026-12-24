package kelimesavar;

import javax.swing.JFrame;

/** Tarayıcı sürümünün giriş noktası: pencere çerçevesiz açılır. */
public class WebMain {
    /** Web sayfasındaki JavaScript tarafından karşılanır. */
    private static native void raporla(int puan, String seviye, String dil, String gemi, int kelime, int dogru, int yanlis);

    public static void main(String[] args) {
        // args[0]: kullanıcı adı. Her kullanıcının kaydı ayrı klasörde tutulur.
        if (args.length > 0) {
            String ad = String.format("%x", new java.math.BigInteger(1,
                    args[0].getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            java.io.File klasor = new java.io.File(System.getProperty("user.home"), "oyuncu-" + ad);
            klasor.mkdirs();
            System.setProperty("user.home", klasor.getPath());
        }
        javax.swing.SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("Kelime Savar");
            KelimeSavar panel = new KelimeSavar();
            panel.frame = f;
            f.setUndecorated(true); // tarayıcıda başlık çubuğu gereksiz
            f.add(panel);
            if (args.length > 1 && args[1].equals("mobil")) { // telefon: oyun üstte, tuşlar altta
                java.awt.Dimension d = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
                panel.setPreferredSize(new java.awt.Dimension(d.width, d.width * 3 / 4));
                f.remove(panel);
                f.add(panel, java.awt.BorderLayout.NORTH);
                f.add(new TouchKeys(panel), java.awt.BorderLayout.CENTER);
                f.setSize(d);
            } else {
                f.pack();
            }
            f.setLocation(0, 0);
            f.setVisible(true);
            panel.requestFocusInWindow();
            new javax.swing.Timer(10000, e -> {
                PlayerData p = panel.player;
                try {
                    raporla(p.skor, GameConfig.LEVELS[p.levelIdx], GameConfig.LANG_NAMES[p.langIdx],
                            GameConfig.SHIP_NAMES[p.hullTier], p.learnedKeys.size(), p.dogru, p.yanlis);
                } catch (UnsatisfiedLinkError yok) { /* masaüstünde kayıt gönderilmez */ }
            }).start();
        });
    }
}
