package guns;

import java.lang.reflect.*;
import java.util.Map;

/** 1-bosqich: B tugmasi bosilganda qurol o'q otadi. */
/** B bosib turilsa tekis qizil chiziq, qo'yib yuborilsa o'q to'g'ri uchadi. O'qlash avtomatik. */
public class GunsMod {
    private static final String P = "com.fsilva.marcelo.lostminer.";

    private static final String[] GUNS = {"pistol", "rifle", "shotgun"};
    private static final int[] SIZE = {12, 30, 6};
    private final int[] loaded = new int[3];   // qurol ichidagi o'qlar

    private boolean aiming;
    private final java.util.List<Object[]> shots = new java.util.ArrayList<>(); // {o'q, id, vaqt, x0, y0, qiyalik}
    private static final long RELOAD_MS = 1500;
    private final java.util.Map<String, Object[]> solids = new java.util.HashMap<>();
    private final java.util.Map<Object, float[]> places = new java.util.IdentityHashMap<>();
    private static final int[][] PALETTE = {{30, 30, 36}, {185, 190, 200}, {120, 125, 138}, {130, 82, 45}};
    private static final String[][] ART = {
        {"................",
         "................",
         "................",
         "................",
         "..aaaaaaaaaaa...",
         ".abbbbbbbbbbba..",
         ".accccccccccca..",
         ".accccccccccca..",
         "..aaaaccccccca..",
         "......aacaddda..",
         ".......acaddda..",
         "........aaddda..",
         ".........addda..",
         ".........addda..",
         "..........aaa...",
         "................"},
        {"................",
         "................",
         "................",
         "................",
         "......aaa.......",
         ".....accca......",
         ".aaaaaaaaaa.....",
         "acccbbbbbbbaaaa.",
         ".aaacccccccdddda",
         "...acccccccdddda",
         "...addaccaadddda",
         "....aaacca.aadda",
         "......acca..adda",
         "......acca...aa.",
         ".......aa.......",
         "................"},
        {"................",
         "................",
         "................",
         "................",
         "................",
         "................",
         ".aaaaaaaaaa.....",
         "abbbbbbbbbbaaaa.",
         ".aaaaaaacccdddda",
         "accccccccccdddda",
         ".aaddddaaaadddda",
         "..adddda...aadda",
         "...aaaa.....adda",
         ".............aa.",
         "................",
         "................"}};
    private boolean hello, bWas;
    private long shotgunTime, recoilTime;
    private final java.util.Map<Integer, Object> models = new java.util.HashMap<>();
    private Object modelWorld, shown;
    private boolean modelError, timerError;
    private boolean sitWas, manual;   // o'tirish tugmasi bilan o'qlash
    private Object timerWorld;
    private final Object[] frames = new Object[8];
    private float handScale = 1f;
    private final java.util.Map<Object, Float> hidden = new java.util.IdentityHashMap<>(); // obyekt -> asl o'lcham
    private final java.util.Map<Object, Object> removed = new java.util.IdentityHashMap<>(); // obyekt -> sahnasi
    private long lastError;
    private int reloading = -1;    // qaysi qurol o'qlanyapti
    private long reloadStart;
    private int sign = 1;   // chiziq yo'nalishi teskari chiqsa o'zi almashadi
    private int aimGun, aimId, aimDir;

