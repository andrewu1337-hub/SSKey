package app.sskey.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import app.sskey.R;
import app.sskey.core.Crypto;
import app.sskey.core.Session;
import app.sskey.core.Vault;

/** Запись: шапка по виду (авто, карта, пароль, документ) и лента блоков — заметки, фото, файлы, документы, разделители. */
public class ItemActivity extends BaseActivity {

    static final int REQ_PHOTO = 41, REQ_CAMERA = 42, REQ_SCAN = 43, REQ_FILE = 44, REQ_FRONT = 45, REQ_BACK = 46;

    public static Intent create(Context c, String catId) {
        return new Intent(c, ItemActivity.class).putExtra("cat", catId);
    }

    public static void open(Activity a, Vault.Item it) {
        a.startActivity(new Intent(a, ItemActivity.class).putExtra("item", it.id));
    }

    private Vault.Item item;
    private Vault.Category cat;
    private boolean isNew, editing, reveal;
    private LinearLayout col;
    private ScrollView scroll;
    private final List<RichEditor> editors = new ArrayList<>();
    private String sideBlock;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!Session.unlocked()) return;
        Vault v = Session.vault();
        String id = getIntent().getStringExtra("item");
        if (id != null) {
            item = v.item(id);
            if (item == null) {
                finish();
                return;
            }
        } else {
            Vault.Category c = v.cat(getIntent().getStringExtra("cat"));
            if (c == null) {
                finish();
                return;
            }
            item = v.newItem(c);
            if (getIntent().hasExtra("vtype")) item.set("vtype", getIntent().getStringExtra("vtype"));
            if (getIntent().hasExtra("doctype")) {
                item.set("doctype", getIntent().getStringExtra("doctype"));
                item.title = getIntent().getStringExtra("doctype");
            }
            if (Vault.I_NOTE.equals(item.kind) || Vault.I_GENERIC.equals(item.kind))
                item.blocks.add(new Vault.Block(Vault.B_NOTE));
            if (Vault.I_CARD.equals(item.kind)) {
                item.set("c1", "0B0B0C");
                item.set("c2", "3A3A3C");
                item.set("style", "colors");
            }
            isNew = true;
            editing = true;
        }
        cat = v.cat(item.cat);
        if (getIntent().getBooleanExtra("edit", false)) editing = true;
        build();
    }

    // ---------- сборка экрана ----------

    private void build() {
        int scrollY = scroll == null ? 0 : scroll.getScrollY();
        editors.clear();
        LinearLayout page = Ui.vbox(this);
        String t = cat == null ? "" : cat.name;
        LinearLayout bar;
        if (editing) {
            bar = Ui.topBar(this, R.drawable.ic_back, this::onBackPressed, t,
                    Ui.iconBtn(this, R.drawable.ic_check, Th.accent, this::done));
        } else {
            bar = Ui.topBar(this, R.drawable.ic_back, this::finish, t,
                    Ui.iconBtn(this, item.fav ? R.drawable.ic_star_fill : R.drawable.ic_star, item.fav ? Th.accent : Th.text, () -> {
                        item.fav = !item.fav;
                        Session.save(this);
                        build();
                    }),
                    Ui.iconBtn(this, R.drawable.ic_edit, Th.text, () -> {
                        editing = true;
                        build();
                    }),
                    Ui.iconBtn(this, R.drawable.ic_more, Th.text, () -> Sheet.menu(this, item.title.isEmpty() ? "Запись" : item.title,
                            new Sheet.Opt(R.drawable.ic_edit, "Изменить", () -> {
                                editing = true;
                                build();
                            }),
                            new Sheet.Opt(item.fav ? R.drawable.ic_star_fill : R.drawable.ic_star, item.fav ? "Убрать из избранного" : "В избранное", () -> {
                                item.fav = !item.fav;
                                Session.save(this);
                                build();
                            }),
                            new Sheet.Opt(R.drawable.ic_trash, "Удалить запись", true, this::deleteItem))));
        }
        page.addView(bar);
        scroll = new ScrollView(this);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        col = Ui.vbox(this);
        col.setPadding(Ui.dp(16), 0, Ui.dp(16), Ui.dp(48));
        scroll.addView(col);
        page.addView(scroll, Ui.lp(Ui.MATCH, 0, 1));
        setBody(page);

        switch (item.kind) {
            case Vault.I_VEHICLE: vehicleHeader(); break;
            case Vault.I_CARD: cardHeader(); break;
            case Vault.I_PASS: passwordHeader(); break;
            case Vault.I_DOC: docHeader(); break;
            default: plainHeader();
        }
        blocks();
        if (editing) {
            col.addView(Ui.space(this, 8));
            TextView add = Ui.button(this, "+  Добавить блок", Ui.SECONDARY, this::addBlockMenu);
            col.addView(add);
            if (!isNew) {
                col.addView(Ui.space(this, 28));
                col.addView(Ui.button(this, "Удалить запись", Ui.DANGER, this::deleteItem));
            }
        } else {
            TextView meta = Ui.text(this, "Изменено " + Ui.date(item.updated, true), 12, Th.text3);
            meta.setGravity(Gravity.CENTER);
            meta.setPadding(0, Ui.dp(24), 0, 0);
            col.addView(meta);
        }
        final int y = scrollY;
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    // ---------- поля ----------

    private EditText field(String label, String key, String hint, int type) {
        TextView l = Ui.text(this, label, 13, Th.text2, 500);
        l.setPadding(Ui.dp(4), Ui.dp(6), 0, Ui.dp(6));
        col.addView(l);
        String val = "__title".equals(key) ? item.title : item.get(key);
        EditText e = Ui.input(this, hint, val);
        if (type != 0) e.setInputType(type);
        else e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        Ui.noLearning(e);
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                if ("__title".equals(key)) item.title = s.toString();
                else item.set(key, s.toString().trim());
                onFieldChanged(key);
            }
        });
        col.addView(e);
        return e;
    }

    private Runnable fieldHook;

    private void onFieldChanged(String key) {
        if (fieldHook != null) fieldHook.run();
    }

    /** Строка данных в режиме просмотра: подпись, значение, копировать. */
    private void detail(LinearLayout group, String label, String value, boolean secret, boolean copy) {
        if (value == null || value.isEmpty()) return;
        LinearLayout row = Ui.hbox(this);
        row.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(8), Ui.dp(12));
        LinearLayout tx = Ui.vbox(this);
        tx.addView(Ui.text(this, label, 13, Th.text2));
        String shown = secret && !reveal ? "••••••••" : value;
        TextView v = Ui.text(this, shown, 17, Th.text, 500);
        v.setPadding(0, Ui.dp(2), 0, 0);
        if (!secret || reveal) v.setTextIsSelectable(true);
        tx.addView(v);
        row.addView(tx, Ui.lp(0, Ui.WRAP, 1));
        if (copy) row.addView(Ui.iconBtn(this, R.drawable.ic_copy, Th.text2, () -> Clip.copy(this, label, value)));
        if (group.getChildCount() > 0) {
            View d = Ui.divider(this);
            ((LinearLayout.LayoutParams) d.getLayoutParams()).leftMargin = Ui.dp(16);
            group.addView(d);
        }
        group.addView(row);
    }

    private LinearLayout detailGroup() {
        LinearLayout g = Ui.vbox(this);
        g.setBackground(Ui.round(Th.surface, 18));
        return g;
    }

    private void addGroup(LinearLayout g) {
        if (g.getChildCount() > 0) col.addView(g, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 14));
    }

    private View pickRow(String label, String value, View lead, Runnable r) {
        LinearLayout row = Ui.hbox(this);
        row.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(12), Ui.dp(14));
        Ui.bg(row, Th.surface2, 14);
        if (lead != null) {
            row.addView(lead);
            row.addView(Ui.space(this, 0), Ui.lp(Ui.dp(12), 1));
        }
        LinearLayout tx = Ui.vbox(this);
        tx.addView(Ui.text(this, label, 12, Th.text2));
        tx.addView(Ui.text(this, value, 16, Th.text, 500));
        row.addView(tx, Ui.lp(0, Ui.WRAP, 1));
        row.addView(Ui.chevron(this));
        row.setClickable(true);
        row.setOnClickListener(v -> r.run());
        row.setLayoutParams(Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 4, 0, 10));
        return row;
    }

    private View countryRow() {
        String cc = item.get("cc");
        return pickRow("Страна", cc.isEmpty() ? "Не выбрана" : Icons.flag(cc) + "  " + Icons.countryName(cc), null,
                () -> Pickers.country(this, code -> {
                    commitEditors();
                    item.set("cc", code);
                    build();
                }));
    }

    // ---------- шапки ----------

    private void plainHeader() {
        if (editing) {
            EditText t = field("Название", "__title", "Например: Страховка Fiat", 0);
            if (isNew && item.title.isEmpty()) Ui.showKeyboard(t);
            col.addView(Ui.space(this, 8));
        } else {
            TextView t = Ui.title(this, item.title.isEmpty() ? "Без названия" : item.title);
            t.setPadding(Ui.dp(2), Ui.dp(2), 0, Ui.dp(16));
            col.addView(t);
        }
    }

    private void vehicleHeader() {
        String vt = item.get("vtype");
        if (editing) {
            col.addView(pickRow("Тип", Icons.vehicleName(vt), Ui.icon(this, Icons.vehicle(vt), Th.accent, 30),
                    () -> Pickers.vehicle(this, vt, k -> {
                        commitEditors();
                        item.set("vtype", k);
                        build();
                    })));
            EditText t = field("Марка и модель", "__title", "Например: Fiat Ducato", 0);
            if (isNew && item.title.isEmpty()) Ui.showKeyboard(t);
            field("Год", "year", "2015", InputType.TYPE_CLASS_NUMBER);
            field("Номер", "plate", "AB-123-C", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
            col.addView(countryRow());
            field("VIN (необязательно)", "vin", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
            col.addView(Ui.space(this, 8));
            return;
        }
        LinearLayout h = Ui.vbox(this);
        h.setGravity(Gravity.CENTER_HORIZONTAL);
        h.setPadding(0, Ui.dp(4), 0, Ui.dp(18));
        FrameLayout ic = new FrameLayout(this);
        ic.setBackground(Ui.circle(Th.surface));
        ic.addView(Ui.icon(this, Icons.vehicle(vt), Th.accent, 54), Ui.flp(Ui.dp(54), Ui.dp(54), Gravity.CENTER));
        h.addView(ic, Ui.lp(Ui.dp(104), Ui.dp(104)));
        TextView t = Ui.text(this, item.title.isEmpty() ? Icons.vehicleName(vt) : item.title, 26, Th.text, 700);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(14), 0, Ui.dp(2));
        h.addView(t);
        TextView vs = Ui.text(this, Icons.vehicleName(vt) + (item.get("year").isEmpty() ? "" : " · " + item.get("year")), 15, Th.text2);
        vs.setGravity(Gravity.CENTER);
        h.addView(vs);
        if (!item.get("plate").isEmpty() || !item.get("cc").isEmpty()) {
            LinearLayout pr = Ui.hbox(this);
            pr.setGravity(Gravity.CENTER);
            pr.setPadding(0, Ui.dp(14), 0, 0);
            if (!item.get("plate").isEmpty()) pr.addView(Pickers.plate(this, item.get("plate"), item.get("cc")));
            if (!item.get("cc").isEmpty()) {
                TextView f = Ui.text(this, Icons.flag(item.get("cc")) + "  " + Icons.countryName(item.get("cc")), 15, Th.text2);
                f.setPadding(Ui.dp(10), 0, 0, 0);
                pr.addView(f);
            }
            h.addView(pr);
        }
        col.addView(h);
        LinearLayout g = detailGroup();
        detail(g, "Номер", item.get("plate"), false, true);
        detail(g, "VIN", item.get("vin"), false, true);
        addGroup(g);
    }

    private void cardHeader() {
        BankCardView card = new BankCardView(this);
        card.set(item, reveal || editing);
        card.setElevation(Ui.dp(6));
        col.addView(card, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 4, 0, 14));
        if (editing) {
            fieldHook = card::invalidate;
            field("Банк", "bank", "Например: ING", 0);
            field("Номер карты", "number", "0000 0000 0000 0000", InputType.TYPE_CLASS_NUMBER);
            field("Имя на карте", "holder", "IVAN IVANOV", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
            field("Действует до", "exp", "MM/YY", InputType.TYPE_CLASS_DATETIME);
            field("CVV", "cvv", "123", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            field("PIN карты (необязательно)", "pin", "", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);

            col.addView(Ui.label(this, "Вид карты"));
            boolean flag = "flag".equals(item.get("style"));
            LinearLayout chips = Ui.hbox(this);
            chips.addView(Ui.chip(this, "Два цвета", !flag, () -> {
                commitEditors();
                item.set("style", "colors");
                build();
            }));
            chips.addView(Ui.chip(this, "Флаг страны", flag, () -> {
                commitEditors();
                item.set("style", "flag");
                if (item.get("cc").isEmpty()) Pickers.country(this, code -> {
                    item.set("cc", code);
                    build();
                });
                else build();
            }));
            col.addView(chips);
            if (!flag) {
                LinearLayout cr = Ui.hbox(this);
                cr.setPadding(0, Ui.dp(4), 0, Ui.dp(8));
                cr.addView(colorBtn("Цвет 1", "c1"), Ui.lp(0, Ui.WRAP, 1));
                cr.addView(Ui.space(this, 0), Ui.lp(Ui.dp(10), 1));
                cr.addView(colorBtn("Цвет 2", "c2"), Ui.lp(0, Ui.WRAP, 1));
                col.addView(cr);
            }
            col.addView(countryRow());
            TextView hint = Ui.text(this, "Флаг в углу карты помогает различать карты, даже если цвета совпадают.", 13, Th.text3);
            hint.setPadding(Ui.dp(4), 0, Ui.dp(4), Ui.dp(10));
            col.addView(hint);
            return;
        }
        fieldHook = null;
        // глаз: показать / скрыть данные
        LinearLayout eye = Ui.hbox(this);
        eye.setGravity(Gravity.CENTER);
        eye.setPadding(Ui.dp(16), Ui.dp(10), Ui.dp(20), Ui.dp(10));
        Ui.bg(eye, Th.surface, 100);
        eye.addView(Ui.icon(this, reveal ? R.drawable.ic_eye_off : R.drawable.ic_eye, Th.text, 22));
        TextView et = Ui.text(this, reveal ? "Скрыть данные" : "Показать данные", 15, Th.text, 500);
        et.setPadding(Ui.dp(10), 0, 0, 0);
        eye.addView(et);
        eye.setClickable(true);
        eye.setOnClickListener(v -> card.animate().rotationY(90).setDuration(140).withEndAction(() -> {
            reveal = !reveal;
            card.setReveal(reveal);
            card.setRotationY(-90);
            card.animate().rotationY(0).setDuration(160).withEndAction(this::build).start();
        }).start());
        card.setCameraDistance(Ui.dp(1600) * 5f);
        LinearLayout.LayoutParams ep = Ui.lp(Ui.WRAP, Ui.WRAP);
        ep.gravity = Gravity.CENTER_HORIZONTAL;
        ep.bottomMargin = Ui.dp(16);
        col.addView(eye, ep);

        LinearLayout g = detailGroup();
        detail(g, "Номер карты", reveal ? BankCardView.format(item.get("number")) : BankCardView.masked(item.get("number")), false, false);
        if (reveal) {
            View last = g.getChildAt(g.getChildCount() - 1);
            if (last instanceof LinearLayout)
                ((LinearLayout) last).addView(Ui.iconBtn(this, R.drawable.ic_copy, Th.text2,
                        () -> Clip.copy(this, "Номер", BankCardView.digits(item.get("number")))));
        }
        detail(g, "Имя на карте", item.get("holder"), false, true);
        detail(g, "Действует до", item.get("exp"), false, true);
        detail(g, "CVV", item.get("cvv"), true, reveal);
        detail(g, "PIN", item.get("pin"), true, reveal);
        detail(g, "Банк", item.get("bank"), false, false);
        if (!item.get("cc").isEmpty()) detail(g, "Страна", Icons.flag(item.get("cc")) + "  " + Icons.countryName(item.get("cc")), false, false);
        addGroup(g);
    }

    private View colorBtn(String label, String key) {
        LinearLayout b = Ui.hbox(this);
        b.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
        Ui.bg(b, Th.surface2, 14);
        View dot = new View(this);
        android.graphics.drawable.GradientDrawable g = Ui.circle(BankCardView.parse(item.get(key), 0xFF333333));
        g.setStroke(Ui.dp(1), Th.stroke);
        dot.setBackground(g);
        b.addView(dot, Ui.lp(Ui.dp(26), Ui.dp(26)));
        TextView t = Ui.text(this, label, 15, Th.text, 500);
        t.setPadding(Ui.dp(10), 0, 0, 0);
        b.addView(t);
        b.setClickable(true);
        b.setOnClickListener(v -> Sheet.colors(this, label, Th.CARD_COLORS, BankCardView.parse(item.get(key), 0), col -> {
            commitEditors();
            item.set(key, BankCardView.hex(col));
            build();
        }));
        return b;
    }

    private void passwordHeader() {
        if (editing) {
            EditText t = field("Сайт или сервис", "__title", "Например: Gmail", 0);
            if (isNew && item.title.isEmpty()) Ui.showKeyboard(t);
            field("Логин / почта", "login", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            EditText pw = field("Пароль", "password", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            pw.setTypeface(android.graphics.Typeface.MONOSPACE);
            LinearLayout gen = Ui.hbox(this);
            TextView g = Ui.button(this, "Сгенерировать надёжный", Ui.SECONDARY, () -> pw.setText(generate(20)));
            gen.addView(g, Ui.lp(0, Ui.WRAP, 1));
            col.addView(gen, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 10));
            field("Адрес сайта", "url", "https://", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            col.addView(Ui.space(this, 8));
            return;
        }
        LinearLayout h = Ui.hbox(this);
        h.setPadding(Ui.dp(2), Ui.dp(2), 0, Ui.dp(18));
        String l = item.title.isEmpty() ? "?" : item.title.substring(0, 1).toUpperCase();
        TextView av = Ui.text(this, l, 24, Th.onAccent, 700);
        av.setGravity(Gravity.CENTER);
        av.setBackground(Ui.round(CategoryActivity.letterColor(item.title), 18));
        h.addView(av, Ui.lp(Ui.dp(60), Ui.dp(60)));
        TextView t = Ui.oneLine(Ui.text(this, item.title.isEmpty() ? "Без названия" : item.title, 26, Th.text, 700));
        t.setPadding(Ui.dp(16), 0, 0, 0);
        h.addView(t, Ui.lp(0, Ui.WRAP, 1));
        col.addView(h);
        LinearLayout g = detailGroup();
        detail(g, "Логин", item.get("login"), false, true);
        if (!item.get("password").isEmpty()) {
            detail(g, "Пароль", item.get("password"), true, true);
            View last = g.getChildAt(g.getChildCount() - 1);
            if (last instanceof LinearLayout) ((LinearLayout) last).addView(Ui.iconBtn(this,
                    reveal ? R.drawable.ic_eye_off : R.drawable.ic_eye, Th.text2, () -> {
                        reveal = !reveal;
                        build();
                    }), 1);
        }
        detail(g, "Сайт", item.get("url"), false, true);
        addGroup(g);
    }

    static String generate(int len) {
        String lo = "abcdefghijkmnopqrstuvwxyz", up = "ABCDEFGHJKLMNPQRSTUVWXYZ", dg = "23456789", sy = "!@#$%^&*-_=+?";
        String all = lo + up + dg + sy;
        char[] out = new char[len];
        out[0] = lo.charAt(Crypto.randomInt(lo.length()));
        out[1] = up.charAt(Crypto.randomInt(up.length()));
        out[2] = dg.charAt(Crypto.randomInt(dg.length()));
        out[3] = sy.charAt(Crypto.randomInt(sy.length()));
        for (int i = 4; i < len; i++) out[i] = all.charAt(Crypto.randomInt(all.length()));
        for (int i = len - 1; i > 0; i--) {
            int j = Crypto.randomInt(i + 1);
            char t = out[i];
            out[i] = out[j];
            out[j] = t;
        }
        return new String(out);
    }

    private void docHeader() {
        Vault.Block d = item.first(Vault.B_DOC);
        if (editing) {
            EditText t = field("Название", "__title", "Например: Права", 0);
            col.addView(Ui.label(this, "Тип"));
            Flow wrap = new Flow(this);
            for (String ty : CategoryActivity.DOC_TYPES) {
                wrap.addView(Ui.chip(this, ty, ty.equals(item.get("doctype")), () -> {
                    commitEditors();
                    if (item.title.isEmpty() || item.title.equals(item.get("doctype"))) item.title = ty;
                    item.set("doctype", ty);
                    build();
                }));
            }
            col.addView(wrap, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 10));
            field("Номер документа", "number", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
            field("Действует до", "exp", "ДД.ММ.ГГГГ", InputType.TYPE_CLASS_DATETIME);
            col.addView(countryRow());
            col.addView(Ui.label(this, "Фото документа"));
            if (d == null) {
                col.addView(Ui.button(this, "Сканировать (лицевая и обратная)", Ui.PRIMARY, () -> {
                    commitEditors();
                    sideBlock = null;
                    Importer.scan(this, REQ_SCAN, 2);
                }));
                col.addView(Ui.space(this, 8));
                col.addView(Ui.button(this, "Выбрать из галереи", Ui.SECONDARY, () -> {
                    commitEditors();
                    sideBlock = null;
                    Importer.pickImages(this, REQ_SCAN + 100, true);
                }));
                TextView h = Ui.text(this, "Сканер сам найдёт края, обрежет и выровняет свет и контраст. "
                        + "Он работает через сервисы Google на телефоне; для полной приватности выбери «из галереи» "
                        + "(обработка целиком внутри SSKey).", 13, Th.text3);
                h.setPadding(Ui.dp(4), Ui.dp(8), 0, Ui.dp(8));
                col.addView(h);
            } else {
                docSides(d);
                col.addView(Ui.button(this, "Удалить фото документа", Ui.DANGER, () -> Sheet.confirm(this,
                        "Удалить фото документа?", "Обе стороны будут удалены. Сама запись (название, номер) останется.",
                        "Удалить", true, () -> {
                            commitEditors();
                            item.blocks.remove(d);
                            persist();
                            Session.collectGarbage(this);
                            build();
                        })), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 4, 0, 10));
            }
            return;
        }
        if (d != null && d.blob != null) col.addView(docPreview(d, true), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 4, 0, 12));
        TextView t = Ui.text(this, item.title.isEmpty() ? "Документ" : item.title, 24, Th.text, 700);
        t.setPadding(Ui.dp(2), Ui.dp(4), 0, Ui.dp(14));
        col.addView(t);
        LinearLayout g = detailGroup();
        detail(g, "Тип", item.get("doctype"), false, false);
        detail(g, "Номер", item.get("number"), false, true);
        detail(g, "Действует до", item.get("exp"), false, false);
        if (!item.get("cc").isEmpty()) detail(g, "Страна", Icons.flag(item.get("cc")) + "  " + Icons.countryName(item.get("cc")), false, false);
        addGroup(g);
    }

    /** Карточка документа: лицевая сторона, по нажатию — на весь экран с переворотом. */
    private View docPreview(Vault.Block d, boolean big) {
        LinearLayout box = Ui.vbox(this);
        FrameLayout img = new FrameLayout(this);
        img.setBackground(Ui.round(Th.surface2, 16));
        Ui.clip(img, 16);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        img.addView(iv, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
        int w = getResources().getDisplayMetrics().widthPixels - Ui.dp(32);
        int h = Math.round(w / 1.586f);
        box.addView(img, Ui.lp(Ui.MATCH, h));
        Images.load(this, d.thumb != null ? d.thumb : d.blob, 900, bmp -> {
            iv.setImageBitmap(bmp);
            if (bmp.getWidth() > 0) {
                int nh = Math.round(w * bmp.getHeight() / (float) bmp.getWidth());
                img.getLayoutParams().height = Math.min(nh, Math.round(w * 1.45f));
                img.requestLayout();
            }
        });
        img.setClickable(true);
        Ui.press(img);
        img.setOnClickListener(v -> DocViewerActivity.open(this, item, d));
        TextView cap = Ui.text(this, d.blob2 != null ? "Нажми, чтобы открыть · переворот касанием" : "Нажми, чтобы открыть", 12, Th.text3);
        cap.setGravity(Gravity.CENTER);
        cap.setPadding(0, Ui.dp(8), 0, 0);
        box.addView(cap);
        return box;
    }

    private void docSides(Vault.Block d) {
        LinearLayout r = Ui.hbox(this);
        r.addView(sideThumb(d, true), Ui.lp(0, Ui.WRAP, 1));
        r.addView(Ui.space(this, 0), Ui.lp(Ui.dp(10), 1));
        r.addView(sideThumb(d, false), Ui.lp(0, Ui.WRAP, 1));
        col.addView(r, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 10));
    }

    private View sideThumb(Vault.Block d, boolean front) {
        LinearLayout b = Ui.vbox(this);
        FrameLayout img = new FrameLayout(this);
        img.setBackground(Ui.round(Th.surface2, 12));
        Ui.clip(img, 12);
        String th = front ? d.thumb : d.thumb2;
        if (th != null) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.addView(iv, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
            Images.into(iv, th, 400);
        } else {
            img.addView(Ui.icon(this, R.drawable.ic_plus, Th.text2, 28), Ui.flp(Ui.dp(28), Ui.dp(28), Gravity.CENTER));
        }
        b.addView(img, Ui.lp(Ui.MATCH, Ui.dp(96)));
        TextView t = Ui.text(this, th == null ? (front ? "Лицевая" : "Добавить обратную") : (front ? "Лицевая · переснять" : "Обратная · переснять"), 12, Th.text2);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(6), 0, 0);
        b.addView(t);
        b.setClickable(true);
        b.setOnClickListener(v -> Sheet.menu(this, front ? "Лицевая сторона" : "Обратная сторона",
                new Sheet.Opt(R.drawable.ic_scan, "Сканировать", () -> {
                    commitEditors();
                    sideBlock = d.id;
                    Importer.scan(this, front ? REQ_FRONT : REQ_BACK, 1);
                }),
                new Sheet.Opt(R.drawable.ic_image, "Из галереи", () -> {
                    commitEditors();
                    sideBlock = d.id;
                    Importer.pickImages(this, (front ? REQ_FRONT : REQ_BACK) + 100, false);
                }),
                front && d.blob != null ? new Sheet.Opt(R.drawable.ic_trash, "Удалить лицевую сторону", true, () -> {
                    commitEditors();
                    if (d.blob2 != null) {
                        d.blob = d.blob2;
                        d.thumb = d.thumb2;
                        d.blob2 = null;
                        d.thumb2 = null;
                    } else {
                        item.blocks.remove(d);
                    }
                    persist();
                    Session.collectGarbage(this);
                    build();
                }) : null,
                !front && d.blob2 != null ? new Sheet.Opt(R.drawable.ic_trash, "Удалить обратную сторону", true, () -> {
                    commitEditors();
                    d.blob2 = null;
                    d.thumb2 = null;
                    persist();
                    Session.collectGarbage(this);
                    build();
                }) : null));
        return b;
    }

    // ---------- блоки ----------

    private void blocks() {
        Vault.Block headerDoc = Vault.I_DOC.equals(item.kind) ? item.first(Vault.B_DOC) : null;
        int idx = 0;
        for (Vault.Block b : new ArrayList<>(item.blocks)) {
            if (b == headerDoc) continue;
            View v = blockView(b);
            if (v == null) continue;
            LinearLayout wrap = Ui.vbox(this);
            wrap.addView(v);
            if (editing) wrap.addView(blockControls(b));
            col.addView(wrap, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 12));
            if (!editing) Ui.fadeIn(wrap, Math.min(40L * idx++, 240));
        }
    }

    private View blockView(Vault.Block b) {
        switch (b.t) {
            case Vault.B_NOTE: {
                if (editing) {
                    RichEditor re = new RichEditor(this, b);
                    re.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(8));
                    re.setBackground(Ui.round(Th.surface, 16));
                    editors.add(re);
                    if (isNew && Vault.I_NOTE.equals(item.kind) && item.blocks.size() == 1) {
                        // для новой заметки сразу ставим курсор в текст, если название уже есть
                        if (!item.title.isEmpty()) Ui.showKeyboard(re.edit());
                    }
                    return re;
                }
                if (b.text == null || b.text.trim().isEmpty()) return null;
                TextView t = Ui.text(this, RichText.build(b.text, b.spans), 16, Th.text);
                t.setLineSpacing(0, 1.22f);
                t.setTextIsSelectable(true);
                t.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(14));
                t.setBackground(Ui.round(Th.surface, 16));
                return t;
            }
            case Vault.B_DIVIDER: {
                LinearLayout d = Ui.hbox(this);
                d.setPadding(Ui.dp(4), Ui.dp(10), Ui.dp(4), Ui.dp(10));
                View l1 = new View(this);
                l1.setBackgroundColor(Th.text3);
                d.addView(l1, Ui.lp(0, Ui.dp(1), 1));
                if (editing) {
                    EditText e = new EditText(this);
                    e.setHint("подпись");
                    e.setText(b.text);
                    e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                    e.setTextColor(Th.text2);
                    e.setHintTextColor(Th.text3);
                    e.setBackground(null);
                    e.setGravity(Gravity.CENTER);
                    e.setSingleLine(true);
                    Ui.noLearning(e);
                    e.addTextChangedListener(new TextWatcher() {
                        public void beforeTextChanged(CharSequence s, int a, int c, int f) {}
                        public void onTextChanged(CharSequence s, int a, int c, int f) {}
                        public void afterTextChanged(Editable s) { b.text = s.toString(); }
                    });
                    d.addView(e, Ui.lp(Ui.dp(140), Ui.WRAP));
                } else if (b.text != null && !b.text.isEmpty()) {
                    TextView t = Ui.text(this, b.text.toUpperCase(), 12, Th.text2, 600);
                    t.setLetterSpacing(0.08f);
                    t.setPadding(Ui.dp(12), 0, Ui.dp(12), 0);
                    d.addView(t);
                }
                View l2 = new View(this);
                l2.setBackgroundColor(Th.text3);
                d.addView(l2, Ui.lp(0, Ui.dp(1), 1));
                return d;
            }
            case Vault.B_PHOTO: {
                FrameLayout f = new FrameLayout(this);
                f.setBackground(Ui.round(Th.surface2, 16));
                Ui.clip(f, 16);
                ImageView iv = new ImageView(this);
                iv.setAdjustViewBounds(true);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                f.addView(iv, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.CENTER));
                f.setMinimumHeight(Ui.dp(160));
                Images.load(this, b.blob, 1440, bmp -> {
                    iv.setImageBitmap(bmp);
                    f.setMinimumHeight(0);
                });
                f.setClickable(true);
                f.setOnClickListener(v -> DocViewerActivity.openPhoto(this, b.blob, item.title));
                return f;
            }
            case Vault.B_DOC: {
                if (b.blob == null) return null;
                return docPreview(b, false);
            }
            case Vault.B_FILE: {
                LinearLayout row = Ui.hbox(this);
                row.setPadding(Ui.dp(12), Ui.dp(12), Ui.dp(8), Ui.dp(12));
                Ui.bg(row, Th.surface, 16);
                FrameLayout ib = new FrameLayout(this);
                ib.setBackground(Ui.round(Th.accentSoft, 12));
                TextView ext = Ui.text(this, CategoryActivity.ext(b.name), 11, Th.accent, 700);
                ext.setGravity(Gravity.CENTER);
                ib.addView(ext, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
                row.addView(ib, Ui.lp(Ui.dp(46), Ui.dp(46)));
                LinearLayout tx = Ui.vbox(this);
                tx.setPadding(Ui.dp(12), 0, Ui.dp(6), 0);
                tx.addView(Ui.oneLine(Ui.text(this, b.name == null ? "Файл" : b.name, 15, Th.text, 500)));
                tx.addView(Ui.text(this, Ui.size(b.size), 13, Th.text2));
                row.addView(tx, Ui.lp(0, Ui.WRAP, 1));
                row.addView(Ui.iconBtn(this, R.drawable.ic_open, Th.text2, () -> Importer.open(this, b)));
                row.setClickable(true);
                row.setOnClickListener(v -> Importer.open(this, b));
                row.setOnLongClickListener(v -> {
                    fileMenu(b);
                    return true;
                });
                return row;
            }
        }
        return null;
    }

    private Vault.Block exporting;
    static final int REQ_EXPORT = 47;

    private void fileMenu(Vault.Block b) {
        Sheet.menu(this, b.name,
                new Sheet.Opt(R.drawable.ic_open, "Открыть", () -> Importer.open(this, b)),
                new Sheet.Opt(R.drawable.ic_download, "Сохранить копию на телефон", () -> {
                    exporting = b;
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType(b.mime != null ? b.mime : "application/octet-stream");
                    i.putExtra(Intent.EXTRA_TITLE, b.name);
                    launchForResult(i, REQ_EXPORT);
                }));
    }

    private View blockControls(Vault.Block b) {
        LinearLayout c = Ui.hbox(this);
        c.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        c.setPadding(0, Ui.dp(2), 0, 0);
        String name;
        switch (b.t) {
            case Vault.B_NOTE: name = "Заметка"; break;
            case Vault.B_PHOTO: name = "Фото"; break;
            case Vault.B_FILE: name = "Файл"; break;
            case Vault.B_DOC: name = "Документ"; break;
            default: name = "Разделитель";
        }
        TextView l = Ui.text(this, name, 12, Th.text3, 500);
        l.setPadding(Ui.dp(6), 0, 0, 0);
        c.addView(l, Ui.lp(0, Ui.WRAP, 1));
        c.addView(Ui.iconBtn(this, R.drawable.ic_up, Th.text2, () -> moveBlock(b, -1)));
        c.addView(Ui.iconBtn(this, R.drawable.ic_down, Th.text2, () -> moveBlock(b, 1)));
        c.addView(Ui.iconBtn(this, R.drawable.ic_trash, Th.danger, () -> Sheet.confirm(this, "Удалить блок?", null, "Удалить", true, () -> {
            commitEditors();
            item.blocks.remove(b);
            persist();
            Session.collectGarbage(this);
            build();
        })));
        return c;
    }

    private void moveBlock(Vault.Block b, int dir) {
        commitEditors();
        int i = item.blocks.indexOf(b), j = i + dir;
        if (i < 0 || j < 0 || j >= item.blocks.size()) return;
        item.blocks.remove(i);
        item.blocks.add(j, b);
        build();
    }

    private void addBlockMenu() {
        commitEditors();
        Sheet.menu(this, "Добавить",
                new Sheet.Opt(R.drawable.ic_note, "Заметка", () -> {
                    item.blocks.add(new Vault.Block(Vault.B_NOTE));
                    build();
                    scroll.postDelayed(() -> {
                        scroll.fullScroll(View.FOCUS_DOWN);
                        if (!editors.isEmpty()) Ui.showKeyboard(editors.get(editors.size() - 1).edit());
                    }, 120);
                }),
                new Sheet.Opt(R.drawable.ic_image, "Фото из галереи", () -> Importer.pickImages(this, REQ_PHOTO, true)),
                new Sheet.Opt(R.drawable.ic_camera, "Снять камерой", () -> Importer.camera(this, REQ_CAMERA)),
                new Sheet.Opt(R.drawable.ic_scan, "Скан документа (обрезка, свет)", () -> {
                    sideBlock = null;
                    Importer.scan(this, REQ_SCAN, 2);
                }),
                new Sheet.Opt(R.drawable.ic_file, "Файл (PDF и любой другой)", () -> Importer.pickFiles(this, REQ_FILE, true)),
                new Sheet.Opt(R.drawable.ic_divider, "Разделитель", () -> {
                    item.blocks.add(new Vault.Block(Vault.B_DIVIDER));
                    build();
                    scroll.postDelayed(() -> scroll.fullScroll(View.FOCUS_DOWN), 120);
                }));
    }

    // ---------- сохранение ----------

    private void commitEditors() {
        for (RichEditor e : editors) e.commit();
    }

    private boolean empty() {
        if (!item.title.trim().isEmpty() && !item.title.equals(item.get("doctype"))) return false;
        for (String k : item.f.keySet())
            if (!k.equals("vtype") && !k.equals("doctype") && !k.equals("style") && !k.equals("c1") && !k.equals("c2")) return false;
        for (Vault.Block b : item.blocks) {
            if (Vault.B_NOTE.equals(b.t) && (b.text == null || b.text.trim().isEmpty())) continue;
            return false;
        }
        return true;
    }

    private void persist() {
        if (!Session.unlocked() || item == null) return;
        commitEditors();
        // пустые заметки не храним
        item.blocks.removeIf(b -> Vault.B_NOTE.equals(b.t) && (b.text == null || b.text.trim().isEmpty()) && item.blocks.size() > 1);
        if (Vault.I_CARD.equals(item.kind) && item.title.trim().isEmpty()) item.title = item.get("bank");
        Vault v = Session.vault();
        if (isNew) {
            if (empty()) return;
            v.items.add(item);
            isNew = false;
        }
        item.updated = System.currentTimeMillis();
        Session.save(this);
    }

    private void done() {
        Ui.hideKeyboard(root);
        persist();
        if (item.title.trim().isEmpty() && empty()) {
            finish();
            return;
        }
        editing = false;
        reveal = false;
        build();
        Ui.toast(this, "Сохранено");
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (editing && !isFinishing()) persist();
    }

    @Override
    public void onBackPressed() {
        if (editing) {
            persist();
            if (!isNew && !getIntent().hasExtra("cat")) {
                editing = false;
                build();
                return;
            }
        }
        finish();
    }

    private void deleteItem() {
        Sheet.confirm(this, "Удалить запись?", "Все заметки, фото и файлы в ней будут удалены. Это нельзя отменить.", "Удалить", true, () -> {
            Session.vault().items.remove(item);
            Session.save(this);
            Session.collectGarbage(this);
            item = null;
            finish();
        });
    }

    // ---------- результаты: фото, камера, сканер, файлы ----------

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (!Session.unlocked() || item == null) return;
        if (req == REQ_CAMERA && res != RESULT_OK) {
            Importer.cleanCamera();
            return;
        }
        if (res != RESULT_OK) return;
        if (req == REQ_EXPORT) {
            if (exporting != null && data != null && data.getData() != null) Importer.export(this, exporting, data.getData());
            return;
        }
        final List<Uri> uris = new ArrayList<>();
        boolean scanner = req == REQ_SCAN || req == REQ_FRONT || req == REQ_BACK;
        if (req == REQ_CAMERA) {
            Uri u = Importer.cameraResult(this);
            if (u != null) uris.add(u);
        } else if (scanner) {
            uris.addAll(Importer.scanResult(data));
        } else {
            uris.addAll(Importer.uris(data));
        }
        if (uris.isEmpty()) return;
        final int base = req >= 100 ? req - 100 : req;
        final String side = sideBlock;
        Ui.toast(this, "Шифрую…");
        Session.WORK.execute(() -> {
            List<Vault.Block> added = new ArrayList<>();
            String err = null;
            try {
                if (base == REQ_SCAN) {
                    added.add(Importer.doc(this, uris.get(0), uris.size() > 1 ? uris.get(1) : null));
                } else if (base == REQ_FRONT || base == REQ_BACK) {
                    Vault.Block d = item.block(side);
                    if (d != null) Importer.setSide(this, d, uris.get(0), base == REQ_FRONT);
                } else {
                    for (Uri u : uris) added.add(base == REQ_FILE ? Importer.file(this, u) : Importer.photo(this, u));
                }
            } catch (Exception e) {
                err = e.getMessage();
            }
            Importer.cleanCamera();
            final String fe = err;
            runOnUiThread(() -> {
                if (!Session.unlocked() || item == null) return;
                if (Vault.I_DOC.equals(item.kind) && base == REQ_SCAN && item.first(Vault.B_DOC) == null && !added.isEmpty()) {
                    item.blocks.add(0, added.remove(0));
                }
                item.blocks.addAll(added);
                if (fe != null) Ui.toast(this, "Ошибка: " + fe);
                persist();
                build();
                if (base != REQ_FRONT && base != REQ_BACK && !Vault.I_DOC.equals(item.kind))
                    scroll.postDelayed(() -> scroll.fullScroll(View.FOCUS_DOWN), 150);
            });
        });
    }
}
