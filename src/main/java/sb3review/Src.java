package sb3review;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One source or config file, pre-processed into statements and member declarations. */
final class Src {
    record Stmt(int line, String text) {}

    /** A member (method or field) with its annotations. */
    record Decl(boolean method, String name, String type, Map<String, Integer> ann, Map<String, String> annText,
                String sig, int line, int stmtIdx, int endIdx, boolean priv) {}

    /** A class, record or data class header. */
    record TypeInfo(String name, boolean components, String params, int line, Map<String, String> annText) {}

    final String rel;
    final boolean config;
    final boolean kotlin;
    final List<String> raw;
    final List<String> code = new ArrayList<>();
    final List<Stmt> stmts = new ArrayList<>();
    final List<Decl> decls = new ArrayList<>();
    final List<TypeInfo> types = new ArrayList<>();
    boolean classTransactional;
    String joined = "";

    static final Pattern LEAD = Pattern.compile("^\\s*((?:@(?:\\w+:)?[\\w.]+(?:\\((?:[^()]|\\([^)]*\\))*\\))?\\s*)+)(.*)$");
    static final Pattern ANN = Pattern.compile("@(?:\\w+:)?([\\w.]+)(\\((?:[^()]|\\([^)]*\\))*\\))?");
    static final Pattern TYPE = Pattern.compile("^(?:(?:public|private|protected|static|final|abstract|sealed|open|data|enum|annotation|inner|internal)\\s+)*"
            + "(class|interface|enum|record|object)\\s+(\\w+)\\s*(\\()?");
    static final Pattern KFUN = Pattern.compile("^(?:(?:public|private|protected|internal|override|open|abstract|suspend|inline|final)\\s+)*"
            + "fun\\s+(?:<[^>]*>\\s+)?(?:[\\w.]+\\.)?(\\w+)\\s*\\(");
    static final Pattern JMETHOD = Pattern.compile("^(?:(?:public|protected|private|static|final|synchronized|abstract|default|native)\\s+)*"
            + "(?:<[^>]+>\\s+)?([\\w.<>\\[\\],?& ]+?)\\s+(\\w+)\\s*\\(");
    static final Pattern JFIELD = Pattern.compile("^(?:(?:public|protected|private|static|final|transient|volatile)\\s+)*"
            + "([\\w.<>\\[\\],?& ]+?)\\s+(\\w+)\\s*(?:=|;|$)");
    static final Pattern KFIELD = Pattern.compile("^(?:(?:private|public|protected|internal|override|lateinit|open)\\s+)*"
            + "va[lr]\\s+(\\w+)\\s*(?::\\s*([^=]+?))?\\s*(?:=|$|by\\b)");

    Src(String rel, List<String> raw) {
        this.rel = rel;
        this.raw = raw;
        String lower = rel.toLowerCase();
        this.config = lower.endsWith(".yml") || lower.endsWith(".yaml") || lower.endsWith(".properties");
        this.kotlin = lower.endsWith(".kt");
        if (!config) {
            code.addAll(strip(raw));
            joined = String.join("\n", code);
            build();
        }
    }

    static List<String> strip(List<String> raw) {
        List<String> out = new ArrayList<>();
        boolean block = false;
        for (String l : raw) {
            StringBuilder sb = new StringBuilder();
            boolean str = false;
            char q = 0;
            for (int i = 0; i < l.length(); i++) {
                char c = l.charAt(i);
                char n = i + 1 < l.length() ? l.charAt(i + 1) : 0;
                if (block) {
                    if (c == '*' && n == '/') { block = false; i++; }
                    continue;
                }
                if (str) {
                    sb.append(c);
                    if (c == '\\' && i + 1 < l.length()) { sb.append(n); i++; }
                    else if (c == q) str = false;
                    continue;
                }
                if (c == '"' || c == '\'') { str = true; q = c; sb.append(c); continue; }
                if (c == '/' && n == '/') break;
                if (c == '/' && n == '*') { block = true; i++; continue; }
                sb.append(c);
            }
            out.add(sb.toString());
        }
        return out;
    }

    static String nostr(String s) {
        return s.replaceAll("\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'", "\"\"");
    }

    static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private void build() {
        StringBuilder cur = null;
        int start = 0, depth = 0, joinedLines = 0;
        for (int i = 0; i < code.size(); i++) {
            String t = code.get(i);
            if (cur == null) {
                if (t.isBlank()) continue;
                cur = new StringBuilder(t);
                start = i + 1;
                depth = 0;
                joinedLines = 1;
            } else {
                cur.append(' ').append(t.trim());
                joinedLines++;
            }
            String ns = nostr(t);
            depth += count(ns, '(') - count(ns, ')');
            if (depth <= 0 || joinedLines > 40) {
                stmts.add(new Stmt(start, cur.toString()));
                cur = null;
            }
        }
        if (cur != null) stmts.add(new Stmt(start, cur.toString()));
        members();
    }