    public void onPlayerTick(Object player, float dt) {
        try {
            Object r = Class.forName(P + "utils.ClassContainer").getField("renderer").get(null);
            if (r == null) return;
            if (!hello) { hello = true; report("Guns v39 ishga tushdi"); }
            keepStraight();
            Object gui = get(r, "gui1");
            int id = (Integer) call(gui, "getIdSelected", new Class<?>[0]);
            int g = gunIndex(id);
            boolean b = (Boolean) get(r, "bot1");

            if (aiming && g != aimGun) stopAim(player);      // qurol almashtirildi
            try {
                holdGun(r, player, g >= 0 ? id : -1);
            } catch (Throwable e) {
                if (!modelError) { modelError = true; report("Qurol modeli xato: " + e); }
            }
            if (reloading >= 0 && g != reloading) stopReload(player);
            if (g < 0) { showCounts(gui); return; }
            set(r, "picaretaOn", false);   // B bosilganda cho'kich qurol o'rnini egallamasin
            if (!aiming) set(player, "queratiraralgo", false); // kamoncha otishni o'chiradi
            // pastga strelkaning o'zi (-1), B shart emas
            boolean sit = ((Number) get(r, "setasVert")).intValue() == -1
                    && ((Number) get(r, "setasHoriz")).intValue() == 0;
            if (sit && !sitWas && loaded[g] < SIZE[g]) manual = true;
            sitWas = sit;
            if (loaded[g] == 0 || manual) autoReload(player, gui, g);
            showCounts(gui);

            bWas = b;
            if (b && !aiming) {
                if (loaded[g] == 0 || reloading >= 0) return;
                if (g == 2 && System.currentTimeMillis() - shotgunTime < 1000) return;                  // o'q yo'q: otmaydi
                aiming = true;
                aimGun = g;
                aimId = id;
                aimDir = ((Number) get(player, "qualdirecao")).intValue() > 0 ? 1 : -1;
            }
            if (!aiming) return;
            aimDir = ((Number) get(player, "qualdirecao")).intValue() > 0 ? 1 : -1;

            int ammo = modId(GUNS[g] + "_ammo");
            aim(r, player, ammo);
            if (!b) fire(player, g, ammo);
        } catch (Throwable e) {
            if (System.currentTimeMillis() - lastError > 4000) {
                lastError = System.currentTimeMillis();
                report("Guns xato: " + (e.getCause() != null ? e.getCause() : e));
            }
        }
    }

    /** O'yinning kamon chizig'ini sariq rangda chizadi. */
    private void aim(Object r, Object player, int ammo) throws Exception {
        float cx = ((Number) get(r, "fbW")).floatValue() / 2;
        float cy = ((Number) get(r, "fbH")).floatValue() / 2;
        set(player, "temfelcha", true);
        set(player, "id_flecha", ammo);
        drag(player, cx, cy);
        if (((Number) get(player, "lastdir_atirar_algo")).intValue() * aimDir < 0) {
            sign = -sign;          // teskari chiqdi: boshqa tomonga tortamiz
            drag(player, cx, cy);
        }
        Class<?> color = Class.forName("com.threed.jpct.RGBColor");
        Object red = color.getConstructor(int.class, int.class, int.class).newInstance(255, 0, 0);
        Object line = get(player, "line");
        Object[] points = (Object[]) get(player, "line_points");
        if (line != null && points != null && points.length > 0 && points[0] != null) {
            float y = (Float) get(points[0], "y");
            for (Object p : points) if (p != null) set(p, "y", y);
            call(line, "update", new Class<?>[]{points.getClass()}, (Object) points);
            call(line, "setColor", new Class<?>[]{color}, red);
            call(line, "setVisible", new Class<?>[]{boolean.class}, true);
        }
        Object[] ends = (Object[]) get(player, "finalline");
        if (ends != null) for (Object l : ends) if (l != null) call(l, "setVisible", new Class<?>[]{boolean.class}, false);
    }

