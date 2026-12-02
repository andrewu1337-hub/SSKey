package app.sskey.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import app.sskey.R;
import app.sskey.core.Session;
import app.sskey.core.Vault;

/** Список записей в категории. Вид зависит от категории: авто, карты стопкой, документы, пароли, фото сеткой. */
public class CategoryActivity extends BaseActivity {

    public static final String FAV = "_fav", RECENT = "_recent";
    static final int REQ_FILES = 31, REQ_PHOTOS = 32;

    private String catId;
    private Vault.Category cat;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        catId = getIntent().getStringExtra("cat");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Session.unlocked()) build();
    }

    private String title() {
        if (FAV.equals(catId)) return "Избранное";
        if (RECENT.equals(catId)) return "Недавние";
        return cat == null ? "" : cat.name;
    }

    private void build() {
        Vault v = Session.vault();
        cat = v.cat(catId);
        boolean special = FAV.equals(catId) || RECENT.equals(catId);
        if (cat == null && !special) {
            finish();
            return;
        }
        LinearLayout page = Ui.vbox(this);
        View add = special ? null : Ui.iconBtn(this, R.drawable.ic_plus, Th.text, this::add);
        page.addView(add == null ? Ui.topBar(this, R.drawable.ic_back, this::finish, "")
                : Ui.topBar(this, R.drawable.ic_back, this::finish, "", add));
        ScrollView sv = new ScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setVerticalScrollBarEnabled(false);
        list = Ui.vbox(this);
        list.setPadding(Ui.dp(16), 0, Ui.dp(16), Ui.dp(40));
        sv.addView(list);
        page.addView(sv, Ui.lp(Ui.MATCH, 0, 1));
        setBody(page);

        LinearLayout head = Ui.hbox(this);
        head.setPadding(Ui.dp(2), Ui.dp(2), 0, Ui.dp(14));
        if (cat != null) {
            int hc = Th.catColor(cat);
            android.widget.FrameLayout hb = new android.widget.FrameLayout(this);
            hb.setBackground(Ui.round(Th.soft(hc), 12));
            hb.addView(Icons.view(this, cat.icon, hc, 22), Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
            head.addView(hb, Ui.lp(Ui.dp(40), Ui.dp(40)));
            head.addView(Ui.space(this, 0), Ui.lp(Ui.dp(12), 1));
        }
        TextView t = Ui.oneLine(Ui.title(this, title()));
        head.addView(t, Ui.lp(0, Ui.WRAP, 1));
        list.addView(head);

        List<Vault.Item> items = FAV.equals(catId) ? v.favorites() : RECENT.equals(catId) ? v.recent(30) : v.itemsIn(catId);
        if (items.isEmpty()) {
            empty();
            return;
        }
        String kind = cat == null ? "" : cat.kind;
        if (Vault.K_CARDS.equals(kind)) cards(items);
        else if (Vault.K_DOCS.equals(kind)) docs(items);
        else if (Vault.K_PHOTOS.equals(kind)) photos(items);
        else {
            int i = 0;
            for (Vault.Item it : items) {
                View r = row(v, it);
                list.addView(r, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 8));
                Ui.fadeIn(r, Math.min(20L * i++, 300));
            }
        }
    }

    private void empty() {
        LinearLayout e = Ui.vbox(this);
        e.setGravity(Gravity.CENTER_HORIZONTAL);
        e.setPadding(0, Ui.dp(60), 0, 0);
        View ic = cat != null ? Icons.view(this, cat.icon, Th.text3, 56)
                : Ui.icon(this, FAV.equals(catId) ? R.drawable.ic_star : R.drawable.ic_clock, Th.text3, 56);
        e.addView(ic);
        TextView t = Ui.text(this, "Пока пусто", 18, Th.text, 600);
        t.setPadding(0, Ui.dp(16), 0, Ui.dp(6));
        e.addView(t);
        String hint = FAV.equals(catId) ? "Нажми ☆ на любой записи, и она появится здесь" : RECENT.equals(catId) ? "" : "Нажми +, чтобы добавить";
        e.addView(Ui.text(this, hint, 15, Th.text2));
        if (cat != null) {
            e.addView(Ui.space(this, 24));
            TextView b = Ui.button(this, "Добавить", Ui.PRIMARY, this::add);
            e.addView(b, Ui.lp(Ui.dp(200), Ui.WRAP));
        }
        list.addView(e);
    }

    // ---------- строки ----------

    private View row(Vault v, Vault.Item it) {
        LinearLayout row = Ui.hbox(this);
        row.setPadding(Ui.dp(12), Ui.dp(12), Ui.dp(14), Ui.dp(12));
        row.setMinimumHeight(Ui.dp(68));
        Ui.bg(row, Th.surface, 18);
        Vault.Category c = v.cat(it.cat);

        FrameLayout ib = new FrameLayout(this);
        int cc = Th.catColor(c);
        ib.setBackground(Ui.round(Th.soft(cc), 14));
        String sub;
        View right = null;
        switch (it.kind) {
            case Vault.I_VEHICLE: {
                ib.addView(Ui.icon(this, Icons.vehicle(it.get("vtype")), cc, 28), Ui.flp(Ui.dp(28), Ui.dp(28), Gravity.CENTER));
                sub = Icons.vehicleName(it.get("vtype"));
                LinearLayout r = Ui.vbox(this);
                r.setGravity(Gravity.END);
                if (!it.get("year").isEmpty()) {
                    TextView y = Ui.text(this, it.get("year"), 14, Th.text2, 500);
                    y.setGravity(Gravity.END);
                    r.addView(y);
                }
                LinearLayout pl = Ui.hbox(this);
                pl.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                if (!it.get("plate").isEmpty()) pl.addView(Pickers.plate(this, it.get("plate"), it.get("cc")));
                if (!it.get("cc").isEmpty()) {
                    TextView f = Ui.text(this, Icons.flag(it.get("cc")), 18, Th.text);
                    f.setPadding(Ui.dp(6), 0, 0, 0);
                    pl.addView(f);
                }
                r.addView(pl, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 4, 0, 0));
                right = r;
                break;
            }
            case Vault.I_PASS: {
                String l = it.title.isEmpty() ? "?" : it.title.substring(0, 1).toUpperCase();
                TextView av = Ui.text(this, l, 18, Th.onAccent, 700);
                av.setGravity(Gravity.CENTER);
                ib.setBackground(Ui.round(letterColor(it.title), 14));
                ib.addView(av, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
                sub = it.get("login");
                if (!it.get("password").isEmpty())
                    right = Ui.iconBtn(this, R.drawable.ic_copy, Th.text2, () -> Clip.copy(this, "Пароль", it.get("password")));
                break;
            }
            case Vault.I_CARD: {
                ib.addView(Ui.icon(this, R.drawable.ic_card, cc, 24), Ui.flp(Ui.dp(24), Ui.dp(24), Gravity.CENTER));
                sub = BankCardView.masked(it.get("number"));
                break;
            }
            case Vault.I_FILE: {
                Vault.Block f = it.first(Vault.B_FILE);
                ib.addView(Ui.icon(this, R.drawable.ic_file, cc, 24), Ui.flp(Ui.dp(24), Ui.dp(24), Gravity.CENTER));
                sub = f == null ? summary(it) : ext(f.name) + " · " + Ui.size(f.size);
                break;
            }
            case Vault.I_NOTE: {
                ib.addView(Ui.icon(this, R.drawable.ic_note, cc, 24), Ui.flp(Ui.dp(24), Ui.dp(24), Gravity.CENTER));
                Vault.Block n = it.first(Vault.B_NOTE);
                List<String> lines = n == null ? new ArrayList<>() : RichText.lines(n.text);
                sub = lines.isEmpty() ? Ui.date(it.updated, false) : lines.get(0);
                break;
            }
            default: {
                View icv = c == null ? Ui.icon(this, R.drawable.ic_folder, cc, 24) : Icons.view(this, c.icon, cc, 24);
                ib.addView(icv, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
                sub = summary(it);
            }
        }
        // фото-миниатюра вместо иконки, если есть
        Vault.Block ph = it.first(Vault.B_PHOTO);
        if (ph == null) ph = it.first(Vault.B_DOC);
        if (ph != null && ph.thumb != null && !Vault.I_VEHICLE.equals(it.kind) && !Vault.I_PASS.equals(it.kind)) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ib.removeAllViews();
            ib.addView(iv, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
            Ui.clip(ib, 14);
            Images.into(iv, ph.thumb, 200);
        }
        row.addView(ib, Ui.lp(Ui.dp(48), Ui.dp(48)));

        LinearLayout tx = Ui.vbox(this);
        tx.setPadding(Ui.dp(14), 0, Ui.dp(8), 0);
        LinearLayout tl = Ui.hbox(this);
        tl.addView(Ui.oneLine(Ui.text(this, it.title.isEmpty() ? "Без названия" : it.title, 16, Th.text, 600)), Ui.lp(0, Ui.WRAP, 1));
        tx.addView(tl);
        if (it.fav) tl.addView(Ui.icon(this, R.drawable.ic_star_fill, Th.accent, 14));
        if (sub != null && !sub.isEmpty()) {
            TextView s = Ui.oneLine(Ui.text(this, sub, 13, Th.text2));
            s.setPadding(0, Ui.dp(3), 0, 0);
            tx.addView(s);
        }
        if ((FAV.equals(catId) || RECENT.equals(catId)) && c != null) {
            TextView s = Ui.oneLine(Ui.text(this, c.name, 12, Th.text3));
            tx.addView(s);
        }
        row.addView(tx, Ui.lp(0, Ui.WRAP, 1));
        if (right != null) row.addView(right);
        row.setClickable(true);
        Ui.press(row);
        row.setOnClickListener(x -> ItemActivity.open(this, it));
        row.setOnLongClickListener(x -> {
            itemMenu(it);
            return true;
        });
        return row;
    }

    /** Меню записи по долгому нажатию: открыть, изменить, избранное, удалить. */
    void itemMenu(Vault.Item it) {
        Sheet.menu(this, it.title.isEmpty() ? "Запись" : it.title,
                new Sheet.Opt(R.drawable.ic_open, "Открыть", () -> ItemActivity.open(this, it)),
                new Sheet.Opt(R.drawable.ic_edit, "Изменить", () ->
                        startActivity(new Intent(this, ItemActivity.class).putExtra("item", it.id).putExtra("edit", true))),
                new Sheet.Opt(it.fav ? R.drawable.ic_star_fill : R.drawable.ic_star, it.fav ? "Убрать из избранного" : "В избранное", () -> {
                    it.fav = !it.fav;
                    Session.save(this);
                    build();
                }),
                new Sheet.Opt(R.drawable.ic_trash, "Удалить", true, () -> Sheet.confirm(this,
                        "Удалить «" + (it.title.isEmpty() ? "запись" : it.title) + "»?",
                        "Все заметки, фото и файлы в ней будут удалены. Это нельзя отменить.", "Удалить", true, () -> {
                            Session.vault().items.remove(it);
                            Session.save(this);
                            Session.collectGarbage(this);
                            build();
                            Ui.toast(this, "Удалено");
                        })));
    }

    static String ext(String name) {
        if (name == null) return "Файл";
        int d = name.lastIndexOf('.');
        return d >= 0 && d < name.length() - 1 ? name.substring(d + 1).toUpperCase() : "Файл";
    }

    static String summary(Vault.Item it) {
        List<String> parts = new ArrayList<>();
        int notes = it.count(Vault.B_NOTE), photos = it.count(Vault.B_PHOTO), files = it.count(Vault.B_FILE), docs = it.count(Vault.B_DOC);
        if (docs > 0) parts.add(Ui.plural(docs, "документ", "документа", "документов"));
        if (photos > 0) parts.add(Ui.plural(photos, "фото", "фото", "фото"));
        if (files > 0) parts.add(Ui.plural(files, "файл", "файла", "файлов"));
        if (notes > 0) parts.add(Ui.plural(notes, "заметка", "заметки", "заметок"));
        return String.join(" · ", parts);
    }

    static int letterColor(String s) {
        int[] cols = {0xFFC8925A, 0xFF64D2FF, 0xFF32D74B, 0xFFFF9F0A, 0xFFBF5AF2, 0xFFFF6FAE, 0xFF0A84FF, 0xFFFFD60A};
        return cols[Math.abs((s == null ? 0 : s.hashCode()) % cols.length)];
    }

    // ---------- карты стопкой ----------

    private void cards(List<Vault.Item> items) {
        FrameLayout stack = new FrameLayout(this);
        int w = getResources().getDisplayMetrics().widthPixels - Ui.dp(32);
        int h = Math.round(w / 1.586f);
        int step = Math.round(h * 0.36f);
        for (int i = 0; i < items.size(); i++) {
            Vault.Item it = items.get(i);
            BankCardView cv = new BankCardView(this);
            cv.set(it, false);
            cv.setElevation(Ui.dp(2 + i));
            FrameLayout.LayoutParams p = Ui.flp(Ui.MATCH, h, Gravity.TOP);
            p.topMargin = i * step;
            stack.addView(cv, p);
            cv.setClickable(true);
            Ui.press(cv);
            cv.setOnClickListener(x -> ItemActivity.open(this, it));
            cv.setOnLongClickListener(x -> {
                itemMenu(it);
                return true;
            });
            cv.setTranslationY(Ui.dp(30));
            cv.setAlpha(0f);
            cv.animate().translationY(0).alpha(1f).setStartDelay(50L * i).setDuration(300).start();
        }
        list.addView(stack, Ui.lp(Ui.MATCH, (items.size() - 1) * step + h));
    }

    // ---------- документы крупно, как в «Дії» ----------

    private void docs(List<Vault.Item> items) {
        int i = 0;
        for (Vault.Item it : items) {
            Vault.Block d = it.first(Vault.B_DOC);
            LinearLayout card = Ui.vbox(this);
            FrameLayout img = new FrameLayout(this);
            img.setBackground(Ui.round(Th.surface2, 18));
            Ui.clip(img, 18);
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.addView(iv, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
            if (d != null && d.thumb != null) Images.into(iv, d.thumb, 900);
            else img.addView(Ui.icon(this, R.drawable.ic_doc, Th.text3, 48), Ui.flp(Ui.dp(48), Ui.dp(48), Gravity.CENTER));
            int w = getResources().getDisplayMetrics().widthPixels - Ui.dp(32);
            card.addView(img, Ui.lp(Ui.MATCH, Math.round(w / 1.586f)));
            LinearLayout tl = Ui.hbox(this);
            tl.setPadding(Ui.dp(4), Ui.dp(10), Ui.dp(4), 0);
            LinearLayout tx = Ui.vbox(this);
            tx.addView(Ui.oneLine(Ui.text(this, it.title.isEmpty() ? "Документ" : it.title, 16, Th.text, 600)));
            String sub = it.get("doctype");
            if (!it.get("exp").isEmpty()) sub = (sub.isEmpty() ? "" : sub + " · ") + "до " + it.get("exp");
            if (!sub.isEmpty()) tx.addView(Ui.oneLine(Ui.text(this, sub, 13, Th.text2)));
            tl.addView(tx, Ui.lp(0, Ui.WRAP, 1));
            if (!it.get("cc").isEmpty()) tl.addView(Ui.text(this, Icons.flag(it.get("cc")), 20, Th.text));
            tl.addView(Ui.iconBtn(this, R.drawable.ic_more, Th.text2, () -> itemMenu(it)));
            card.addView(tl);
            img.setClickable(true);
            Ui.press(img);
            img.setOnClickListener(x -> {
                if (d != null && d.blob != null) DocViewerActivity.open(this, it, d);
                else ItemActivity.open(this, it);
            });
            img.setOnLongClickListener(x -> {
                itemMenu(it);
                return true;
            });
            list.addView(card, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 20));
            Ui.fadeIn(card, 40L * i++);
        }
    }

    // ---------- фото сеткой ----------

    private void photos(List<Vault.Item> items) {
        int cols = 3;
        int gap = Ui.dp(4);
        int w = (getResources().getDisplayMetrics().widthPixels - Ui.dp(32) - gap * (cols - 1)) / cols;
        LinearLayout row = null;
        for (int i = 0; i < items.size(); i++) {
            if (i % cols == 0) {
                row = Ui.hbox(this);
                list.addView(row, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 4));
            }
            Vault.Item it = items.get(i);
            Vault.Block ph = it.first(Vault.B_PHOTO);
            FrameLayout cell = new FrameLayout(this);
            cell.setBackground(Ui.round(Th.surface2, 10));
            Ui.clip(cell, 10);
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cell.addView(iv, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
            if (ph != null && ph.thumb != null) Images.into(iv, ph.thumb, 400);
            LinearLayout.LayoutParams p = Ui.lp(w, w);
            if (i % cols != 0) p.leftMargin = gap;
            row.addView(cell, p);
            cell.setClickable(true);
            cell.setOnClickListener(x -> ItemActivity.open(this, it));
            cell.setOnLongClickListener(x -> {
                itemMenu(it);
                return true;
            });
        }
    }

    // ---------- добавление ----------

    private void add() {
        if (cat == null) return;
        switch (cat.kind) {
            case Vault.K_AUTO:
                Pickers.vehicle(this, null, vt -> startActivity(ItemActivity.create(this, cat.id).putExtra("vtype", vt)));
                break;
            case Vault.K_FILES:
                Importer.pickFiles(this, REQ_FILES, true);
                break;
            case Vault.K_PHOTOS:
                Sheet.menu(this, "Добавить фото",
                        new Sheet.Opt(R.drawable.ic_image, "Из галереи", () -> Importer.pickImages(this, REQ_PHOTOS, true)),
                        new Sheet.Opt(R.drawable.ic_camera, "Снять камерой", () -> Importer.camera(this, REQ_PHOTOS + 1)));
                break;
            case Vault.K_DOCS:
                docType(t -> startActivity(ItemActivity.create(this, cat.id).putExtra("doctype", t)));
                break;
            default:
                startActivity(ItemActivity.create(this, cat.id));
        }
    }

    static final String[] DOC_TYPES = {"Водительские права", "Паспорт", "ID-карта", "Вид на жительство",
            "Страховка", "Медицинский полис", "Свидетельство", "Диплом", "Другое"};

    void docType(java.util.function.Consumer<String> pick) {
        Sheet.Opt[] o = new Sheet.Opt[DOC_TYPES.length];
        for (int i = 0; i < DOC_TYPES.length; i++) {
            String t = DOC_TYPES[i];
            o[i] = new Sheet.Opt(R.drawable.ic_doc, t, () -> pick.accept(t));
        }
        Sheet.menu(this, "Какой документ?", o);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || !Session.unlocked()) {
            if (req == REQ_PHOTOS + 1) Importer.cleanCamera();
            return;
        }
        List<Uri> uris;
        if (req == REQ_PHOTOS + 1) {
            Uri u = Importer.cameraResult(this);
            uris = new ArrayList<>();
            if (u != null) uris.add(u);
        } else uris = Importer.uris(data);
        if (uris.isEmpty()) return;
        final boolean files = req == REQ_FILES;
        Ui.toast(this, "Шифрую…");
        Session.WORK.execute(() -> {
            int ok = 0;
            String err = null;
            for (Uri u : uris) {
                try {
                    Vault.Block b = files ? Importer.file(this, u) : Importer.photo(this, u);
                    runOnUiThread(() -> {
                        if (!Session.unlocked()) return;
                        Vault v = Session.vault();
                        Vault.Item it = v.newItem(cat);
                        it.title = files ? b.name : "Фото " + Ui.date(System.currentTimeMillis(), true);
                        it.blocks.add(b);
                        v.items.add(it);
                    });
                    ok++;
                } catch (Exception e) {
                    err = e.getMessage();
                }
            }
            Importer.cleanCamera();
            final int fok = ok;
            final String ferr = err;
            runOnUiThread(() -> {
                if (!Session.unlocked()) return;
                Session.save(this);
                build();
                Ui.toast(this, ferr != null ? "Ошибка: " + ferr : "Добавлено: " + fok);
            });
        });
    }
}
