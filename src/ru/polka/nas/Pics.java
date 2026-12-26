package ru.polka.nas;

import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.media.ExifInterface;
import android.net.*;
import android.os.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.Semaphore;
import org.json.*;

/** Pictures made on the phone: first pages of PDF files, pictures of the phone gallery, turned and cropped copies. */
final class Pics {
    private static final Semaphore one = new Semaphore(1);
    static byte[] jpeg(Bitmap b, int q) { ByteArrayOutputStream o = new ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, q, o); return o.toByteArray(); }

    /** The whole file has to come for its first page, so over mobile data only small ones are asked for. */
    static File pdf(Context c, Syno s, File dir, String path, String time, long size, final boolean big) throws Exception {
        final long max = big ? 60000000L : ((ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE)).isActiveNetworkMetered() ? 1500000L : 20000000L; if (size > max) throw new IOException("BIG");
        File f = Thumbs.file(s, dir, "pdf", big ? "b" : "s", time, path); if (f.length() > 0) return f; File skip = new File(f.getPath() + ".no"); if (skip.exists()) throw new IOException("NOT_IMAGE"); one.acquire();
        File t = null; try { if (f.length() > 0) return f; t = File.createTempFile("pdf", null, c.getCacheDir()); OutputStream o = new FileOutputStream(t); try { s.download(path, o, new Syno.Progress() { public void at(long d) throws IOException { if (d > max) throw new IOException("BIG"); } }); } finally { o.close(); }
            dir.mkdirs(); ParcelFileDescriptor d = ParcelFileDescriptor.open(t, ParcelFileDescriptor.MODE_READ_ONLY); PdfRenderer r; try { r = new PdfRenderer(d); } catch (Exception e) { d.close(); skip.createNewFile(); throw new IOException("NOT_IMAGE"); } // damaged or under a password
            Bitmap b; try { PdfRenderer.Page p = r.openPage(0); try { int w = big ? 1400 : 360, h = Math.max(1, Math.min(w * 2, Math.round((float) w * p.getHeight() / Math.max(1, p.getWidth())))); b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); b.eraseColor(Color.WHITE); p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); } finally { p.close(); } } finally { r.close(); }
            Thumbs.write(f, new ByteArrayInputStream(jpeg(b, 80))); b.recycle(); return f;
        } finally { one.release(); if (t != null) t.delete(); }
    }

    static Uri media(long id, boolean video) { return ContentUris.withAppendedId(Uri.parse("content://media/external/" + (video ? "video" : "images") + "/media"), id); }
    /** What the phone gallery has got lately. Times are the wall clock, as in Photos. */
    static JSONArray recent(Context c, int days) throws Exception {
        if (!Backup.allowed(c)) throw new IOException("PERMISSION"); long from = System.currentTimeMillis() - days * 86400000L; JSONArray l = new JSONArray();
        Cursor q = c.getContentResolver().query(Uri.parse("content://media/external/file"), new String[] { "_id", "_display_name", "_size", "date_modified", "datetaken", "media_type" }, "media_type IN (1,3) AND date_modified>? AND relative_path LIKE 'DCIM/%'", new String[] { String.valueOf(from / 1000) }, "date_modified DESC");
        if (q != null) try { while (q.moveToNext() && l.length() < 5000) { long t = q.isNull(4) || q.getLong(4) <= 0 ? q.getLong(3) * 1000 : q.getLong(4); if (t < from) continue; l.put(new JSONArray().put(q.getLong(0)).put(q.getString(1)).put(q.getLong(2)).put(t).put(q.getInt(5) == 3)); } } finally { q.close(); }
        return l;
    }
    /** A picture of the gallery no larger than px. */
    static byte[] phone(Context c, long id, boolean video, int px) throws Exception {
        Uri u = media(id, video); Bitmap b = null;
        if (video || px <= 512) try { Class<?> z = Class.forName("android.util.Size"); b = (Bitmap) ContentResolver.class.getMethod("loadThumbnail", Uri.class, z, CancellationSignal.class).invoke(c.getContentResolver(), u, z.getConstructor(int.class, int.class).newInstance(px, px), null); } catch (Exception e) { }
        if (b == null) { if (video) throw new FileNotFoundException(); InputStream i = c.getContentResolver().openInputStream(u); if (i == null) throw new FileNotFoundException(); File t = File.createTempFile("ph", null, c.getCacheDir()); try { copy(i, new FileOutputStream(t)); b = read(t, px); } finally { t.delete(); } }
        return jpeg(b, 85);
    }
    static void copy(InputStream i, OutputStream o) throws IOException { try { try { byte[] b = new byte[65536]; int n; while ((n = i.read(b)) > 0) o.write(b, 0, n); } finally { o.close(); } } finally { i.close(); } }
    /** Decoded, upright, its longer side about max. */
    static Bitmap read(File f, int max) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeFile(f.getPath(), o); if (o.outWidth <= 0) throw new IOException("NOT_IMAGE"); int s = 1; while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= max) s *= 2; while ((long) (o.outWidth / s) * (o.outHeight / s) > 26000000L) s *= 2; o.inSampleSize = s; o.inJustDecodeBounds = false;
        Bitmap b = BitmapFactory.decodeFile(f.getPath(), o); if (b == null) throw new IOException("NOT_IMAGE"); int r = 0; if ("image/jpeg".equals(o.outMimeType)) try { int x = new ExifInterface(f.getPath()).getAttributeInt("Orientation", 1); r = x == 6 ? 90 : x == 3 ? 180 : x == 8 ? 270 : 0; } catch (IOException e) { }
        if (r == 0) return b; Matrix m = new Matrix(); m.postRotate(r); Bitmap t = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true); if (t != b) b.recycle(); return t;
    }
    private static final String[] TAGS = { "DateTime", "DateTimeOriginal", "DateTimeDigitized", "SubSecTime", "SubSecTimeOriginal", "OffsetTime", "OffsetTimeOriginal", "Make", "Model", "LensModel", "LensMake", "FNumber", "ExposureTime", "ISOSpeedRatings", "PhotographicSensitivity", "FocalLength", "FocalLengthIn35mmFilm", "Flash", "WhiteBalance", "ExposureProgram", "MeteringMode", "ExposureBiasValue", "GPSLatitude", "GPSLatitudeRef", "GPSLongitude", "GPSLongitudeRef", "GPSAltitude", "GPSAltitudeRef", "GPSTimeStamp", "GPSDateStamp", "GPSProcessingMethod" };
    /** Turns by quarters clockwise, then cuts by fractions of the turned picture. The date, the camera and the place go over to the copy. */
    static File edit(File src, int turn, double[] cut, File to) throws IOException {
        try { Bitmap b = read(src, 100000); turn = ((turn % 4) + 4) % 4;
            if (turn > 0) { Matrix m = new Matrix(); m.postRotate(turn * 90); Bitmap t = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true); if (t != b) b.recycle(); b = t; }
            int W = b.getWidth(), H = b.getHeight(), x = (int) Math.round(cut[0] * W), y = (int) Math.round(cut[1] * H), w = (int) Math.round(cut[2] * W) - x, h = (int) Math.round(cut[3] * H) - y; x = Math.max(0, Math.min(W - 1, x)); y = Math.max(0, Math.min(H - 1, y)); w = Math.max(1, Math.min(W - x, w)); h = Math.max(1, Math.min(H - y, h));
            if (w < W || h < H) { Bitmap t = Bitmap.createBitmap(b, x, y, w, h); if (t != b) b.recycle(); b = t; }
            to.getParentFile().mkdirs(); OutputStream o = new BufferedOutputStream(new FileOutputStream(to)); try { if (!b.compress(Bitmap.CompressFormat.JPEG, 94, o)) throw new IOException("STORAGE"); } finally { o.close(); } b.recycle();
            try { ExifInterface a = new ExifInterface(src.getPath()), z = new ExifInterface(to.getPath()); boolean any = false; for (String k : TAGS) { String v = a.getAttribute(k); if (v != null) { z.setAttribute(k, v); any = true; } } if (any) { z.setAttribute("Orientation", "1"); z.saveAttributes(); } } catch (IOException e) { /* no such data in the picture */ } catch (RuntimeException e) { }
            return to;
        } catch (OutOfMemoryError e) { throw new IOException("BIG"); }
    }
}