    /** Qurolni zich (shaffof bo'lmagan) kvadratchalardan yasab, qahramon oldida ko'rsatadi. */
    private void holdGun(Object r, Object player, int id) throws Exception {
        Object body = get(player, "esse");
        Object handD = get(body, "in_game_item_d");
        if (id < 0) {                           // qurol qo'lda emas: oddiy holatga qaytarish
            if (shown != null) {
                for (Object o : (Object[]) shown) visible(o, false);
                shown = null;
                for (java.util.Map.Entry<Object, Float> e : hidden.entrySet()) scaleTo(e.getKey(), e.getValue());
                hidden.clear();
                putBack();
                // yashirilgan qo'l buyumlarining ko'rinishini ham qaytarish
                visible(get(body, "in_game_d"), true);
                visible(get(body, "in_game_e"), true);
                aiming = false;
                manual = false;
                set(player, "queratiraralgo", false);
            }
            return;
        }
        Object world = removed.containsKey(handD) ? removed.get(handD) : worldOf(r, handD);
        if (world == null) world = get(r, "world");
        if (world != modelWorld) { solids.clear(); places.clear(); modelWorld = world; shown = null; }

        int gun = gunIndex(id);
        int side = ((Number) get(player, "qualdirecao")).intValue() > 0 ? 1 : -1;
        float half = half(player);
        String name = gun + "/" + side;
        Object[] parts = solids.get(name);
        if (parts == null) {
            parts = solidGun(world, ART[gun], side, half * 0.9f / 16f);
            solids.put(name, parts);
        }
        if (shown != null && shown != parts) for (Object o : (Object[]) shown) visible(o, false);
        shown = parts;

        // qo'ldagi asl buyumni yashirish
        for (String n : new String[]{"in_game_item_d", "in_game_item_e", "in_game_d", "in_game_e", "arco", "flecha_arco"}) {
            Object o = get(body, n);
            if (o == null) continue;
            if (!hidden.containsKey(o)) {
                float size = (Float) o.getClass().getMethod("getScale").invoke(o);
                hidden.put(o, size > 0.01f ? size : 1f);
            }
            scaleTo(o, 0.0001f);
            visible(o, false);
            takeOut(r, o);
        }

        float kick = Math.max(0f, 1f - (System.currentTimeMillis() - recoilTime) / 160f);
        Object pos = get(player, "posJPCT");
        float x = (Float) get(pos, "x") + side * half * (0.6f - 0.25f * kick);
        float y = (Float) get(pos, "y");
        float z = front(world, (Float) get(pos, "z"), half * 1.8f);   // blok old yuzasidan biroz oldinda
        Class<?> object3d = Class.forName("com.threed.jpct.Object3D");
        for (Object o : parts) {
            float[] at = places.get(o);
            object3d.getMethod("translate", float.class, float.class, float.class)
                    .invoke(o, x - at[0], y - at[1], z - at[2]);
            at[0] = x; at[1] = y; at[2] = z;
            visible(o, true);
        }
    }

    /** Har bir rang uchun bitta shakl: rasmning har bir nuqtasi = kichik kvadrat. */
    private Object[] solidGun(Object world, String[] art, int side, float px) throws Exception {
        Class<?> object3d = Class.forName("com.threed.jpct.Object3D");
        Class<?> color = Class.forName("com.threed.jpct.RGBColor");
        Class<?> texture = Class.forName("com.threed.jpct.Texture");
        Class<?> manager = Class.forName("com.threed.jpct.TextureManager");
        Object textures = manager.getMethod("getInstance").invoke(null);
        Object white = color.getConstructor(int.class, int.class, int.class).newInstance(255, 255, 255);
        java.util.List<Object> parts = new java.util.ArrayList<>();
        for (int c = 0; c < PALETTE.length; c++) {
            java.util.List<float[]> cells = new java.util.ArrayList<>();
            for (int row = 0; row < 16; row++)
                for (int col = 0; col < 16; col++)
                    if (art[row].charAt(col) == 'a' + c) {
                        float left = (side > 0 ? 15 - col : col) - 8;   // rasm uchi chapga qaragan
                        cells.add(new float[]{left * px, (row - 8) * px});
                    }
            if (cells.isEmpty()) continue;
            float[] xyz = new float[cells.size() * 12];
            float[] uv = new float[cells.size() * 8];
            int[] index = new int[cells.size() * 6];
            java.util.Arrays.fill(uv, 0.5f);
            for (int i = 0; i < cells.size(); i++) {
                float x0 = cells.get(i)[0], y0 = cells.get(i)[1];
                float[] quad = {x0, y0, 0, x0 + px, y0, 0, x0, y0 + px, 0, x0 + px, y0 + px, 0};
                System.arraycopy(quad, 0, xyz, i * 12, 12);
                int v = i * 4;
                int[] tri = {v, v + 1, v + 2, v + 2, v + 1, v + 3};
                System.arraycopy(tri, 0, index, i * 6, 6);
            }
            String key = "guns_c" + c;
            if (!(Boolean) manager.getMethod("containsTexture", String.class).invoke(textures, key)) {
                Object rgb = color.getConstructor(int.class, int.class, int.class)
                        .newInstance(PALETTE[c][0], PALETTE[c][1], PALETTE[c][2]);
                manager.getMethod("addTexture", String.class, texture).invoke(textures, key,
                        texture.getConstructor(int.class, int.class, color).newInstance(16, 16, rgb));
            }
            int tex = (Integer) manager.getMethod("getTextureID", String.class).invoke(textures, key);
            Object o = object3d.getConstructor(float[].class, float[].class, int[].class, int.class)
                    .newInstance(xyz, uv, index, tex);
            object3d.getMethod("setCulling", boolean.class).invoke(o, false);
            object3d.getMethod("setAdditionalColor", color).invoke(o, white);
            object3d.getMethod("build").invoke(o);
            world.getClass().getMethod("addObject", object3d).invoke(world, o);
            places.put(o, new float[3]);
            parts.add(o);
        }
        return parts.toArray();
    }

