package kelimesavar;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static kelimesavar.GameConfig.*;
import kelimesavar.GameEntities.*;
import kelimesavar.MapData.Liman;

public class KelimeSavar extends JPanel implements ActionListener, KeyListener, MouseListener, MouseMotionListener {

    final Random rnd = new Random();
    final SoundManager sound = new SoundManager();
    final PlayerData player = new PlayerData();
    final WordManager words = new WordManager();
    final GameRenderer renderer = new GameRenderer();

    State state = State.SETUP;
    final List<Btn> btns = new ArrayList<>();
    int sel, tick;
    double waveScroll;
    String msg = "";
    int msgT;
    boolean resetArmed;
    boolean focusGo;

    // rota
    int startPort = -1, destPort = -1;

    // sefer
    final List<Enemy> enemies = new ArrayList<>();
    final List<Particle> particles = new ArrayList<>();
    final List<FloatText> texts = new ArrayList<>();
    final List<Ball> balls = new ArrayList<>();
    final List<Word> resultLearned = new ArrayList<>();
    final List<Word> resultMissed = new ArrayList<>();
    int resultPage;

    String buffer = "";
    double aim; // radyan, 0 = dümdüz yukarı
    boolean aimLeft, aimRight;
    int fireCd;

    int voyageT, voyageLen, voyagePoints, combo, destroyed, mistakes, danger;
    int waveTimer, waveLeft, spawnGap, bottleTimer, crewTimer;
    int flash, shake, banner;
    String bannerText = "";
    boolean paused;
    double routeKm;
    MapData.Route route;
    int mapView = 0;            // 0 = Dünya, 1 = Akdeniz, 2 = Avrupa
    int nextPass, passT;        // sıradaki geçilecek şehir, geçiş yazısının süresi
    String passText = "", curSea = "";
    int passKind;
    final ArrayDeque<MapData.Pass> passQueue = new ArrayDeque<>();
    final List<String> passedNames = new ArrayList<>();

    // fırtına (kelime bilinemeyince hava kararır) ve yazı tamponu temizleme
    double storm;               // 0..1 fırtına şiddeti
    int lightning, lightX, stormCd, deadBufT;

    // batma animasyonu: can bitince gemi ~3 sn boyunca batar, sonra sonuç ekranı gelir
    static final int SINK_FRAMES = 170;
    int sinkT;

    // eşyalar ve etkileri
    int hourglassT;             // kum saatinin kalan süresi (kare)
    boolean shield, bombArmed;  // kalkan aktif mi / sıradaki top patlayıcı mı
    int shopTab;                // tersane sekmesi: 0 gemi, 1 teçhizat, 2 eşyalar

    // duraklatma / çıkış / tam ekran
    int confirm;                // 0: yok, 1: seferi bırak onayı, 2: oyundan çık onayı
    boolean fullscreen;
    JFrame frame;
    double scale = 1, offX, offY; // tam ekranda 800x600 oyun alanını ortalamak için

    // sonuç
    boolean won, leveledUp;
    int earned, arrivalBonus;

    public KelimeSavar() {
        setPreferredSize(new Dimension(W, H));
        setFocusable(true);
        addKeyListener(this);
        addMouseListener(this);
        addMouseMotionListener(this);
        setBackground(Color.BLACK);
        addFocusListener(new FocusAdapter() { // pencere arka plana geçerse sefer otomatik durur
            @Override
            public void focusLost(FocusEvent e) {
                if (state == State.SAILING && !paused && confirm == 0) togglePause();
            }
        });

        sound.startMusic();
        new javax.swing.Timer(16, this).start(); // oyun döngüsü (~60 FPS)
    }

    void go(State s) {
        focusGo = false;
        state = s;
        msg = "";
        msgT = 0;
        resetArmed = false;
        sel = s == State.SETUP ? player.levelIdx : s == State.HARBOR ? 1 : 0;
    }

    void say(String m) {
        msg = m;
        msgT = 150;
    }

