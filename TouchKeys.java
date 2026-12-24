package kelimesavar;

import javax.swing.JPanel;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;

/** Telefon için ekran tuşları: dokunuşları oyunun klavye olaylarına çevirir. */
class TouchKeys extends JPanel {
    private static class Key {
        String label; int code; char ch; Rectangle r = new Rectangle();
        Key(String l, int code, char ch) { label = l; this.code = code; this.ch = ch; }
    }

    private final KelimeSavar game;
    private final List<Key> keys = new ArrayList<>();
    private Key down;

    TouchKeys(KelimeSavar game) {
        this.game = game;
        setFocusable(false);
        setBackground(new Color(11, 29, 46));
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                for (Key k : keys) if (k.r.contains(e.getPoint())) { down = k; send(k, true); break; }
                repaint();
            }
            @Override public void mouseReleased(MouseEvent e) {
                if (down != null) send(down, false);
                down = null;
                repaint();
            }
        });
        new javax.swing.Timer(200, e -> repaint()).start(); // dil değişince harfler güncellensin
    }

    private void send(Key k, boolean press) {
        long t = System.currentTimeMillis();
        if (k.ch != 0) {
            if (press) game.keyTyped(new KeyEvent(game, KeyEvent.KEY_TYPED, t, 0, KeyEvent.VK_UNDEFINED, k.ch));
            return;
        }
        KeyEvent ev = new KeyEvent(game, press ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED, t, 0, k.code, KeyEvent.CHAR_UNDEFINED);
        if (press) game.keyPressed(ev); else game.keyReleased(ev);
    }

    private String[] letters() {
        if (game.player.dirIdx == 1) return new String[]{"ertyuıopğü", "asdfghjklşi", "zcvbnmöç-"};
        if (game.player.langIdx == 2) return new String[]{"йцукенгшщзхъ", "фывапролджэ", "ячсмитьбю-"};
        if (game.player.langIdx == 1) return new String[]{"qwertzuiopü", "asdfghjklö", "yxcvbnm-"};
        return new String[]{"qwertyuiop", "asdfghjkl", "zxcvbnm-"};
    }

    private void layoutKeys() {
        List<List<Key>> rows = new ArrayList<>();
        List<Key> top = new ArrayList<>();
        for (int i = 0; i < 5; i++) top.add(new Key("" + (i + 1), KeyEvent.VK_1 + i, (char) 0));
        top.add(new Key("MENÜ", KeyEvent.VK_ESCAPE, (char) 0));
        rows.add(top);
        for (String s : letters()) {
            List<Key> row = new ArrayList<>();
            for (char c : s.toCharArray()) row.add(new Key("" + c, 0, c));
            rows.add(row);
        }
        rows.get(3).add(new Key("SİL", 0, '\b'));
        List<Key> bottom = new ArrayList<>();
        bottom.add(new Key("◄", KeyEvent.VK_LEFT, (char) 0));
        bottom.add(new Key("ATEŞ", KeyEvent.VK_SPACE, (char) 0));
        bottom.add(new Key("►", KeyEvent.VK_RIGHT, (char) 0));
        rows.add(bottom);
        keys.clear();
        int h = Math.min(58, getHeight() / rows.size());
        for (int i = 0; i < rows.size(); i++) {
            List<Key> row = rows.get(i);
            for (int j = 0; j < row.size(); j++) {
                int x = j * getWidth() / row.size(), x2 = (j + 1) * getWidth() / row.size();
                row.get(j).r.setBounds(x + 1, i * h + 1, x2 - x - 2, h - 2);
                keys.add(row.get(j));
            }
        }
    }

    @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        layoutKeys();
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        FontMetrics fm = g.getFontMetrics();
        for (Key k : keys) {
            g.setColor(down != null && down.label.equals(k.label) ? new Color(255, 190, 60) : new Color(40, 75, 105));
            g.fillRoundRect(k.r.x, k.r.y, k.r.width, k.r.height, 8, 8);
            g.setColor(Color.WHITE);
            g.drawString(k.label, k.r.x + (k.r.width - fm.stringWidth(k.label)) / 2,
                    k.r.y + (k.r.height + fm.getAscent()) / 2 - 2);
        }
    }
}