    /** Kamera tomonga surilgan chuqurlik: qurol tananing oldida chiziladi. */
    private static float front(Object world, float z, float half) throws Exception {
        Object camera = world.getClass().getMethod("getCamera").invoke(world);
        Object at = camera.getClass().getMethod("getPosition").invoke(camera);
        return z + Math.signum((Float) get(at, "z") - z) * half * 0.9f;
    }

    private static Object worldOf(Object r, Object object) throws Exception {
        Class<?> world = Class.forName("com.threed.jpct.World");
        Class<?> object3d = Class.forName("com.threed.jpct.Object3D");
        for (Field f : r.getClass().getDeclaredFields()) {
            if (f.getType() != world) continue;
            f.setAccessible(true);
            Object w = f.get(r);
            if (w != null && (Boolean) world.getMethod("containsObject", object3d).invoke(w, object)) return w;
        }
        return null;
    }

    private void takeOut(Object r, Object object) throws Exception {
        Object w = worldOf(r, object);
        if (w == null) return;
        w.getClass().getMethod("removeObject", Class.forName("com.threed.jpct.Object3D")).invoke(w, object);
        removed.put(object, w);
    }

    private void putBack() throws Exception {
        Class<?> object3d = Class.forName("com.threed.jpct.Object3D");
        for (java.util.Map.Entry<Object, Object> e : removed.entrySet()) {
            e.getValue().getClass().getMethod("addObject", object3d).invoke(e.getValue(), e.getKey());
        }
        removed.clear();
    }

    private static void scaleTo(Object object, float scale) throws Exception {
        if (object != null) object.getClass().getMethod("setScale", float.class).invoke(object, scale);
    }

    private static void visible(Object object, boolean on) throws Exception {
        if (object != null) object.getClass().getMethod("setVisibility", boolean.class).invoke(object, on);
    }

    private static float half(Object player) throws Exception {
        Object pool = Class.forName(P + "itens.PoolObjs", false, player.getClass().getClassLoader())
                .getMethod("getInstance").invoke(null);
        return ((Number) get(pool, "tileswhp2")).floatValue();
    }

    /** 1.5 soniya halqa aylanadi, keyin o'qlanadi. */
    private void autoReload(Object player, Object gui, int g) throws Exception {
        if (!hasAmmo(gui, g)) { if (reloading >= 0) stopReload(player); return; }
        long now = System.currentTimeMillis();
        if (reloading != g) { reloading = g; reloadStart = now; }
        float done = (now - reloadStart) / (float) RELOAD_MS;
        if (done >= 1) {
            reload(gui, g);
            stopReload(player);
        } else {
            try {
                circle(player, done);
            } catch (Throwable e) {
                if (!timerError) { timerError = true; report("Taymer xato: " + e); }
            }
        }
    }

    private boolean hasAmmo(Object gui, int g) throws Exception {
        int ammo = modId(GUNS[g] + "_ammo");
        int[] items = (int[]) get(gui, "item_box");
        boolean[] has = (boolean[]) get(gui, "has_item_box");
        boolean[] block = (boolean[]) get(gui, "is_block_box");
        for (int i = 0; i < items.length; i++) if (has[i] && !block[i] && items[i] == ammo) return true;
        Object bag = bag();
        if (bag != null) {
            int[] page = (int[]) get(bag, "pagina");
            int[] count = (int[]) get(bag, "quantidade");
            for (int i = 0; i < page.length; i++) if (page[i] == ammo && count[i] > 0) return true;
        }
        return false;
    }