    void startVoyage() {
        Liman a = MapData.PORTS[startPort], b = MapData.PORTS[destPort];
        route = MapData.route(a, b);
        routeKm = route.km;
        danger = route.danger;
        voyageLen = voyageSecs(routeKm) * 60;
        nextPass = 0;
        passT = 0;
        passText = "";
        curSea = "";
        passKind = 0;
        passQueue.clear();
        passedNames.clear();
        storm = 0;
        lightning = 0;
        stormCd = 0;
        deadBufT = 0;
        hourglassT = 0;
        shield = false;
        bombArmed = false;
        sinkT = 0;
        player.hp = player.maxHp();
        voyageT = 0;
        voyagePoints = 0;
        combo = 0;
        destroyed = 0;
        mistakes = 0;
        enemies.clear();
        particles.clear();
        texts.clear();
        words.resetVoyageTracking();
        buffer = "";
        paused = false;
        flash = 0;
        shake = 0;
        balls.clear();
        aim = 0;
        aimLeft = false;
        aimRight = false;
        fireCd = 0;
        waveTimer = FIRST_WAVE_DELAY;
        waveLeft = 0;
        spawnGap = 0;
        bottleTimer = FIRST_BOTTLE_DELAY;
        crewTimer = 0;
        banner = 120;
        bannerText = "Yelken açıldı!";
        go(State.SAILING);
        sound.tone(400, 700, 200, 0.4);
    }

    private void updateSailing() {
        if (paused) return;
        if (sinkT > 0) { // gemi batıyor: oyun donar, sadece batma sahnesi akar
            updateSinking();
            return;
        }
        if (route != null) {
            while (nextPass < route.passed.size() && voyageT >= route.passed.get(nextPass).frac * voyageLen) {
                MapData.Pass ps = route.passed.get(nextPass++);
                if (ps.kind == MapData.KIND_SEA) {
                    curSea = ps.name;
                } else {
                    passedNames.add(ps.name);
                    passQueue.add(ps); // şehir/boğaz yazıları sırayla, üst üste binmeden gösterilir
                }
            }
        }
        if (passT > 0) passT--;
        if (passT == 0 && !passQueue.isEmpty()) {
            MapData.Pass ps = passQueue.poll();
            passText = ps.name;
            passKind = ps.kind;
            passT = 200;
            if (ps.kind == MapData.KIND_CITY) sound.tone(660, 990, 140, 0.25);
            else sound.tone(440, 660, 140, 0.25);
        }
        if (++voyageT >= voyageLen) {
            finishVoyage(true);
            return;
        }

        if (waveLeft > 0) {
            if (--spawnGap <= 0 && enemies.size() >= MAX_ON_SCREEN) {
                spawnGap = 30;
            } else if (spawnGap <= 0) {
                spawnHostile();
                waveLeft--;
                spawnGap = SPAWN_GAP_MIN + rnd.nextInt(SPAWN_GAP_VAR);
                if (waveLeft == 0) {
                    waveTimer = WAVE_REST_BASE - danger * WAVE_REST_DANGER + rnd.nextInt(WAVE_REST_VAR);
                }
            }
        } else if (--waveTimer <= 0) {
            waveLeft = 2 + danger + rnd.nextInt(2);
            spawnGap = 0;
            banner = 100;
            bannerText = danger >= 2 ? "KORSANLAR SALDIRIYOR!" : "KÖPEK BALIKLARI!";
            sound.tone(220, 120, 300, 0.4);
        }

        if (--bottleTimer <= 0) {
            if (enemies.size() >= MAX_ON_SCREEN) {
                bottleTimer = 60;
            } else {
                spawnBottle();
                bottleTimer = BOTTLE_GAP_MIN + rnd.nextInt(BOTTLE_GAP_VAR);
            }
        }

        for (int i = enemies.size() - 1; i >= 0; i--) {
            Enemy e = enemies.get(i);
            e.age++;
            double sf = speedFactor();
            double nx = e.x + e.vx * sf, ny = e.y + e.vy * sf;
            if (e.kind == Kind.BOTTLE) nx += Math.sin(e.age * 0.04) * 0.4;
            if (!blockedByOther(e, nx, ny)) { // öndeki bir kelimeye binecekse bekler
                e.x = nx;
                e.y = ny;
            }
            if (e.kind == Kind.BOTTLE) {
                if (e.y >= STRIKE_Y) {
                    words.markMissed(e, rnd);
                    enemies.remove(i);
                    stormHit(0.3);
                }
            } else if (e.y >= STRIKE_Y) {
                hitShip(e);
                enemies.remove(i);
                if (player.hp <= 0) {
                    if (player.items[IT_BOAT] > 0) { // cankurtaran sandalı: yarım canla devam
                        player.items[IT_BOAT]--;
                        player.hp = Math.max(1, player.maxHp() / 2);
                        explode(SHIP_X, SHIP_Y - 20, new Color(255, 170, 60), 40);
                        texts.add(new FloatText(SHIP_X, SHIP_Y - 70, "CANKURTARAN SANDALI!", new Color(255, 200, 90)));
                        sound.tone(500, 900, 300, 0.5);
                    } else {
                        startSinking();
                        return;
                    }
                }
            }
        }

        // nişan döndürme
        if (aimLeft) aim -= AIM_SPEED;
        if (aimRight) aim += AIM_SPEED;
        aim = Math.max(-AIM_MAX, Math.min(AIM_MAX, aim));
        if (fireCd > 0) fireCd--;
        if (hourglassT > 0) hourglassT--;
        storm = Math.max(0, storm - 0.0008 * (1 + 0.5 * player.up[UP_RAIN])); // fırtına yaklaşık 20 sn'de diner
        if (lightning > 0) lightning--;
        if (stormCd > 0) stormCd--;
        if (storm > 0.45 && stormCd <= 0 && rnd.nextInt(300) == 0) { // fırtınada ara sıra şimşek
            lightning = 12;
            lightX = 80 + rnd.nextInt(W - 160);
            sound.thunder();
            stormCd = 180;
        }
        pruneBuffer();

        // toplar: çarptığı düşmanın çevirisi topun taşıdığı kelimeyle eşleşirse patlatır
        for (int i = balls.size() - 1; i >= 0; i--) {
            Ball b = balls.get(i);
            homing(b);
            b.x += b.vx;
            b.y += b.vy;
            b.life--;
            Enemy hit = null;
            for (Enemy e : enemies) {
                if (Math.hypot(e.x - b.x, e.y - b.y) < 40) {
                    hit = e;
                    break;
                }
            }
            if (hit != null) {
                balls.remove(i);
                if (hit.answer.equals(b.word)) {
                    if (b.bomb) blast(hit);
                    destroy(hit);
                    player.dogru++;
                } else if (!b.extra) {
                    combo = 0;
                    mistakes++;
                    player.yanlis++;
                    flash = 6;
                    explode(b.x, b.y, new Color(255, 100, 100), 14);
                    texts.add(new FloatText(hit.x, hit.y - 25, "YANLIŞ!", new Color(255, 100, 100)));
                    sound.tone(160, 110, 160, 0.35);
                    stormHit(0.35);
                }
            } else if (b.life <= 0 || b.x < -20 || b.x > W + 20 || b.y < -20 || b.y > H + 20) {
                balls.remove(i);
                if (!b.extra) {
                    combo = 0;
                    texts.add(new FloatText(Math.max(30, Math.min(W - 30, b.x)), Math.max(90, b.y), "ISKA!", new Color(255, 120, 120)));
                }
            }
        }

        if (player.crewLv > 0 && player.hp < player.maxHp() && ++crewTimer >= CREW_CD[player.crewLv]) {
            player.hp++;
            crewTimer = 0;
        }
    }

