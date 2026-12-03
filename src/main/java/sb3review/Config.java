package sb3review;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Flattens application.yml and application.properties into dotted keys: {key, value, line}. */
final class Config {
    private Config() {}

    static List<String[]> flatten(Src s) {
        return s.rel.toLowerCase().endsWith(".properties") ? props(s) : yaml(s);
    }

    private static List<String[]> props(Src s) {
        List<String[]> out = new ArrayList<>();
        for (int i = 0; i < s.raw.size(); i++) {
            String l = s.raw.get(i).trim();
            if (l.isEmpty() || l.startsWith("#") || l.startsWith("!")) continue;
            int eq = l.indexOf('=');
            int co = l.indexOf(':');
            int at = eq < 0 ? co : (co < 0 ? eq : Math.min(eq, co));
            if (at <= 0) continue;
            out.add(new String[] {l.substring(0, at).trim(), l.substring(at + 1).trim(), String.valueOf(i + 1)});
        }
        return out;
    }

    private static final Pattern KEY = Pattern.compile("^(\\s*)(\"[^\"]+\"|'[^']+'|[^\\s:#\\-][^:]*?)\\s*:(?:\\s+(.*))?$");

    private static List<String[]> yaml(Src s) {
        List<String[]> out = new ArrayList<>();
        List<int[]> indents = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        for (int i = 0; i < s.raw.size(); i++) {
            String l = s.raw.get(i);
            String t = l.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            if (t.equals("---")) { indents.clear(); keys.clear(); continue; }
            int indent = l.length() - l.stripLeading().length();
            boolean item = t.startsWith("- ") || t.equals("-");
            String body = l;
            if (item) {
                String after = t.length() > 2 ? t.substring(2) : "";
                Matcher km = KEY.matcher(" ".repeat(indent + 2) + after);
                if (!km.matches()) {
                    String parent = path(indents, keys, indent, true);
                    if (!parent.isEmpty()) out.add(new String[] {parent, unquoteComment(after), String.valueOf(i + 1)});
                    continue;
                }
                body = " ".repeat(indent + 2) + after;
                indent += 2;
            }
            Matcher m = KEY.matcher(body);
            if (!m.matches()) continue;
            String key = m.group(2).replaceAll("^[\"']|[\"']$", "");
            String value = m.group(3) == null ? "" : unquoteComment(m.group(3));
            while (!indents.isEmpty() && indents.get(indents.size() - 1)[0] >= indent) {
                indents.remove(indents.size() - 1);
                keys.remove(keys.size() - 1);
            }
            String prefix = String.join(".", keys);
            String full = prefix.isEmpty() ? key : prefix + "." + key;
            if (value.isEmpty()) {
                indents.add(new int[] {indent});
                keys.add(key);
            } else {
                out.add(new String[] {full, value, String.valueOf(i + 1)});
            }
        }
        return out;
    }

    private static String path(List<int[]> indents, List<String> keys, int indent, boolean keepEqual) {
        int n = indents.size();
        while (n > 0 && indents.get(n - 1)[0] > indent) n--;
        return n == 0 ? "" : String.join(".", keys.subList(0, n));
    }

    private static String unquoteComment(String v) {
        String t = v.trim();
        if (t.startsWith("\"") || t.startsWith("'")) {
            char q = t.charAt(0);
            int end = t.indexOf(q, 1);
            return end < 0 ? t : t.substring(0, end + 1);
        }
        int c = t.indexOf(" #");
        return (c >= 0 ? t.substring(0, c) : t).trim();
    }
}
