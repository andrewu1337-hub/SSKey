package app.sskey.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

import app.sskey.R;
import app.sskey.core.Session;
import app.sskey.core.Vault;

/** Поиск по названиям, логинам, номерам машин и тексту заметок. Пароли, номера карт и CVV не ищутся. */
public class SearchActivity extends BaseActivity {

    private LinearLayout list;
    private EditText q;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!Session.unlocked()) return;
        LinearLayout page = Ui.vbox(this);
        LinearLayout bar = Ui.hbox(this);
        bar.setPadding(Ui.dp(6), Ui.dp(6), Ui.dp(16), Ui.dp(6));
        bar.addView(Ui.iconBtn(this, R.drawable.ic_back, Th.text, this::finish));
        q = Ui.input(this, "Поиск", null);
        q.setLayoutParams(Ui.lp(0, Ui.WRAP, 1));
        bar.addView(q);
        page.addView(bar);
        ScrollView sv = new ScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        list = Ui.vbox(this);
        list.setPadding(Ui.dp(16), Ui.dp(6), Ui.dp(16), Ui.dp(40));
        sv.addView(list);
        page.addView(sv, Ui.lp(Ui.MATCH, 0, 1));
        setBody(page);
        q.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            public void onTextChanged(CharSequence s, int a, int c, int d) {}
            public void afterTextChanged(Editable s) { search(); }
        });
        Ui.showKeyboard(q);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Session.unlocked() && q != null) search();
    }

    private void search() {
        list.removeAllViews();
        String s = q.getText().toString().trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return;
        Vault v = Session.vault();
        int n = 0;
        for (Vault.Item it : v.recent(Integer.MAX_VALUE)) {
            if (!it.searchText().contains(s)) continue;
            Vault.Category c = v.cat(it.cat);
            LinearLayout row = Ui.hbox(this);
            row.setPadding(Ui.dp(12), Ui.dp(12), Ui.dp(12), Ui.dp(12));
            Ui.bg(row, Th.surface, 16);
            View ic = Vault.I_VEHICLE.equals(it.kind) ? Ui.icon(this, Icons.vehicle(it.get("vtype")), Th.accent, 24)
                    : Icons.view(this, c == null ? "folder" : c.icon, Th.accent, 24);
            row.addView(ic);
            LinearLayout tx = Ui.vbox(this);
            tx.setPadding(Ui.dp(14), 0, 0, 0);
            tx.addView(Ui.oneLine(Ui.text(this, it.title.isEmpty() ? "Без названия" : it.title, 16, Th.text, 600)));
            String snip = snippet(it, s);
            tx.addView(Ui.oneLine(Ui.text(this, (c == null ? "" : c.name) + (snip.isEmpty() ? "" : " · " + snip), 13, Th.text2)));
            row.addView(tx, Ui.lp(0, Ui.WRAP, 1));
            row.setClickable(true);
            row.setOnClickListener(x -> ItemActivity.open(this, it));
            list.addView(row, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 8));
            if (++n >= 100) break;
        }
        if (n == 0) {
            TextView t = Ui.text(this, "Ничего не найдено", 15, Th.text2);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(40), 0, 0);
            list.addView(t);
        }
    }

    static String snippet(Vault.Item it, String q) {
        for (Vault.Block b : it.blocks) {
            if (!Vault.B_NOTE.equals(b.t) || b.text == null) continue;
            String t = RichText.plain(b.text).replace('\n', ' ');
            int i = t.toLowerCase(Locale.ROOT).indexOf(q);
            if (i >= 0) {
                int st = Math.max(0, i - 20);
                return (st > 0 ? "…" : "") + t.substring(st, Math.min(t.length(), i + q.length() + 40));
            }
        }
        if (!it.get("login").isEmpty()) return it.get("login");
        if (!it.get("plate").isEmpty()) return it.get("plate");
        return "";
    }
}