    private Object bag() throws Exception {
        Object r = Class.forName(P + "utils.ClassContainer").getField("renderer").get(null);
        Object gui2 = get(r, "gui2");
        return gui2 == null ? null : get(gui2, "invent");
    }

    /** Bosh ustida PNG kadrlardan iborat taymer (timer_0 ... timer_7). */
    private void circle(Object player, float done) throws Exception {
        Object r = Class.forName(P + "utils.ClassContainer").getField("renderer").get(null);
        Object world = modelWorld != null ? modelWorld : get(r, "world");
        Class<?> object3d = Class.forName("com.threed.jpct.Object3D");
        if (timerWorld != world) { java.util.Arrays.fill(frames, null); timerWorld = world; }

        int k = Math.max(0, Math.min(7, (int) (done * 8)));
        if (frames[k] == null) {
            frames[k] = ring(1f - k / 8f, half(player) * 0.5f);
            world.getClass().getMethod("addObject", object3d).invoke(world, frames[k]);
        }
        for (int i = 0; i < 8; i++) if (frames[i] != null) visible(frames[i], i == k);

        float half = half(player);
        Object pos = get(player, "posJPCT");
        Object model = frames[k];
        object3d.getMethod("clearRotation").invoke(model);
        Object c = object3d.getMethod("getTransformedCenter").invoke(model);
        object3d.getMethod("translate", float.class, float.class, float.class).invoke(model,
                (Float) get(pos, "x") - (Float) get(c, "x"),
                (Float) get(pos, "y") - half * 2.2f - (Float) get(c, "y"),
                front(world, (Float) get(pos, "z"), half) - (Float) get(c, "z"));
    }

    /** To'q sariq halqaning bir qismi (part: 1 = to'liq), uchburchaklardan yasaladi. */
    private static Object ring(float part, float radius) throws Exception {
        Class<?> color = Class.forName("com.threed.jpct.RGBColor");
        Object orange = color.getConstructor(int.class, int.class, int.class).newInstance(255, 140, 0);
        Class<?> manager = Class.forName("com.threed.jpct.TextureManager");
        Object textures = manager.getMethod("getInstance").invoke(null);
        if (!(Boolean) manager.getMethod("containsTexture", String.class).invoke(textures, "guns_orange")) {
            Class<?> texture = Class.forName("com.threed.jpct.Texture");
            manager.getMethod("addTexture", String.class, texture).invoke(textures, "guns_orange",
                    texture.getConstructor(int.class, int.class, color).newInstance(16, 16, orange));
        }
        int id = (Integer) manager.getMethod("getTextureID", String.class).invoke(textures, "guns_orange");

        int steps = Math.max(1, Math.round(32 * part));
        float[] xyz = new float[(steps + 1) * 6];
        float[] uv = new float[(steps + 1) * 4];
        int[] index = new int[steps * 6];
        for (int i = 0; i <= steps; i++) {
            double a = -Math.PI / 2 + 2 * Math.PI * (1 - part + part * i / steps);
            for (int edge = 0; edge < 2; edge++) {
                float rad = edge == 0 ? radius : radius * 0.55f;
                xyz[i * 6 + edge * 3] = (float) Math.cos(a) * rad;
                xyz[i * 6 + edge * 3 + 1] = (float) Math.sin(a) * rad;
                uv[i * 4 + edge * 2] = 0.5f;
                uv[i * 4 + edge * 2 + 1] = 0.5f;
            }
        }
        for (int i = 0; i < steps; i++) {
            int v = i * 2;
            int[] quad = {v, v + 1, v + 2, v + 2, v + 1, v + 3};
            System.arraycopy(quad, 0, index, i * 6, 6);
        }
        Class<?> object3d = Class.forName("com.threed.jpct.Object3D");
        Object o = object3d.getConstructor(float[].class, float[].class, int[].class, int.class)
                .newInstance(xyz, uv, index, id);
        object3d.getMethod("setCulling", boolean.class).invoke(o, false);
        object3d.getMethod("setAdditionalColor", color).invoke(o, orange);   // tunda ham ko'rinsin
        object3d.getMethod("build").invoke(o);
        return o;
    }

