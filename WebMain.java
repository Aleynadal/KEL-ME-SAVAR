package kelimesavar;

import javax.swing.JFrame;

/** Tarayıcı sürümünün giriş noktası: pencere çerçevesiz açılır. */
public class WebMain {
    public static void main(String[] args) {
        javax.swing.SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("Kelime Savar");
            KelimeSavar panel = new KelimeSavar();
            panel.frame = f;
            f.setUndecorated(true); // tarayıcıda başlık çubuğu gereksiz
            f.add(panel);
            if (args.length > 0 && args[0].equals("mobil")) { // telefon: oyun üstte, tuşlar altta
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
        });
    }
}
