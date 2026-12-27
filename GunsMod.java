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
    private boolean hello, bWas;
    private long lastError;
    private int reloading = -1;    // qaysi qurol o'qlanyapti
    private long reloadStart;
    private int sign = 1;   // chiziq yo'nalishi teskari chiqsa o'zi almashadi
    private int aimGun, aimId, aimDir;

    public void onPlayerTick(Object player, float dt) {
        try {
            Object r = Class.forName(P + "utils.ClassContainer").getField("renderer").get(null);
            if (r == null) return;
            if (!hello) { hello = true; report("Guns v11 ishga tushdi"); }
            keepStraight();
            Object gui = get(r, "gui1");
            int id = (Integer) call(gui, "getIdSelected", new Class<?>[0]);
            int g = gunIndex(id);
            boolean b = (Boolean) get(r, "bot1");

            if (aiming && g != aimGun) stopAim(player);      // qurol almashtirildi
            if (reloading >= 0 && g != reloading) stopReload(player);
            if (g < 0) { showCounts(gui); return; }
            set(r, "picaretaOn", false);   // B bosilganda cho'kich qurol o'rnini egallamasin
            if (!aiming) set(player, "queratiraralgo", false); // kamoncha otishni o'chiradi
            if (loaded[g] == 0) autoReload(player, gui, g);
            showCounts(gui);

            if (b && !bWas && loaded[g] == 0 && !hasAmmo(gui, g)) report("O'q yo'q: " + GUNS[g] + " o'qi kerak");
            bWas = b;
            if (b && !aiming) {
                if (loaded[g] == 0) return;                  // o'q yo'q: otmaydi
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
            circle(player, done);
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

    /** Qahramon yonida kichik doira (o'yinning nishon chizig'i bilan chiziladi). */
    private void circle(Object player, float done) throws Exception {
        Object line = get(player, "line");
        Object[] points = (Object[]) get(player, "line_points");
        Object pos = get(player, "posJPCT");
        if (line == null || points == null || points.length < 3 || pos == null) return;
        Object pool = Class.forName(P + "itens.PoolObjs", false, player.getClass().getClassLoader())
                .getMethod("getInstance").invoke(null);
        float half = ((Number) get(pool, "tileswhp2")).floatValue();
        float x = (Float) get(pos, "x") + half * 2f;
        float y = (Float) get(pos, "y") - half;
        float z = (Float) get(pos, "z") - half;
        for (int i = 0; i < points.length; i++) {
            if (points[i] == null) return;
            double a = done * 4 * Math.PI + 1.5 * Math.PI * i / (points.length - 1);   // aylanadi
            set(points[i], "x", x + (float) Math.cos(a) * half * 0.7f);
            set(points[i], "y", y + (float) Math.sin(a) * half * 0.7f);
            set(points[i], "z", z);
        }
        call(line, "update", new Class<?>[]{points.getClass()}, (Object) points);
        Class<?> color = Class.forName("com.threed.jpct.RGBColor");
        call(line, "setColor", new Class<?>[]{color},
                color.getConstructor(int.class, int.class, int.class).newInstance(255, 255, 255));
        call(line, "setVisible", new Class<?>[]{boolean.class}, true);
    }

    private void stopReload(Object player) throws Exception {
        reloading = -1;
        Object line = get(player, "line");
        if (line != null) call(line, "setVisible", new Class<?>[]{boolean.class}, false);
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

    private static void clearSlot(Object gui, int slot) throws Exception {
        for (Method m : gui.getClass().getDeclaredMethods()) {
            if (!m.getName().equals("setItem") || m.getParameterTypes().length != 7) continue;
            m.setAccessible(true);
            m.invoke(gui, slot, false, 0, false, 0, -1, null);
            ((int[]) get(gui, "item_box"))[slot] = 0;
            ((int[]) get(gui, "quant_box"))[slot] = 0;
            ((boolean[]) get(gui, "has_item_box"))[slot] = false;
            String[] text = (String[]) get(gui, "quant");
            if (slot < text.length) text[slot] = "";
            return;
        }
        throw new NoSuchMethodException("setItem");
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