    private void stopReload(Object player) throws Exception {
        reloading = -1;
        manual = false;
        for (Object f : frames) if (f != null) visible(f, false);
    }

    /** Har kadrda o'qni to'g'ri chiziqqa qaytaradi (pastga tushmaydi). */
    private void keepStraight() throws Exception {
        for (java.util.Iterator<Object[]> it = shots.iterator(); it.hasNext();) {
            Object[] s = it.next();
            Object shot = s[0];
            if (System.currentTimeMillis() - (Long) s[2] > 1500 || !get(shot, "id").equals(s[1])) {
                it.remove();
                continue;
            }
            float x = (Float) get(shot, "posx");
            float y = (Float) get(shot, "posy");
            float target = (Float) s[4] + Math.abs(x - (Float) s[3]) * (Float) s[5];
            Object obj = get(shot, "obj");
            if (obj != null) obj.getClass().getMethod("translate", float.class, float.class, float.class)
                    .invoke(obj, 0f, target - y, 0f);
            set(shot, "posy", target);
            set(shot, "nv0y", 0f);
        }
    }

    private void drag(Object player, float cx, float cy) throws Exception {
        call(player, "querAtirarAlgo",
                new Class<?>[]{int.class, boolean.class, float.class, float.class, float.class, float.class},
                aimId, false, cx, cy, cx - aimDir * sign * cx / 2, cy);
        set(player, "queratiraralgo", false); // qahramon qurolni ushlab yuraveradi
    }

    private void fire(Object player, int g, int ammo) throws Exception {
        Class<?> pool = Class.forName(P + "itens.PoolObjs", false, player.getClass().getClassLoader());
        Object objs = pool.getMethod("getInstance").invoke(null);
        Class<?> mp = null;
        for (java.lang.reflect.Method m : pool.getDeclaredMethods()) {
            if (!m.getName().equals("startAlgo") || m.getParameterTypes().length != 12) continue;
            m.setAccessible(true);
            float[] spread = g == 2 ? new float[]{-0.075f, -0.025f, 0.025f, 0.075f} : new float[]{0f};
            for (float slope : spread) {
                Object shot = m.invoke(objs, ammo, false,
                        get(player, "start_arremessox"), get(player, "start_arremessoy"),
                        aimDir,
                        get(player, "forca_arremessox"), 0f,
                        false, false, 0, myId(player), -1);
                if (shot == null) continue;
                for (java.util.Iterator<Object[]> it = shots.iterator(); it.hasNext();)
                    if (it.next()[0] == shot) it.remove();
                set(shot, "nv0y", 0f);
                shots.add(new Object[]{shot, ammo, System.currentTimeMillis(),
                        get(shot, "posx"), get(shot, "posy"), slope});
            }
            loaded[g]--;
            recoilTime = System.currentTimeMillis();
            if (g == 2) shotgunTime = System.currentTimeMillis();
            stopAim(player);
            return;
        }
        throw new NoSuchMethodException("startAlgo");
    }

    private static int myId(Object player) throws Exception {
        for (String n : new String[]{"multiplayer.MultiPlayer"}) {
            try {
                Field f = Class.forName(P + n, false, player.getClass().getClassLoader()).getDeclaredField("MYID");
                f.setAccessible(true);
                return f.getInt(null);
            } catch (ClassNotFoundException ignored) { }
        }
        return 0;
    }

    private void stopAim(Object player) throws Exception {
        aiming = false;
        set(player, "queratiraralgo", false);
        Class<?>[] bool = {boolean.class};
        Object line = get(player, "line");
        if (line != null) call(line, "setVisible", bool, false);
        Object[] ends = (Object[]) get(player, "finalline");
        if (ends != null) for (Object l : ends) if (l != null) call(l, "setVisible", bool, false);
    }

