package io.github.valerio_vaccaro.thprnt;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Copies shared content to a private file, since most of the decoders need one. */
final class Content {
    private static final long MAX_BYTES = 64L * 1024 * 1024;

    private Content() {}

    static File copy(Context c, Uri uri) throws IOException {
        String scheme = uri.getScheme();
        InputStream in;
        if (ContentResolver.SCHEME_FILE.equals(scheme)) {
            File f = new File(uri.getPath()).getCanonicalFile();
            String own = new File(c.getApplicationInfo().dataDir).getCanonicalPath();
            if (f.getPath().startsWith(own + "/")) throw new IOException("Not allowed: " + uri);
            in = new FileInputStream(f);
        } else if (ContentResolver.SCHEME_CONTENT.equals(scheme)) {
            in = c.getContentResolver().openInputStream(uri);
        } else {
            throw new IOException("Unsupported address: " + uri);
        }
        if (in == null) throw new IOException("Cannot open " + uri);
        return copy(c, in);
    }

    static File copy(Context c, InputStream in) throws IOException {
        File f = File.createTempFile("print", null, c.getCacheDir());
        boolean ok = false;
        try {
            OutputStream out = new FileOutputStream(f);
            try {
                byte[] buf = new byte[16384];
                long total = 0;
                for (int n; (n = in.read(buf)) > 0; ) {
                    total += n;
                    if (total > MAX_BYTES) throw new IOException("File is too large to print");
                    out.write(buf, 0, n);
                }
            } finally {
                out.close();
            }
            ok = true;
            return f;
        } finally {
            in.close();
            if (!ok) f.delete();
        }
    }

    static boolean isPdf(File f) throws IOException {
        byte[] head = read(f, 5);
        return new String(head, "ISO-8859-1").equals("%PDF-");
    }

    static byte[] read(File f, int limit) throws IOException {
        InputStream in = new FileInputStream(f);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; out.size() < limit && (n = in.read(buf, 0, Math.min(buf.length, limit - out.size()))) > 0; ) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }
}
