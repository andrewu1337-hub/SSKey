package app.sskey.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.content.ContextWrapper;

import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

/** Проверки ядра: Argon2id по RFC 9106, AES-GCM, хранилище и резервная копия (включая подмену). */
public class CoreTest {

    static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x));
        return s.toString();
    }

    @Test
    public void argon2idRfc9106Vector() {
        byte[] pw = new byte[32], salt = new byte[16], sec = new byte[8], ad = new byte[12];
        Arrays.fill(pw, (byte) 1);
        Arrays.fill(salt, (byte) 2);
        Arrays.fill(sec, (byte) 3);
        Arrays.fill(ad, (byte) 4);
        Argon2Parameters p = new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id).withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withIterations(3).withMemoryAsKB(32).withParallelism(4).withSalt(salt).withSecret(sec).withAdditional(ad).build();
        Argon2BytesGenerator g = new Argon2BytesGenerator();
        g.init(p);
        byte[] out = new byte[32];
        g.generateBytes(pw, out);
        assertEquals("0d640df58d78766c08c037a34a8b53c9d01ef0452d75b65eb52520e96b01e659", hex(out));
        assertEquals("09316115d5cf24ed5a15a31a3ba326e5cf32edc24702987c02b6566f61913cf7",
                hex(Crypto.argon2id("password".getBytes(), "somesalt".getBytes(), 65536, 2, 1)));
    }

    @Test
    public void sealOpenAndTamper() throws Exception {
        byte[] k = Crypto.random(32);
        byte[] ct = Crypto.seal(k, "секрет".getBytes("UTF-8"), Crypto.ascii("a"));
        assertEquals("секрет", new String(Crypto.open(k, ct, Crypto.ascii("a")), "UTF-8"));
        try {
            Crypto.open(k, ct, Crypto.ascii("b"));
            fail("aad");
        } catch (javax.crypto.AEADBadTagException ok) {
        }
        ct[ct.length - 1] ^= 1;
        try {
            Crypto.open(k, ct, Crypto.ascii("a"));
            fail("tamper");
        } catch (javax.crypto.AEADBadTagException ok) {
        }
        // одинаковый текст шифруется по-разному (случайный nonce)
        assertTrue(!Arrays.equals(Crypto.seal(k, new byte[10], null), Crypto.seal(k, new byte[10], null)));
    }

    static Context ctx(File dir) {
        return new ContextWrapper(null) {
            @Override
            public File getFilesDir() {
                return dir;
            }

            @Override
            public Context getApplicationContext() {
                return this;
            }
        };
    }

    @Test
    public void vaultBackupRoundTrip() throws Exception {
        File d1 = Files.createTempDirectory("sk1").toFile(), d2 = Files.createTempDirectory("sk2").toFile();
        Context a = ctx(d1), b = ctx(d2);
        Vault v = Vault.createDefault();
        Vault.Item it = v.newItem(v.cat(Vault.K_PASS));
        it.title = "Gmail";
        it.set("password", "p@ss");
        v.items.add(it);
        char[] master = "correct horse battery".toCharArray();
        byte[] dek = VaultStore.create(a, master, v.toJson());
        String blob = VaultStore.putBlob(a, dek, "фото".getBytes("UTF-8"));
        assertArrayEquals(dek, VaultStore.unlockMaster(a, master));
        try {
            VaultStore.unlockMaster(a, "wrong password!".toCharArray());
            fail("wrong master accepted");
        } catch (VaultStore.WrongSecret ok) {
        }

        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        Backup.write(a, bo, dek);
        byte[] file = bo.toByteArray();
        // в файле копии нет открытого текста
        String raw = new String(file, "ISO-8859-1");
        assertTrue(!raw.contains("Gmail") && !raw.contains("p@ss"));

        byte[] dek2 = Backup.restore(b, new ByteArrayInputStream(file), master);
        assertArrayEquals(dek, dek2);
        Vault r = Vault.fromJson(VaultStore.loadData(b, dek2));
        assertEquals("p@ss", r.items.get(0).get("password"));
        assertEquals("фото", new String(VaultStore.getBlob(b, dek2, blob), "UTF-8"));

        // неверный пароль
        try {
            Backup.restore(b, new ByteArrayInputStream(file), "nope nope nope".toCharArray());
            fail("wrong master on restore");
        } catch (VaultStore.WrongSecret ok) {
        }
        // любой изменённый байт после заголовка — отказ
        for (int pos : new int[]{file.length / 2, file.length - 40, file.length - 2}) {
            byte[] bad = file.clone();
            bad[pos] ^= 0x20;
            try {
                Backup.restore(b, new ByteArrayInputStream(bad), master);
                fail("tampered backup accepted at " + pos);
            } catch (Exception ok) {
                assertTrue(!(ok instanceof VaultStore.WrongSecret));
            }
        }
        // данные на втором «телефоне» не тронуты неудачными попытками
        assertNotNull(VaultStore.loadData(b, dek2));
    }

    @Test
    public void vaultJsonRoundTrip() throws Exception {
        Vault v = Vault.createDefault();
        Vault.Item it = v.newItem(v.cat(Vault.K_AUTO));
        it.title = "Fiat Ducato";
        it.set("vtype", "camper");
        it.set("plate", "V-123-AB");
        Vault.Block n = new Vault.Block(Vault.B_NOTE);
        n.text = "ТО";
        n.spans = "[[\"b\",0,2,0]]";
        it.blocks.add(n);
        v.items.add(it);
        Vault r = Vault.fromJson(v.toJson());
        assertEquals(7, r.cats.size());
        assertEquals("camper", r.items.get(0).get("vtype"));
        assertEquals("[[\"b\",0,2,0]]", r.items.get(0).blocks.get(0).spans);
        assertTrue(r.items.get(0).searchText().contains("v-123-ab"));
        assertTrue(!r.items.get(0).searchText().contains("p@ss"));
    }

    @Test
    public void blobIdsAreValidated() {
        assertTrue(VaultStore.isBlobId(VaultStore.newBlobId()));
        assertTrue(!VaultStore.isBlobId("../../shared_prefs/x"));
        assertTrue(!VaultStore.isBlobId("ABC"));
    }
}
