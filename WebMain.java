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
            f.pack();
            f.setLocation(0, 0);
            f.setVisible(true);
            panel.requestFocusInWindow();
        });
    }
}
