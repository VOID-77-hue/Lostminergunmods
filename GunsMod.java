package guns;

import java.lang.reflect.*;
import java.util.Map;

/** 1-bosqich: B tugmasi bosilganda qurol o'q otadi. */
/** B bosib turilsa tekis qizil chiziq, qo'yib yuborilsa o'q to'g'ri uchadi. O'qlash avtomatik. */
public class GunsMod {
    private static final String P = "com.fsilva.marcelo.lostminer.";
    private static final int FLIP = 1;   // chiziq teskari tomonga chiqsa: -1

    private static final String[] GUNS = {"pistol", "rifle", "shotgun"};
    private static final int[] SIZE = {12, 30, 6};
    private final int[] loaded = new int[3];   // qurol ichidagi o'qlar

    private boolean aiming, broken;
    private final java.util.List<Object[]> shots = new java.util.ArrayList<>(); // {o'q, id, vaqt}
    private Object label, activity;
    private String labelText = "";
    private long labelTime;
    private int aimGun, aimId, aimDir;

    public void onPlayerTick(Object player, float dt) {
        if (broken) return;
        try {
            Object r = Class.forName(P + "utils.ClassContainer").getField("renderer").get(null);
            if (r == null) return;
            keepStraight();
            Object gui = get(r, "gui1");
            int id = (Integer) call(gui, "getIdSelected", new Class<?>[0]);
            int g = gunIndex(id);
            boolean b = (Boolean) get(r, "bot1");

            if (aiming && g != aimGun) stopAim(player);      // qurol almashtirildi
            if (g < 0) { showAmmo(null); return; }
            if (!aiming) set(player, "queratiraralgo", false); // kamoncha otishni o'chiradi
            if (loaded[g] == 0) reload(gui, g);          // avtomatik o'qlash
            showAmmo(GUNS[g].toUpperCase(java.util.Locale.ROOT) + "  " + loaded[g] + "/" + SIZE[g]);

            if (b && !aiming) {
                if (loaded[g] == 0) return;                  // o'q yo'q: otmaydi
                aiming = true;
                aimGun = g;
                aimId = id;
                aimDir = ((Number) get(player, "qualdirecao")).intValue() > 0 ? 1 : -1;
            }
            if (!aiming) return;

            int ammo = modId(GUNS[g] + "_ammo");
            aim(r, player, ammo);
            if (!b) fire(player, g, ammo);
        } catch (Throwable e) {
            broken = true;
            report("Guns xato: " + (e.getCause() != null ? e.getCause() : e));
        }
    }

    /** O'yinning kamon chizig'ini sariq rangda chizadi. */
    private void aim(Object r, Object player, int ammo) throws Exception {
        float cx = ((Number) get(r, "fbW")).floatValue() / 2;
        float cy = ((Number) get(r, "fbH")).floatValue() / 2;
        set(player, "temfelcha", true);
        set(player, "id_flecha", ammo);
        call(player, "querAtirarAlgo",
                new Class<?>[]{int.class, boolean.class, float.class, float.class, float.class, float.class},
                aimId, false, cx, cy, cx - aimDir * FLIP * cx / 2, cy);
        Class<?> color = Class.forName("com.threed.jpct.RGBColor");
        Object red = color.getConstructor(int.class, int.class, int.class).newInstance(255, 0, 0);
        Object line = get(player, "line");
        Object[] points = (Object[]) get(player, "line_points");
        if (line != null && points != null && points.length > 0 && points[0] != null) {
            float y = (Float) get(points[0], "y");
            for (Object p : points) if (p != null) set(p, "y", y);
            call(line, "update", new Class<?>[]{points.getClass()}, (Object) points);
            call(line, "setColor", new Class<?>[]{color}, red);
        }
        Object[] ends = (Object[]) get(player, "finalline");
        if (ends != null) for (Object l : ends) if (l != null) call(l, "setVisible", new Class<?>[]{boolean.class}, false);
    }

    /** Har kadrda o'qlarimizning tushish tezligini nolga qaytaradi. */
    private void keepStraight() throws Exception {
        for (java.util.Iterator<Object[]> it = shots.iterator(); it.hasNext();) {
            Object[] s = it.next();
            if (System.currentTimeMillis() - (Long) s[2] > 1500 || !get(s[0], "id").equals(s[1])) it.remove();
            else set(s[0], "nv0y", 0f);
        }
    }