    private void members() {
        Deque<Boolean> stack = new ArrayDeque<>();
        Map<String, Integer> pend = new LinkedHashMap<>();
        Map<String, String> pendText = new LinkedHashMap<>();
        for (int k = 0; k < stmts.size(); k++) {
            Stmt st = stmts.get(k);
            String rest = st.text().trim();
            Matcher m = LEAD.matcher(st.text());
            if (m.find()) {
                Matcher a = ANN.matcher(m.group(1));
                while (a.find()) {
                    pend.putIfAbsent(a.group(1), st.line());
                    pendText.put(a.group(1), a.group(2) == null ? "" : a.group(2));
                }
                rest = m.group(2).trim();
            }
            if (rest.isEmpty()) continue;
            boolean member = !stack.isEmpty() && stack.peek();
            Matcher tm = TYPE.matcher(rest);
            boolean isType = tm.find();
            if (isType) {
                String params = "";
                boolean comps = tm.group(3) != null && (rest.startsWith("record") || rest.contains(" record ") || rest.startsWith("data ") || rest.contains("data class"));
                if (comps) params = parens(rest, rest.indexOf('(', tm.start(3)));
                types.add(new TypeInfo(tm.group(2), comps, params, st.line(), new LinkedHashMap<>(pendText)));
                if (pend.containsKey("Transactional")) classTransactional = true;
            } else if (member) {
                classify(k, st, rest, pend, pendText);
            }
            String ns = nostr(rest);
            boolean typePushed = false;
            for (int i = 0; i < ns.length(); i++) {
                char c = ns.charAt(i);
                if (c == '{') {
                    stack.push(isType && !typePushed);
                    typePushed = typePushed || isType;
                } else if (c == '}' && !stack.isEmpty()) {
                    stack.pop();
                }
            }
            pend = new LinkedHashMap<>();
            pendText = new LinkedHashMap<>();
        }
    }

    private void classify(int k, Stmt st, String rest, Map<String, Integer> ann, Map<String, String> annText) {
        Matcher m = kotlin ? KFUN.matcher(rest) : JMETHOD.matcher(rest);
        if (m.find()) {
            String name = kotlin ? m.group(1) : m.group(2);
            if (!rest.matches("^(return|new|else|throw|if|while|for|switch|catch|try|do)\\b.*")) {
                boolean priv = rest.matches("^(?:\\w+\\s+)*private\\b.*") && rest.indexOf("private") < rest.indexOf('(');
                decls.add(new Decl(true, name, "", ann, annText, rest, st.line(), k, end(k, rest), priv));
                return;
            }
        }
        Matcher f = kotlin ? KFIELD.matcher(rest) : JFIELD.matcher(rest);
        if (f.find()) {
            String name = kotlin ? f.group(1) : f.group(2);
            String type = kotlin ? (f.group(2) == null ? "" : f.group(2).trim()) : f.group(1).trim();
            if (!type.matches("^(return|new|else|throw|import|package)\\b.*")) {
                decls.add(new Decl(false, name, type, ann, annText, rest, st.line(), k, k, false));
            }
        }
    }

    private int end(int k, String sig) {
        int d = 0;
        boolean started = false;
        for (int i = k; i < stmts.size(); i++) {
            String s = nostr(i == k ? sig : stmts.get(i).text());
            for (int j = 0; j < s.length(); j++) {
                char c = s.charAt(j);
                if (c == '{') { d++; started = true; }
                else if (c == '}') d--;
            }
            if (started && d <= 0) return i;
            if (!started && s.trim().endsWith(";")) return i;
            if (!started && kotlin && s.matches(".*\\)\\s*(:\\s*[^={]+)?=.*")) return i;
        }
        return stmts.size() - 1;
    }

    /** Text inside the parentheses that open at index open of s. */
    static String parens(String s, int open) {
        if (open < 0) return "";
        int d = 0;
        for (int i = open; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') d++;
            else if (c == ')' && --d == 0) return s.substring(open + 1, i);
        }
        return s.substring(open + 1);
    }

    static List<String> splitTop(String s) {
        List<String> out = new ArrayList<>();
        int d = 0, from = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(' || c == '<' || c == '{' || c == '[') d++;
            else if (c == ')' || c == '>' || c == '}' || c == ']') d--;
            else if (c == ',' && d == 0) { out.add(s.substring(from, i)); from = i + 1; }
        }
        if (!s.substring(from).isBlank()) out.add(s.substring(from));
        return out;
    }

    int lineAt(int offset) {
        int n = 1;
        for (int i = 0; i < offset && i < joined.length(); i++) if (joined.charAt(i) == '\n') n++;
        return n;
    }
}