    /** Düşmanın yolunun ne kadarını aldığına göre açılan harf sayısı (0-3). */
    public int hintCount(Enemy e) {
        if (e.revealed) return e.answer.length(); // ipucu fişeği
        double prog = (e.y - ENEMY_START_Y) / e.total;
        double s = 0.07 * player.up[UP_GUIDE]; // rehber kaptan: ipuçları daha erken açılır
        int n = prog >= HINT3_AT - s ? 3 : prog >= HINT2_AT - s ? 2 : prog >= HINT1_AT - s ? 1 : 0;
        if (player.up[UP_GUIDE] >= 3 && prog >= 0.80) n = 4;
        return Math.min(n, e.answer.length());
    }

    private static double labelW(Enemy e) {
        return Math.max(e.prompt.length() * 10, e.answer.length() * 11) + 26;
    }

    /** (nx, ny) konumu, önde giden başka bir düşmanın kelime kutusuyla çakışıyor mu? */
    private boolean blockedByOther(Enemy e, double nx, double ny) {
        int ei = enemies.indexOf(e);
        for (int j = 0; j < enemies.size(); j++) {
            Enemy o = enemies.get(j);
            if (o == e) continue;
            boolean ahead = o.y > e.y || (o.y == e.y && j < ei);
            if (!ahead) continue;
            if (Math.abs(o.x - nx) < (labelW(e) + labelW(o)) / 2 + 8 && Math.abs(o.y - ny) < 70) return true;
        }
        return false;
    }

