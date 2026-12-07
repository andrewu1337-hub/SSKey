package app.sskey.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;

import app.sskey.BuildConfig;
import app.sskey.Prefs;
import app.sskey.core.Crypto;
import app.sskey.core.Session;
import app.sskey.core.Vault;
import app.sskey.core.VaultStore;

/** Только для отладочной сборки: демо-данные и переходы для снимков экрана на эмуляторе. В релизе вырезается. */
final class Demo {
    private Demo() {}

    static final String MASTER = "demo-master-2026!";
    static final String PIN = "1234";

    static boolean wants(Intent i) {
        return BuildConfig.DEBUG && i != null && i.hasExtra("demo");
    }

    /** Создать демо-хранилище и открыть главный экран. */
    static boolean handle(Activity a, Intent i) {
        if (!wants(i)) return false;
        try {
            if (!VaultStore.exists(a)) {
                Vault v = Vault.createDefault();
                byte[] dek = VaultStore.create(a, MASTER.toCharArray(), v.toJson());
                Session.open(a, dek);
                VaultStore.setPin(a, Session.keyCopy(), PIN.toCharArray());
                seed(a, Session.vault());
                Session.save(a);
                Thread.sleep(600);
            } else if (!Session.unlocked()) {
                unlock(a);
            }
        } catch (Exception e) {
            android.util.Log.e("SSKey", "demo", e);
        }
        a.startActivity(new Intent(a, MainActivity.class).putExtras(i).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK));
        a.finish();
        return true;
    }

    static void unlock(Activity a) {
        try {
            byte[] dek = VaultStore.unlockMaster(a, MASTER.toCharArray());
            Session.open(a, dek);
        } catch (Exception e) {
            android.util.Log.e("SSKey", "demo unlock", e);
        }
    }

    static void route(MainActivity a, String r) {
        if (!BuildConfig.DEBUG || r == null) return;
        Vault v = Session.vault();
        if (v == null) return;
        if (r.equals("drawer")) a.openDrawer();
        else if (r.equals("settings")) a.go(SettingsActivity.class);
        else if (r.equals("search")) a.go(SearchActivity.class);
        else if (r.equals("lock")) Session.lock(a);
        else if (r.equals("newcat")) a.editCategory(null);
        else if (r.equals("widget")) {
            android.widget.FrameLayout wall = new android.widget.FrameLayout(a);
            wall.setBackground(new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{0xFF2B3A2E, 0xFF7A5A3A}));
            wall.setPadding(Ui.dp(16), Ui.dp(40), Ui.dp(16), Ui.dp(40));
            android.view.View w = app.sskey.sys.QuickWidget.preview(a).apply(a, wall);
            wall.addView(w, new android.widget.FrameLayout.LayoutParams(Ui.MATCH, Ui.dp(84)));
            Ui.clip(wall, 20);
            Sheet.show(a, "Виджет на рабочем столе", wall);
        }
        else if (r.equals("style") || r.equals("unstyle")) {
            boolean on = r.equals("style");
            Prefs.accent(a, on ? 0xFFFF7A1A : 0);
            Prefs.tileAlpha(a, on ? 35 : 0);
            Prefs.gridCols(a, on ? 3 : 2);
            SettingsActivity.themeVersion++;
            a.recreate();
        } else if (r.equals("light") || r.equals("dark")) {
            Prefs.theme(a, r);
            SettingsActivity.themeVersion++;
            a.recreate();
        } else if (r.startsWith("cat:")) {
            Vault.Category c = v.catByKind(r.substring(4));
            if (c == null) c = v.cat(r.substring(4));
            if (c != null) a.go(CategoryActivity.class, "cat", c.id);
        } else if (r.startsWith("item:")) {
            Vault.Item it = v.item(r.substring(5));
            if (it != null) ItemActivity.open(a, it);
        } else if (r.startsWith("edit:")) {
            Vault.Item it = v.item(r.substring(5));
            if (it != null) a.startActivity(new Intent(a, ItemActivity.class).putExtra("item", it.id).putExtra("edit", true));
        } else if (r.startsWith("doc:")) {
            Vault.Item it = v.item(r.substring(4));
            if (it != null && it.first(Vault.B_DOC) != null) DocViewerActivity.open(a, it, it.first(Vault.B_DOC));
        }
    }

    // ---------- демо-данные ----------

    static void seed(Context c, Vault v) throws Exception {
        long t = System.currentTimeMillis() - 86400_000L * 3;

        Vault.Item fiat = item(v, "auto", "demo_fiat", Vault.I_VEHICLE, "Fiat Ducato", t++);
        fiat.set("vtype", "camper");
        fiat.set("year", "2015");
        fiat.set("plate", "V-123-AB");
        fiat.set("cc", "NL");
        fiat.fav = true;
        fiat.blocks.add(note("Страховка до 01.06.2027\nТО каждые 30 000 км, следующее — на 182 000"));
        Vault.Block div = new Vault.Block(Vault.B_DIVIDER);
        div.text = "Документы";
        fiat.blocks.add(div);
        Vault.Block tech = new Vault.Block(Vault.B_DOC);
        side(c, tech, docBitmap("ТЕХПАСПОРТ", 0xFFDCE6E0, true), true);
        side(c, tech, docBitmap("ТЕХПАСПОРТ", 0xFFDCE6E0, false), false);
        fiat.blocks.add(tech);
        Vault.Block ph = new Vault.Block(Vault.B_PHOTO);
        byte[][] img = Images.prepare(Images.jpeg(photoBitmap(), 90));
        ph.blob = Session.putBlob(c, img[0]);
        ph.thumb = Session.putBlob(c, img[1]);
        fiat.blocks.add(ph);

        Vault.Item peugeot = item(v, "auto", "demo_peugeot", Vault.I_VEHICLE, "Peugeot 308", t++);
        peugeot.set("vtype", "car");
        peugeot.set("year", "2012");
        peugeot.set("plate", "2-XYZ-34");
        peugeot.set("cc", "NL");
        Vault.Item lada = item(v, "auto", "demo_lada", Vault.I_VEHICLE, "Лада 2107", t++);
        lada.set("vtype", "car");
        lada.set("year", "1998");
        lada.set("plate", "C ABC 123");
        lada.set("cc", "MD");
        Vault.Item honda = item(v, "auto", "demo_honda", Vault.I_VEHICLE, "Honda CBR600RR", t++);
        honda.set("vtype", "sportbike");
        honda.set("year", "2009");
        honda.set("plate", "MB-12-CD");
        honda.set("cc", "NL");

        Vault.Item ing = item(v, "cards", "demo_card1", Vault.I_CARD, "ING", t++);
        card(ing, "ING", "4111 1111 1111 1111", "IVAN IVANOV", "08/29", "123", "FF6200", "FF9A3D", "colors", "NL");
        ing.fav = true;
        Vault.Item rev = item(v, "cards", "demo_card2", Vault.I_CARD, "Revolut", t++);
        card(rev, "Revolut", "5555 5555 5555 4444", "IVAN IVANOV", "11/28", "456", "0B0B0C", "0A2A66", "colors", "LT");
        Vault.Item maib = item(v, "cards", "demo_card3", Vault.I_CARD, "MAIB", t++);
        card(maib, "MAIB", "2200 1234 5678 9010", "IVAN IVANOV", "03/27", "789", "0B6E4F", "32D74B", "flag", "MD");

        Vault.Item lic = item(v, "docs", "demo_license", Vault.I_DOC, "Водительские права", t++);
        lic.set("doctype", "Водительские права");
        lic.set("number", "DEMO-000000");
        lic.set("exp", "01.01.2033");
        lic.set("cc", "NL");
        Vault.Block d = new Vault.Block(Vault.B_DOC);
        side(c, d, docBitmap("ВОДИТЕЛЬСКИЕ ПРАВА", 0xFFF0D9DE, true), true);
        side(c, d, docBitmap("ВОДИТЕЛЬСКИЕ ПРАВА", 0xFFF0D9DE, false), false);
        lic.blocks.add(d);
        lic.fav = true;
        Vault.Item pas = item(v, "docs", "demo_passport", Vault.I_DOC, "Паспорт", t++);
        pas.set("doctype", "Паспорт");
        pas.set("exp", "15.05.2031");
        pas.set("cc", "MD");
        Vault.Block d2 = new Vault.Block(Vault.B_DOC);
        side(c, d2, docBitmap("ПАСПОРТ", 0xFFDDE3F0, true), true);
        pas.blocks.add(d2);

        pass(v, "demo_gmail", "Gmail", "ivan@example.com", "x7#Kp2!vQm9wLs4z", "https://mail.google.com", t++);
        pass(v, "demo_bol", "Bol.com", "ivan@example.com", "Bol-2026-secure!", "https://bol.com", t++);
        pass(v, "demo_steam", "Steam", "ivan_ss", "St3am#Pass-0001", "https://store.steampowered.com", t++);

        Vault.Item n = item(v, "notes", "demo_note", Vault.I_NOTE, "Лайфхаки для автодома", t++);
        Vault.Block nb = new Vault.Block(Vault.B_NOTE);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        sb.append("Зимой\n");
        sb.setSpan(new StyleSpan(Typeface.BOLD), 0, 5, Spanned.SPAN_EXCLUSIVE_INCLUSIVE);
        sb.setSpan(new RelativeSizeSpan(1.3f), 0, 5, Spanned.SPAN_EXCLUSIVE_INCLUSIVE);
        int s1 = sb.length();
        sb.append("Арктическая солярка ниже −20 °C, иначе Webasto загустеет.\n");
        sb.setSpan(new ForegroundColorSpan(0xFF64D2FF), s1, s1 + 19, Spanned.SPAN_EXCLUSIVE_INCLUSIVE);
        RichText.insertDivider(sb, sb.length());
        int s2 = sb.length();
        sb.append("Летом\n");
        sb.setSpan(new StyleSpan(Typeface.BOLD), s2, s2 + 5, Spanned.SPAN_EXCLUSIVE_INCLUSIVE);
        sb.setSpan(new RelativeSizeSpan(1.3f), s2, s2 + 5, Spanned.SPAN_EXCLUSIVE_INCLUSIVE);
        int s3 = sb.length();
        sb.append("Солнечную панель протирать раз в месяц.");
        sb.setSpan(new ForegroundColorSpan(0xFFFF9F0A), s3, s3 + 16, Spanned.SPAN_EXCLUSIVE_INCLUSIVE);
        nb.text = sb.toString();
        nb.spans = RichText.toJson(sb);
        n.blocks.add(nb);

        Vault.Category ins = v.addCategory("Страховки", "shield");
        ins.id = "demo_inscat";
        Vault.Item polis = item(v, ins.id, "demo_ins", Vault.I_GENERIC, "Страховка Fiat Ducato", t++);
        polis.blocks.add(note("Полис: DEMO-12345\nТелефон помощи: +31 00 000 0000"));
        Vault.Block f = new Vault.Block(Vault.B_FILE);
        byte[] txt = "Демо-полис SSAFE".getBytes("UTF-8");
        f.blob = Session.putBlob(c, txt);
        f.name = "polis.pdf";
        f.mime = "application/pdf";
        f.size = 182_340;
        polis.blocks.add(f);
        v.addCategory("Авиабилеты", "plane");
    }

    static Vault.Item item(Vault v, String cat, String id, String kind, String title, long t) {
        Vault.Item it = new Vault.Item();
        it.id = id;
        it.cat = cat;
        it.kind = kind;
        it.title = title;
        it.created = it.updated = it.order = t;
        v.items.add(it);
        return it;
    }

    static Vault.Block note(String text) {
        Vault.Block b = new Vault.Block(Vault.B_NOTE);
        b.text = text;
        return b;
    }

    static void card(Vault.Item it, String bank, String num, String holder, String exp, String cvv, String c1, String c2, String style, String cc) {
        it.set("bank", bank);
        it.set("number", num.replace(" ", ""));
        it.set("holder", holder);
        it.set("exp", exp);
        it.set("cvv", cvv);
        it.set("c1", c1);
        it.set("c2", c2);
        it.set("style", style);
        it.set("cc", cc);
    }

    static void pass(Vault v, String id, String title, String login, String pw, String url, long t) {
        Vault.Item it = item(v, "passwords", id, Vault.I_PASS, title, t);
        it.set("login", login);
        it.set("password", pw);
        it.set("url", url);
    }

    static void side(Context c, Vault.Block b, Bitmap bm, boolean front) throws Exception {
        byte[][] img = Images.prepare(Images.jpeg(bm, 92));
        if (front) {
            b.blob = Session.putBlob(c, img[0]);
            b.thumb = Session.putBlob(c, img[1]);
        } else {
            b.blob2 = Session.putBlob(c, img[0]);
            b.thumb2 = Session.putBlob(c, img[1]);
        }
        Crypto.wipe(img[0]);
        Crypto.wipe(img[1]);
    }

    /** Нарисованный «документ» с надписью ДЕМО — не копия настоящего документа. */
    static Bitmap docBitmap(String title, int tint, boolean front) {
        int w = 1400, h = 882;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w, h, tint, 0xFFFFFFFF, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        p.setColor(0x22000000);
        for (int i = 0; i < 40; i++) c.drawCircle(w * 0.7f, h * 0.6f, 40 + i * 18, strokePaint(0x14000000));
        p.setColor(0xFF1C1C1E);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false));
        p.setTextSize(54);
        if (front) {
            c.drawText(title, 60, 110, p);
            p.setColor(0xFFB0B0B5);
            c.drawRoundRect(new RectF(60, 170, 400, 620), 24, 24, p);
            p.setColor(0xFF8E8E93);
            c.drawCircle(230, 330, 80, p);
            c.drawRoundRect(new RectF(110, 430, 350, 620), 120, 120, p);
            p.setColor(0xFF3A3A3C);
            p.setTextSize(40);
            String[] lines = {"1. ИВАНОВ", "2. ИВАН", "3. 01.01.2000", "4a. 01.01.2023   4b. 01.01.2033", "5. DEMO-000000"};
            for (int i = 0; i < lines.length; i++) c.drawText(lines[i], 460, 230 + i * 80, p);
        } else {
            p.setTextSize(40);
            p.setColor(0xFF3A3A3C);
            c.drawText("Категории:  A   B   C1   BE", 60, 110, p);
            for (int i = 0; i < 6; i++) c.drawLine(60, 170 + i * 70, w - 60, 170 + i * 70, strokePaint(0x55000000));
            p.setColor(0xFF1C1C1E);
            for (int i = 0; i < 70; i++) {
                float x = 60 + i * 18;
                c.drawRect(x, 640, x + (i % 3 == 0 ? 10 : 5), 800, p);
            }
        }
        p.setColor(0x33FF3B30);
        p.setTextSize(200);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, 900, false));
        c.save();
        c.rotate(-18, w / 2f, h / 2f);
        c.drawText("ДЕМО", w / 2f - 280, h / 2f + 70, p);
        c.restore();
        return b;
    }

    static Paint strokePaint(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        p.setColor(color);
        return p;
    }

    /** Нарисованное «фото» заката (для демо). */
    static Bitmap photoBitmap() {
        int w = 1600, h = 1000;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF1B2A49, 0xFFE8743B, 0xFFF6C177}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        p.setColor(0xFFFFE7B3);
        c.drawCircle(w * 0.65f, h * 0.62f, 110, p);
        p.setColor(0xFF2B1D14);
        android.graphics.Path hill = new android.graphics.Path();
        hill.moveTo(0, h * 0.75f);
        hill.cubicTo(w * 0.3f, h * 0.6f, w * 0.6f, h * 0.85f, w, h * 0.7f);
        hill.lineTo(w, h);
        hill.lineTo(0, h);
        hill.close();
        c.drawPath(hill, p);
        // силуэт автодома
        p.setColor(0xFF0E0A07);
        c.drawRoundRect(new RectF(w * 0.18f, h * 0.62f, w * 0.46f, h * 0.78f), 18, 18, p);
        c.drawCircle(w * 0.24f, h * 0.79f, 30, p);
        c.drawCircle(w * 0.40f, h * 0.79f, 30, p);
        return b;
    }
}