    private void fire(Object player, int g, int ammo) throws Exception {
        Class<?> pool = Class.forName(P + "itens.PoolObjs", false, player.getClass().getClassLoader());
        Object objs = pool.getMethod("getInstance").invoke(null);
        Class<?> mp = null;
        for (java.lang.reflect.Method m : pool.getDeclaredMethods()) {
            if (!m.getName().equals("startAlgo") || m.getParameterTypes().length != 12) continue;
            m.setAccessible(true);
            Object shot = m.invoke(objs, ammo, false,
                    get(player, "start_arremessox"), get(player, "start_arremessoy"),
                    get(player, "qualdirecao"),
                    get(player, "forca_arremessox"), 0f,
                    false, false, 0, myId(player), -1);
            if (shot != null) {
                set(shot, "nv0y", 0f);
                shots.add(new Object[]{shot, ammo, System.currentTimeMillis()});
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
        Object body = get(player, "esse");
        if (body != null) call(body, "setArcoInvisible", new Class<?>[0]);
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
            if (quant[i] <= 0) has[i] = false;
        }
    }

    /** Qurol nomi va o'q sonini hotbar ustida ko'rsatadi (null: yashirish). */
    private void showAmmo(String text) {
        final String t = text == null ? "" : text;
        long now = System.currentTimeMillis();
        if (t.equals(labelText) && now - labelTime < 300) return;
        labelText = t;
        labelTime = now;
        try {
            if (activity == null) activity = findActivity();
            if (activity == null) return;
            Runnable ui = new Runnable() {
                public void run() { draw(t); }
            };
            activity.getClass().getMethod("runOnUiThread", Runnable.class).invoke(activity, ui);
        } catch (Throwable ignored) { }
    }

    private void draw(String text) {
        try {
            final Class<?> view = Class.forName("android.view.View");
            if (label == null) {
                Class<?> context = Class.forName("android.content.Context");
                Class<?> tv = Class.forName("android.widget.TextView");
                label = tv.getConstructor(context).newInstance(activity);
                tv.getMethod("setTextColor", int.class).invoke(label, 0xFFFFFFFF);
                tv.getMethod("setTextSize", float.class).invoke(label, 18f);
                tv.getMethod("setShadowLayer", float.class, float.class, float.class, int.class)
                        .invoke(label, 4f, 2f, 2f, 0xFF000000);
                Class<?> lp = Class.forName("android.widget.FrameLayout$LayoutParams");
                Object params = lp.getConstructor(int.class, int.class, int.class).newInstance(-2, -2, 0x51);
                Object res = context.getMethod("getResources").invoke(activity);
                Object metrics = res.getClass().getMethod("getDisplayMetrics").invoke(res);
                int height = metrics.getClass().getField("heightPixels").getInt(metrics);
                lp.getField("bottomMargin").setInt(params, height / 5);
                activity.getClass().getMethod("addContentView", view,
                        Class.forName("android.view.ViewGroup$LayoutParams")).invoke(activity, label, params);
            }
            label.getClass().getMethod("setText", CharSequence.class).invoke(label, text);
            view.getMethod("setVisibility", int.class).invoke(label, text.length() == 0 ? 8 : 0);
            // o'yindan chiqilsa yozuv qolib ketmasin
            final Object current = label;
            final long stamp = labelTime;
            view.getMethod("postDelayed", Runnable.class, long.class).invoke(label, new Runnable() {
                public void run() {
                    if (labelTime != stamp) return;
                    try { view.getMethod("setVisibility", int.class).invoke(current, 8); }
                    catch (Throwable ignored) { }
                }
            }, 1000L);
        } catch (Throwable ignored) { }
    }

    private Object findActivity() throws Exception {
        Class<?> wanted = Class.forName("android.app.Activity");
        Class<?> texts = Class.forName(P + "droidstuff.Textos");
        for (String n : new String[]{"originalcontext", "context"}) {
            Field f = texts.getDeclaredField(n);
            f.setAccessible(true);
            Object c = f.get(null);
            if (wanted.isInstance(c)) return c;
        }
        return null;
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