    private void hitShip(Enemy e) {
        if (shield) { // kalkan saldırıyı engeller
            shield = false;
            words.markMissed(e, rnd);
            explode(SHIP_X, SHIP_Y - 30, new Color(120, 200, 255), 30);
            texts.add(new FloatText(SHIP_X, SHIP_Y - 60, "KALKAN!", new Color(140, 220, 255)));
            sound.tone(900, 500, 200, 0.4);
            return;
        }
        int base = player.maxHp() / MISSES_TO_SINK;
        int dmg = Math.max(1, (int) Math.round(base * (1 - 0.15 * player.armorLv)));
        player.hp = Math.max(0, player.hp - dmg);
        combo = 0;
        shake = 16;
        flash = 8;
        words.markMissed(e, rnd);
        explode(SHIP_X + (e.x - SHIP_X) * 0.3, SHIP_Y - 30, new Color(255, 80, 60), 26);
        texts.add(new FloatText(SHIP_X, SHIP_Y - 50, "-" + dmg, new Color(255, 90, 90)));
        sound.tone(140, 50, 260, 0.6);
        stormHit(0.5);
    }

    private void startSinking() {
        sinkT = SINK_FRAMES;
        buffer = "";
        aimLeft = false;
        aimRight = false;
        balls.clear();
        storm = 1;
        lightning = 14;
        lightX = 80 + rnd.nextInt(W - 160);
        shake = 30;
        flash = 10;
        explode(SHIP_X, SHIP_Y - 20, new Color(255, 120, 50), 70);
        sound.storm();
        sound.tone(220, 40, 1000, 0.6);
    }

    private void updateSinking() {
        sinkT--;
        if (lightning > 0) lightning--; // şimşek parlaması sönsün
        if (sinkT % 4 == 0) explode(SHIP_X + rnd.nextInt(80) - 40, SHIP_Y + 45, new Color(210, 235, 255), 4); // kabarcıklar
        if (sinkT == SINK_FRAMES - 70) {
            lightning = 12;
            lightX = 80 + rnd.nextInt(W - 160);
            sound.thunder();
        }
        if (sinkT == 0) finishVoyage(false);
    }

    /** Kelime bilinemedi/kaçtı: hava kararır, şimşek çakar, fırtına sesi çıkar. */
    private void stormHit(double amount) {
        storm = Math.min(1, storm + amount * (1 - 0.25 * player.up[UP_RAIN]));
        lightning = 14;
        lightX = 80 + rnd.nextInt(W - 160);
        if (stormCd <= 0) {
            sound.storm();
            stormCd = 150;
        }
    }

    /** Yazılan harfler artık hiçbir düşmanın cevabına uymuyorsa (düşman kaçtı/gitti) ~1,2 sn sonra otomatik silinir. */
    private void pruneBuffer() {
        if (buffer.isEmpty()) {
            deadBufT = 0;
            return;
        }
        for (Enemy e : enemies) {
            if (e.answer.startsWith(buffer)) {
                deadBufT = 0;
                return;
            }
        }
        if (++deadBufT >= 72) {
            buffer = "";
            deadBufT = 0;
            texts.add(new FloatText(SHIP_X, SHIP_Y - 90, "Yazı silindi", new Color(255, 200, 120)));
        }
    }

    private Enemy makeEnemy(Kind k, Word w) {
        Enemy e = new Enemy();
        e.kind = k;
        e.word = w;
        e.prompt = words.promptOf(w, player);
        e.answerShown = words.answerOf(w, player);
        e.answer = words.norm(e.answerShown, player);
        e.y = ENEMY_START_Y;
        e.x = 80 + rnd.nextInt(W - 160);
        for (int t = 0; t < 30; t++) {
            boolean ok = true;
            for (Enemy o : enemies) {
                if (o.y < 300 && Math.abs(o.x - e.x) < (labelW(e) + labelW(o)) / 2 + 20) ok = false;
            }
            if (ok) break;
            e.x = 80 + rnd.nextInt(W - 160);
        }
        int len = e.answer.length();
        double frames;
        if (k == Kind.BOTTLE) {
            frames = 60 * (BOTTLE_BASE_SEC + BOTTLE_PER_CHAR * len);
            e.vx = 0;
            e.total = STRIKE_Y - e.y;
            e.vy = e.total / frames;
        } else {
            double sec = k == Kind.PIRATE ? PIRATE_BASE_SEC + PIRATE_PER_CHAR * len : SHARK_BASE_SEC + SHARK_PER_CHAR * len;
            frames = 60 * sec / (1 + 0.08 * (danger - 1));
            double dx = SHIP_X - e.x, dy = SHIP_Y - e.y;
            e.total = STRIKE_Y - e.y;
            e.vy = e.total / frames;
            e.vx = dx / dy * e.vy;
        }
        return e;
    }