    /** Faqat mos o'qni hotbardan qurolga o'tkazadi. */
    private void reload(Object gui, int g) throws Exception {
        int ammo = modId(GUNS[g] + "_ammo");
        int[] items = (int[]) get(gui, "item_box");
        int[] quant = (int[]) get(gui, "quant_box");
        boolean[] has = (boolean[]) get(gui, "has_item_box");
        boolean[] block = (boolean[]) get(gui, "is_block_box");
        for (int i = 0; i < items.length && loaded[g] < SIZE[g]; i++) {
            if (!has[i] || block[i] || items[i] != ammo) continue;
            int n = Math.min(SIZE[g] - loaded[g], quant[i]);
            loaded[g] += n;
            quant[i] -= n;
            if (quant[i] <= 0) clearSlot(gui, i);
        }
        Object bag = bag();
        if (bag == null) return;
        int[] page = (int[]) get(bag, "pagina");
        int[] count = (int[]) get(bag, "quantidade");
        for (int i = 0; i < page.length && loaded[g] < SIZE[g]; i++) {
            if (page[i] != ammo) continue;
            int n = Math.min(SIZE[g] - loaded[g], count[i]);
            for (int k = 0; k < n; k++) {
                call(bag, "subtractItem", new Class<?>[]{int.class, int.class}, i, 1);
                loaded[g]++;
            }
        }
    }

    /** Hotbardagi qurol rasmi yoniga "7/12" yozadi. */
    private void showCounts(Object gui) throws Exception {
        int[] items = (int[]) get(gui, "item_box");
        int[] quant = (int[]) get(gui, "quant_box");
        int[] old = (int[]) get(gui, "quant_ant");
        boolean[] has = (boolean[]) get(gui, "has_item_box");
        boolean[] block = (boolean[]) get(gui, "is_block_box");
        String[] text = (String[]) get(gui, "quant");
        for (int i = 0; i < text.length && i < items.length; i++) {
            int g = has[i] && !block[i] ? gunIndex(items[i]) : -1;
            if (g >= 0) {
                text[i] = SIZE[g] + "/" + loaded[g];
                old[i] = quant[i];
            } else if (text[i] != null && text[i].indexOf('/') >= 0) {
                old[i] = -1;   // qurol ko'chirildi: o'yin sonni qayta yozsin
            }
        }
    }

    /** Faqat shu katakni bo'shatadi, boshqa kataklarga tegmaydi. */
    private static void clearSlot(Object gui, int slot) throws Exception {
        ((boolean[]) get(gui, "has_item_box"))[slot] = false;
        ((int[]) get(gui, "item_box"))[slot] = 0;
        ((int[]) get(gui, "quant_box"))[slot] = 0;
        String[] text = (String[]) get(gui, "quant");
        if (slot < text.length) text[slot] = "";
    }

    private static Map<?, ?> things() throws Exception {
        Field f = Class.forName(P + "mods.ModLoader").getDeclaredField("items");
        f.setAccessible(true);
        return (Map<?, ?>) f.get(null);
    }

    private static int modId(String key) throws Exception {
        for (Map.Entry<?, ?> e : things().entrySet()) {
            Object t = e.getValue();
            if ("guns".equals(get(t, "mod")) && key.equals(get(t, "key"))) return (Integer) e.getKey();
        }
        throw new IllegalStateException(key);
    }

    private static int gunIndex(int id) throws Exception {
        Object t = things().get(id);
        if (t == null || !"guns".equals(get(t, "mod"))) return -1;
        for (int i = 0; i < GUNS.length; i++) if (GUNS[i].equals(get(t, "key"))) return i;
        return -1;
    }

    private static void set(Object o, String name, Object value) throws Exception {
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                f.set(o, value);
                return;
            } catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(name);
    }

    private static Object get(Object o, String name) throws Exception {
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(name);
    }

    private static Object call(Object o, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = o.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(o, args);
    }

    private static void report(String msg) {
        try {
            Object r = Class.forName(P + "utils.ClassContainer").getField("renderer").get(null);
            call(r, "showToast", new Class<?>[]{String.class}, msg);
        } catch (Throwable ignored) { }
    }
}
