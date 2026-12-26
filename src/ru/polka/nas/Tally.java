package ru.polka.nas;

import java.util.*;

/** Words and numbers for the progress in the notification and the widget. No Android classes here, so it is tested on a plain JVM. */
final class Tally {
    static final class In { int up, upAll, down, downAll, photo, photoAll, photoBad, bad; boolean backup, again; long done, size; String name = "", other = ""; }
    static final class Out { String title, text, chip; int pc; boolean down, end; }
    private final ArrayDeque<long[]> past = new ArrayDeque<long[]>();

    static String size(double b) { String[] u = { "Б", "КБ", "МБ", "ГБ", "ТБ" }; int i = 0; while (b >= 1024 && i < 4) { b /= 1024; i++; } return String.format(new Locale("ru"), b < 10 && i > 0 ? "%.1f " : "%.0f ", b) + u[i]; }
    static String left(long s) { return s < 60 ? "меньше минуты" : s < 3600 ? (s + 30) / 60 + " мин" : s / 3600 + " ч " + s % 3600 / 60 + " мин"; }
    static String files(int n) { int a = n % 10, b = n % 100; return n + " " + (a == 1 && b != 11 ? "файл" : a >= 2 && a <= 4 && (b < 12 || b > 14) ? "файла" : "файлов"); }

    Out say(In i, long now) {
        Out o = new Out(); o.down = i.downAll > 0 && i.upAll == 0; int all = i.upAll + i.downAll, n = i.up + i.down; boolean photos = i.backup && all == 0;
        if (photos) o.title = i.photoAll == 0 ? "Ищем новые фото" : "Фото на NAS: " + Math.min(i.photo + 1, i.photoAll) + " из " + i.photoAll;
        else if (all > 0) o.title = (i.downAll == 0 ? "Загрузка на NAS: " : i.upAll == 0 ? "Скачивание: " : "Передача: ") + Math.min(n + 1, all) + " из " + all;
        else o.title = i.other.length() > 0 ? i.other : "Polka работает";
        if (!past.isEmpty() && (i.done < past.getLast()[1] || now - past.getLast()[0] > 10000)) past.clear(); // another batch, a file from the start again or a long sleep
        past.add(new long[] { now, i.done }); while (past.size() > 2 && now - past.getFirst()[0] > 12000) past.removeFirst();
        long span = now - past.getFirst()[0]; double v = span >= 2500 ? (i.done - past.getFirst()[1]) * 1000.0 / span : 0; List<String> t = new ArrayList<String>();
        if (i.again) t.add("ждём сеть"); else if (v >= 1024) { t.add(size(v) + "/с"); if (i.size > i.done && span >= 5000) t.add("осталось " + left((long) ((i.size - i.done) / v))); }
        if (i.name.length() > 0) t.add(i.name); if (i.bad > 0) t.add("не вышло: " + i.bad);
        StringBuilder b = new StringBuilder(); for (String x : t) b.append(b.length() > 0 ? ", " : "").append(x); o.text = b.length() == 0 ? b.toString() : Character.toUpperCase(b.charAt(0)) + b.substring(1);
        o.pc = i.size > 0 ? (int) Math.max(0, Math.min(100, i.done * 100 / i.size)) : photos && i.photoAll > 0 ? i.photo * 100 / i.photoAll : -1; o.chip = o.pc < 0 ? "" : o.pc + " %"; return o;
    }
    /** The last second or two: the bar is full. Null when there is nothing to be glad of. */
    static Out done(In i, boolean stopped) { String[] e = end(i, stopped); if (e == null || i.bad + i.photoBad > 0) return null; Out o = new Out(); o.title = e[0]; o.text = e[1]; o.chip = "Готово"; o.pc = 100; o.end = true; o.down = i.downAll > 0 && i.upAll == 0; return o; }
    /** What to leave in the shade when all is over; null when there is nothing worth telling. */
    static String[] end(In i, boolean stopped) {
        if (stopped) return null; List<String> t = new ArrayList<String>(); boolean bad = i.bad > 0 || i.photoBad > 0;
        int good = i.up + i.down; if (good > 0) t.add(i.downAll == 0 ? "На NAS: " + files(good) : i.upAll == 0 ? "Скачано: " + files(good) : "Передано: " + files(good));
        if (i.photo > 0) t.add("Фото и видео: " + files(i.photo)); if (bad) t.add("Не вышло: " + (i.bad + i.photoBad)); if (t.isEmpty()) return null;
        StringBuilder b = new StringBuilder(); for (String x : t) b.append(b.length() > 0 ? ", " : "").append(b.length() > 0 ? x.substring(0, 1).toLowerCase(new Locale("ru")) + x.substring(1) : x);
        return new String[] { bad ? "Передано не всё" : "Передача закончена", b.toString() };
    }
}