    private void spawnHostile() {
        Word w = words.pickWord(player, enemies, rnd);
        if (w == null) return;
        boolean pirate = rnd.nextDouble() < 0.25 + 0.15 * danger;
        enemies.add(makeEnemy(pirate ? Kind.PIRATE : Kind.SHARK, w));
    }

    private void spawnBottle() {
        Word w = words.pickWord(player, enemies, rnd);
        if (w != null) enemies.add(makeEnemy(Kind.BOTTLE, w));
    }

    private void finishVoyage(boolean win) {
        sinkT = 0;
        won = win;
        leveledUp = false;
        arrivalBonus = 0;
        int acc = accuracy();
        if (win) {
            arrivalBonus = (int) (routeKm / ARRIVAL_KM_PER_POINT);
            earned = voyagePoints + arrivalBonus;
            if (destroyed >= 5 && acc >= 85 && player.levelIdx < LEVELS.length - 1) {
                player.levelIdx++;
                leveledUp = true;
            }
            sound.tone(500, 900, 400, 0.5);
        } else {
            earned = voyagePoints / 2;
            player.hp = player.maxHp();
            sound.tone(300, 60, 700, 0.6);
        }
        player.points += earned;
        enemies.clear();
        balls.clear();
        buffer = "";
        aimLeft = false;
        aimRight = false;
        resultLearned.clear();
        resultLearned.addAll(words.learnedNow);
        resultMissed.clear();
        resultMissed.addAll(words.missedNow);
        resultPage = 0;
        player.save();
        go(State.RESULT);
    }

    int accuracy() {
        int t = destroyed + mistakes;
        return t == 0 ? 100 : destroyed * 100 / t;
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        update();
        repaint();
    }

    private void update() {
        tick++;
        waveScroll += state == State.SAILING && !paused ? 1.1 : 0.35;

        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            p.x += p.vx;
            p.y += p.vy;
            p.vy += 0.06;
            p.life--;
            if (p.life <= 0) particles.remove(i);
        }
        for (int i = texts.size() - 1; i >= 0; i--) {
            FloatText t = texts.get(i);
            t.y -= 0.6;
            t.life--;
            if (t.life <= 0) texts.remove(i);
        }
        if (flash > 0) flash--;
        if (shake > 0) shake--;
        if (banner > 0) banner--;
        if (msgT > 0) msgT--;

