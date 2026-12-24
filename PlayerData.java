package kelimesavar;

import java.io.*;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.Set;

import static kelimesavar.GameConfig.HULL_HP;

public class PlayerData {

    public int points, hullTier, armorLv, crewLv, hp, levelIdx, langIdx, dirIdx;
    public boolean hasSave;
    public int skor, dogru, yanlis; // liderlik tablosu için; mağazada harcanmaz
    public final Set<String> learnedKeys = new LinkedHashSet<>();
    public final int[] up = new int[GameConfig.UP_MAX.length];       // kademeli teçhizat seviyeleri
    public final int[] items = new int[GameConfig.ITEM_NAMES.length]; // sarf malzemesi adetleri

    public PlayerData() {
        load();
        if (!hasSave) hp = HULL_HP[hullTier];
    }

    public int maxHp() {
        return HULL_HP[hullTier];
    }

    private File saveFile() {
        return new File(System.getProperty("user.home"), ".kelimesavar.properties");
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("points", "" + points);
        p.setProperty("skor", "" + skor);
        p.setProperty("dogru", "" + dogru);
        p.setProperty("yanlis", "" + yanlis);
        p.setProperty("hull", "" + hullTier);
        p.setProperty("armor", "" + armorLv);
        p.setProperty("crew", "" + crewLv);
        p.setProperty("hp", "" + hp);
        p.setProperty("level", "" + levelIdx);
        p.setProperty("lang", "" + langIdx);
        p.setProperty("dir", "" + dirIdx);
        p.setProperty("learned", String.join("|", learnedKeys));
        p.setProperty("up", joinInts(up));
        p.setProperty("items", joinInts(items));
        try (OutputStream os = new FileOutputStream(saveFile())) {
            p.store(os, "Kelime Savar kaydi");
        } catch (IOException ignored) { }
    }

    public void load() {
        File f = saveFile();
        if (!f.isFile()) return;
        Properties p = new Properties();
        try (InputStream is = new FileInputStream(f)) {
            p.load(is);
        } catch (IOException e) {
            return;
        }
        points = geti(p, "points", 0, 0, 10_000_000);
        skor = geti(p, "skor", 0, 0, 10_000_000);
        dogru = geti(p, "dogru", 0, 0, 10_000_000);
        yanlis = geti(p, "yanlis", 0, 0, 10_000_000);
        hullTier = geti(p, "hull", 0, 0, 4);
        armorLv = geti(p, "armor", 0, 0, 3);
        crewLv = geti(p, "crew", 0, 0, 3);
        hp = geti(p, "hp", HULL_HP[hullTier], 1, HULL_HP[hullTier]);
        levelIdx = geti(p, "level", 0, 0, 5);
        langIdx = geti(p, "lang", 0, 0, 2);
        dirIdx = geti(p, "dir", 0, 0, 1);
        learnedKeys.clear();
        String lk = p.getProperty("learned", "");
        if (!lk.isEmpty()) learnedKeys.addAll(Arrays.asList(lk.split("\\|")));
        parseInts(p.getProperty("up", ""), up, GameConfig.UP_MAX);
        int[] itemMax = new int[items.length];
        java.util.Arrays.fill(itemMax, GameConfig.ITEM_MAX);
        parseInts(p.getProperty("items", ""), items, itemMax);
        hasSave = true;
    }

    private static String joinInts(int[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length; i++) sb.append(i > 0 ? "," : "").append(a[i]);
        return sb.toString();
    }

    private static void parseInts(String s, int[] out, int[] max) {
        java.util.Arrays.fill(out, 0);
        if (s.isEmpty()) return;
        String[] t = s.split(",");
        for (int i = 0; i < out.length && i < t.length; i++) {
            try {
                out[i] = Math.max(0, Math.min(max[i], Integer.parseInt(t[i].trim())));
            } catch (NumberFormatException ignored) { }
        }
    }

    private static int geti(Properties p, String k, int def, int lo, int hi) {
        try {
            return Math.max(lo, Math.min(hi, Integer.parseInt(p.getProperty(k, "" + def))));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public void resetProgress() {
        points = 0;
        skor = dogru = yanlis = 0;
        hullTier = 0;
        armorLv = 0;
        crewLv = 0;
        hp = HULL_HP[0];
        learnedKeys.clear();
        java.util.Arrays.fill(up, 0);
        java.util.Arrays.fill(items, 0);
        hasSave = false;
        save();
    }
}