        if (state == State.SAILING) updateSailing();
    }

    private void explode(double x, double y, Color c, int n) {
        for (int i = 0; i < n; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2, sp = 1 + rnd.nextDouble() * 4;
            particles.add(new Particle(x, y, Math.cos(ang) * sp, Math.sin(ang) * sp - 1, 25 + rnd.nextInt(25), c));
        }
    }

    private void destroy(Enemy e) {
        combo++;
        destroyed++;
        words.markLearned(e.word, player);
        double mul = (1 + 0.25 * (danger - 1)) * (e.kind == Kind.PIRATE ? 1.5 : 1.0);
        int gain = e.kind == Kind.BOTTLE ? 12 + e.answer.length() * 2
                : (int) Math.round((6 + e.answer.length() + combo * 2) * mul);
        voyagePoints += gain;
        player.skor += gain;
        Color col = e.kind == Kind.PIRATE ? new Color(255, 140, 60)
                : e.kind == Kind.BOTTLE ? new Color(255, 214, 0) : new Color(220, 240, 255);
        explode(e.x, e.y, col, 34);
        texts.add(new FloatText(e.x, e.y, "+" + gain, new Color(255, 230, 90)));
        sound.tone(700, 1200, 100, 0.35);
        enemies.remove(e);
    }

    private Ball makeBall(String word, double ang, boolean extra) {
        Ball b = new Ball();
        b.word = word;
        b.extra = extra;
        b.x = SHIP_X + Math.sin(ang) * 34;
        b.y = SHIP_Y - 30 - Math.cos(ang) * 34;
        b.vx = Math.sin(ang) * BALL_SPEED;
        b.vy = -Math.cos(ang) * BALL_SPEED;
        return b;
    }

    private void fireBall() {
        if (fireCd > 0 || sinkT > 0) return;
        if (buffer.isEmpty()) {
            texts.add(new FloatText(SHIP_X, SHIP_Y - 90, "Önce çeviriyi yaz!", new Color(255, 200, 120)));
            fireCd = 20;
            return;
        }
        Ball b = makeBall(buffer, aim, false);
        if (bombArmed) { // patlayıcı top
            b.bomb = true;
            bombArmed = false;
        }
        balls.add(b);
        // çift atış: ikinci top aynı kelimeyi biraz yandan taşır (kaçırırsa ceza yok)
        int dl = player.up[UP_DOUBLE];
        if (dl > 0 && rnd.nextDouble() < (dl >= 3 ? 1.0 : dl == 2 ? 0.6 : 0.35)) {
            double a2 = Math.max(-AIM_MAX, Math.min(AIM_MAX, aim + (rnd.nextBoolean() ? 0.12 : -0.12)));
            balls.add(makeBall(buffer, a2, true));
        }
        buffer = "";
        fireCd = Math.max(8, FIRE_COOLDOWN - 2 * player.up[UP_RELOAD]);
        explode(b.x, b.y, new Color(255, 200, 90), 8);
        sound.boom();
    }

    /** Dürbün: doğru kelimeyi taşıyan top, o kelimenin düşmanına doğru hafifçe yönelir. */
    private void homing(Ball b) {
        int lv = player.up[UP_SCOPE];
        if (lv == 0 || b.vx == 0 && b.vy == 0) return;
        double head = Math.atan2(b.vx, -b.vy), cone = 0.2 + 0.15 * lv, best = 1e9, diff = 0;
        Enemy tgt = null;
        for (Enemy e : enemies) {
            if (!e.answer.equals(b.word)) continue;
            double d = angleDiff(Math.atan2(e.x - b.x, -(e.y - b.y)), head);
            if (Math.abs(d) < cone && Math.abs(d) < best) {
                best = Math.abs(d);
                diff = d;
                tgt = e;
            }
        }
        if (tgt == null) return;
        double h = head + Math.max(-0.012 * lv, Math.min(0.012 * lv, diff));
        double sp = Math.hypot(b.vx, b.vy);
        b.vx = Math.sin(h) * sp;
        b.vy = -Math.cos(h) * sp;
    }

    private static double angleDiff(double a, double b) {
        double d = a - b;
        while (d > Math.PI) d -= 2 * Math.PI;
        while (d < -Math.PI) d += 2 * Math.PI;
        return d;
    }

    /** Çapa ve kum saatine göre düşman hız çarpanı. */
    private double speedFactor() {
        double f = 1 - 0.08 * player.up[UP_ANCHOR];
        if (hourglassT > 0) f *= 0.35;
        return f;
    }

    /** Patlayıcı top: isabet noktasındaki diğer düşmanları da yok eder (öğrenme sayılmaz, yarım puan). */
    private void blast(Enemy c) {
        explode(c.x, c.y, new Color(255, 150, 40), 60);
        flash = 8;
        shake = 12;
        sound.boom();
        for (int j = enemies.size() - 1; j >= 0; j--) {
            Enemy o = enemies.get(j);
            if (o == c || Math.hypot(o.x - c.x, o.y - c.y) > 170) continue;
            int gain = 8 + o.answer.length();
            voyagePoints += gain;
        player.skor += gain;
            destroyed++;
            explode(o.x, o.y, new Color(255, 190, 80), 26);
            texts.add(new FloatText(o.x, o.y, "+" + gain, new Color(255, 230, 90)));
            enemies.remove(j);
        }
    }

    /** Seyirde 1-5 tuşları: sarf malzemesi kullan. */
    private void useItem(int slot) {
        if (state != State.SAILING || paused || sinkT > 0) return;
        String name = ITEM_NAMES[slot];
        if (slot == IT_BOAT) {
            texts.add(new FloatText(SHIP_X, SHIP_Y - 90, "Sandal gemi batınca otomatik kullanılır", new Color(255, 200, 120)));
            return;
        }
        if (player.items[slot] <= 0) {
            texts.add(new FloatText(SHIP_X, SHIP_Y - 90, name + " yok!", new Color(255, 150, 120)));
            return;
        }
        switch (slot) {
            case IT_HOURGLASS:
                if (hourglassT > 0) return;
                hourglassT = 300;
                texts.add(new FloatText(SHIP_X, SHIP_Y - 90, "ZAMAN YAVAŞLADI!", new Color(140, 220, 255)));
                sound.tone(400, 200, 400, 0.4);
                break;
            case IT_FLARE: {
                Enemy t = null;
                for (Enemy e : enemies) if (!e.revealed && (t == null || e.y > t.y)) t = e;
                if (t == null) return;
                t.revealed = true;
                explode(t.x, t.y, new Color(255, 255, 140), 20);
                texts.add(new FloatText(t.x, t.y - 30, "İPUCU!", new Color(255, 240, 120)));
                sound.tone(900, 1300, 160, 0.4);
                break;
            }
            case IT_SHIELD:
                if (shield) return;
                shield = true;
                texts.add(new FloatText(SHIP_X, SHIP_Y - 90, "KALKAN HAZIR!", new Color(140, 220, 255)));
                sound.tone(500, 800, 200, 0.4);
                break;
            default: // patlayıcı top
                if (bombArmed) return;
                bombArmed = true;
                texts.add(new FloatText(SHIP_X, SHIP_Y - 90, "PATLAYICI TOP HAZIR!", new Color(255, 170, 70)));
                sound.tone(300, 500, 200, 0.4);
        }
        player.items[slot]--;
    }

    @Override
    public void keyTyped(KeyEvent ev) {
        if (state != State.SAILING || paused || sinkT > 0) return;
        char c = ev.getKeyChar();
        if (c == '\b') {
            if (!buffer.isEmpty()) buffer = buffer.substring(0, buffer.length() - 1);
            return;
        }
        if (!(Character.isLetter(c) || c == '-')) return;
        if (buffer.length() >= 24) return;
        buffer += words.norm(String.valueOf(c), player);
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.VK_F2) { sound.toggleMusic(); return; }
        if (k == KeyEvent.VK_F3) { sound.toggleSfx(); return; }

        if (confirm != 0) { // "Emin misin?" penceresi açıkken sadece onun tuşları çalışır
            if (k == KeyEvent.VK_ESCAPE || k == KeyEvent.VK_H || k == KeyEvent.VK_N) { confirm = 0; sel = 0; }
            else if (k == KeyEvent.VK_E || k == KeyEvent.VK_Y) confirmYes();
            else if (k == KeyEvent.VK_LEFT) moveSel(-1, 0);
            else if (k == KeyEvent.VK_RIGHT) moveSel(1, 0);
            else if (k == KeyEvent.VK_UP) moveSel(0, -1);
            else if (k == KeyEvent.VK_DOWN) moveSel(0, 1);
            else if (k == KeyEvent.VK_ENTER || k == KeyEvent.VK_SPACE) activate();
            return;
        }

        if (state == State.SAILING) {
            if (paused) { // duraklatma menüsü
                if (k == KeyEvent.VK_ESCAPE) togglePause();
                else if (k == KeyEvent.VK_UP) moveSel(0, -1);
                else if (k == KeyEvent.VK_DOWN) moveSel(0, 1);
                else if (k == KeyEvent.VK_ENTER || k == KeyEvent.VK_SPACE) activate();
                else if (k == KeyEvent.VK_Q) askLeave();
                return;
            }
            if (k >= KeyEvent.VK_1 && k <= KeyEvent.VK_5) { useItem(k - KeyEvent.VK_1); return; }
            if (k >= KeyEvent.VK_NUMPAD1 && k <= KeyEvent.VK_NUMPAD5) { useItem(k - KeyEvent.VK_NUMPAD1); return; }
            if (k == KeyEvent.VK_LEFT) aimLeft = true;
            else if (k == KeyEvent.VK_RIGHT) aimRight = true;
            else if (k == KeyEvent.VK_SPACE || k == KeyEvent.VK_ENTER || k == KeyEvent.VK_UP) fireBall();
            else if (k == KeyEvent.VK_DOWN) aim = 0;
            else if (k == KeyEvent.VK_DELETE || (k == KeyEvent.VK_BACK_SPACE && e.isControlDown())) buffer = "";
            else if (k == KeyEvent.VK_ESCAPE) togglePause();
            return;
        }
        switch (k) {
            case KeyEvent.VK_LEFT: moveSel(-1, 0); break;
            case KeyEvent.VK_RIGHT: moveSel(1, 0); break;
            case KeyEvent.VK_UP: moveSel(0, -1); break;
            case KeyEvent.VK_DOWN: moveSel(0, 1); break;
            case KeyEvent.VK_ENTER:
            case KeyEvent.VK_SPACE: activate(); break;
            case KeyEvent.VK_ESCAPE:
                if (state == State.SHOP || state == State.MAP) go(State.HARBOR);
                else if (state == State.HARBOR) askExit();
                break;
            default: break;
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.VK_LEFT) aimLeft = false;
        else if (k == KeyEvent.VK_RIGHT) aimRight = false;
    }

    private void activate() {
        if (sel >= 0 && sel < btns.size() && btns.get(sel).act != null) {
            try {
                btns.get(sel).act.run();
            } catch (RuntimeException ex) {
                ex.printStackTrace();
                say("HATA: " + ex);
            }
        }
    }

    private void moveSel(int dx, int dy) {
        if (btns.isEmpty()) return;
        Rectangle c = btns.get(Math.min(sel, btns.size() - 1)).r;
        double cx = c.getCenterX(), cy = c.getCenterY(), best = Double.MAX_VALUE;
        int bi = -1;
        for (int i = 0; i < btns.size(); i++) {
            if (i == sel) continue;
            double vx = btns.get(i).r.getCenterX() - cx, vy = btns.get(i).r.getCenterY() - cy;
            double along = dx * vx + dy * vy;
            if (along <= 1) continue;
            double perp = Math.abs(dx * vy - dy * vx);
            double cost = along + 2.5 * perp;
            if (cost < best) {
                best = cost;
                bi = i;
            }
        }
        if (bi >= 0) sel = bi;
    }

    @Override
    public void mousePressed(MouseEvent e) {
        requestFocusInWindow();
        Point p = toLogical(e);
        for (int i = 0; i < btns.size(); i++) {
            if (btns.get(i).area().contains(p)) {
                sel = i;
                activate();
                return;
            }
        }
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        Point p = toLogical(e);
        for (int i = 0; i < btns.size(); i++) {
            if (btns.get(i).area().contains(p)) {
                sel = i;
                return;
            }
        }
    }

    @Override public void mouseDragged(MouseEvent e) { }
    @Override public void mouseClicked(MouseEvent e) { }
    @Override public void mouseReleased(MouseEvent e) { }
    @Override public void mouseEntered(MouseEvent e) { }
    @Override public void mouseExited(MouseEvent e) { }

    /** Fare koordinatını 800x600'lük oyun alanı koordinatına çevirir (tam ekranda ölçek/ortalama var). */
    private Point toLogical(MouseEvent e) {
        return new Point((int) ((e.getX() - offX) / scale), (int) ((e.getY() - offY) / scale));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        scale = Math.min(getWidth() / (double) W, getHeight() / (double) H);
        offX = (getWidth() - W * scale) / 2;
        offY = (getHeight() - H * scale) / 2;
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, getWidth(), getHeight());
        g.translate(offX, offY);
        g.scale(scale, scale);
        g.setClip(0, 0, W, H);
        renderer.render(g, this);
        g.dispose();
    }

    // ---- duraklatma, çıkış, tam ekran ----
    void togglePause() {
        if (state != State.SAILING) return;
        paused = !paused;
        aimLeft = false;
        aimRight = false;
        sel = 0;
    }

    void askLeave() {
        confirm = 1;
        sel = 1; // varsayılan seçim "Hayır"
    }

    void askExit() {
        confirm = 2;
        sel = 1;
    }

    void confirmYes() {
        int c = confirm;
        confirm = 0;
        sel = 0;
        if (c == 1) leaveVoyage();
        else if (c == 2) exitGame();
    }

    /** Seferi yarıda bırakır: puan verilmez, ilerleme kaydedilip limana dönülür. */
    void leaveVoyage() {
        sinkT = 0;
        enemies.clear();
        balls.clear();
        aimLeft = false;
        aimRight = false;
        paused = false;
        player.save();
        go(State.HARBOR);
    }

    void exitGame() {
        player.save();
        System.exit(0);
    }

    /** Pencereyi büyütür / eski boyuta döndürür (başlık çubuğundaki ortadaki düğmeyle aynı işlem). */
    void toggleFullscreen() {
        if (frame == null) return;
        frame.setExtendedState(fullscreen ? JFrame.NORMAL : JFrame.MAXIMIZED_BOTH);
        requestFocusInWindow();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("Kelime Savar - Denizci Kaptan");
            KelimeSavar panel = new KelimeSavar();
            panel.frame = f;
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.addWindowListener(new WindowAdapter() { // pencere kapatılırken ilerleme kaydedilir
                @Override
                public void windowClosing(WindowEvent e) {
                    panel.player.save();
                }
            });
            f.add(panel);
            f.pack();
            f.setResizable(true); // başlık çubuğundaki ortadaki (büyüt) düğmesi çalışsın
            f.setMinimumSize(new Dimension(W / 2, H / 2));
            f.addWindowStateListener(ev -> panel.fullscreen = (ev.getNewState() & JFrame.MAXIMIZED_BOTH) == JFrame.MAXIMIZED_BOTH);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
            panel.requestFocusInWindow();
        });
    }
}