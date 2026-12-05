package sb3review;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The eight SK035 rules. Heuristic and line based: the scanner never runs the code. */
final class Rules {
  private final List<Src> files;
  private final boolean web;
  private final List<Finding> out = new ArrayList<>();
  private final Set<String> seen = new HashSet<>();
  private final Set<String> collNames = new LinkedHashSet<>();
  private final Map<String, Src> typeFile = new HashMap<>();
  private final Map<String, Src.TypeInfo> typeInfo = new HashMap<>();

  static final Pattern CONTROLLER = Pattern.compile("@(RestController|Controller)\\b");

  private Rules(List<Src> files, String profile) {
    this.files = files;
    this.web = profile.equals("web");
  }

  static List<Finding> scan(List<Src> files, String profile) {
    Rules r = new Rules(files, profile);
    r.index();
    for (Src s : files) {
      if (s.config) {
        r.r08(s);
        continue;
      }
      r.r01(s);
      r.r03(s);
      if (r.web) {
        r.r02(s);
        r.r04(s);
        r.r05(s);
        r.r06(s);
      }
    }
    if (r.web) r.r07();
    r.out.sort(
        (a, b) -> {
          int c = a.file().compareTo(b.file());
          if (c == 0) c = Integer.compare(a.line(), b.line());
          if (c == 0) c = a.rule().compareTo(b.rule());
          if (c == 0) c = a.message().compareTo(b.message());
          return c;
        });
    return r.out;
  }

  private void add(String rule, String sev, Src s, int line, String msg, String fix) {
    if (seen.add(rule + "|" + s.rel + "|" + line + "|" + msg))
      out.add(new Finding("SK035-" + rule, sev, s.rel, line, msg, fix));
  }

  private static boolean isController(Src s) {
    return CONTROLLER.matcher(s.joined).find();
  }

  private static boolean isEntity(Src s) {
    return Pattern.compile("@Entity\\b").matcher(s.joined).find();
  }

  private void index() {
    for (Src s : files) {
      if (s.config) continue;
      for (Src.TypeInfo t : s.types) {
        typeFile.putIfAbsent(t.name(), s);
        typeInfo.putIfAbsent(t.name(), t);
      }
      for (Src.Decl d : s.decls) {
        if (!d.method()
            && (d.ann().containsKey("OneToMany")
                || d.ann().containsKey("ManyToMany")
                || d.ann().containsKey("ElementCollection"))) {
          collNames.add(d.name());
        }
      }
    }
  }

  // R01: @Transactional on a private method, or called from the same class.
  private void r01(Src s) {
    Set<String> txPublic = new LinkedHashSet<>();
    for (Src.Decl d : s.decls) {
      if (!d.method() || !d.ann().containsKey("Transactional")) continue;
      if (d.priv()) {
        add(
            "R01",
            "high",
            s,
            d.ann().get("Transactional"),
            "@Transactional on private method '"
                + d.name()
                + "' has no effect: Spring's proxy cannot intercept it.",
            "Make the method public on a Spring bean, or move it to another bean.");
      } else {
        txPublic.add(d.name());
      }
    }
    if (s.classTransactional || txPublic.isEmpty()) return;
    for (Src.Decl d : s.decls) {
      if (!d.method() || d.ann().containsKey("Transactional")) continue;
      for (String name : txPublic) {
        if (name.equals(d.name())) continue;
        Pattern call = Pattern.compile("(?<![\\w.])(?:this\\.)?" + Pattern.quote(name) + "\\s*\\(");
        for (int i = d.stmtIdx() + 1; i <= d.endIdx() && i < s.stmts.size(); i++) {
          Src.Stmt st = s.stmts.get(i);
          if (call.matcher(st.text()).find()) {
            add(
                "R01",
                "medium",
                s,
                st.line(),
                "'"
                    + d.name()
                    + "' calls @Transactional method '"
                    + name
                    + "' on the same class, so the call skips the Spring proxy and the transaction settings are ignored.",
                "Move '"
                    + name
                    + "' to another bean, or call it through an injected bean or a TransactionTemplate.");
          }
        }
      }
    }
  }

  // R02: @Transactional in a controller.
  private void r02(Src s) {
    if (!isController(s)) return;
    Pattern p = Pattern.compile("@Transactional\\b");
    for (int i = 0; i < s.code.size(); i++) {
      if (p.matcher(s.code.get(i)).find()) {
        add(
            "R02",
            "medium",
            s,
            i + 1,
            "@Transactional on the controller layer keeps the transaction open while the response is built.",
            "Move the transaction boundary to a service method.");
      }
    }
  }

  // R03: EAGER collections, and lazy collection access inside loops.
  private void r03(Src s) {
    for (Src.Decl d : s.decls) {
      if (d.method()) continue;
      for (String a : new String[] {"OneToMany", "ManyToMany", "ElementCollection"}) {
        if (d.ann().containsKey(a) && d.annText().get(a).contains("EAGER")) {
          add(
              "R03",
              "high",
              s,
              d.ann().get(a),
              "Collection '"
                  + d.name()
                  + "' is fetched EAGER: every load of the owner also loads all its elements and multiplies queries.",
              "Use FetchType.LAZY and fetch explicitly with a fetch join or @EntityGraph where needed.");
        }
      }
    }
    if (isEntity(s) || collNames.isEmpty()) return;
    for (int k = 0; k < s.stmts.size(); k++) {
      String t = s.stmts.get(k).text().trim();
      boolean forLoop = t.matches("^(?:\\}\\s*)?for\\s*\\(.*");
      boolean each = t.contains(".forEach(") || t.contains(".forEach {");
      if (!forLoop && !each) continue;
      int from = forLoop ? k + 1 : k;
      int to = forLoop ? loopEnd(s, k) : (t.contains("{") ? loopEnd(s, k) : k);
      for (int i = from; i <= to && i < s.stmts.size(); i++) {
        Src.Stmt st = s.stmts.get(i);
        String text = st.text();
        if (!forLoop && i == k) text = text.substring(text.indexOf(".forEach") + 8);
        for (String name : collNames) {
          String cap = Character.toUpperCase(name.charAt(0)) + name.substring(1);
          String pat = s.kotlin ? "\\." + name + "\\b(?!\\s*\\()" : "\\.get" + cap + "\\(\\)";
          if (Pattern.compile(pat).matcher(text).find()) {
            add(
                "R03",
                "medium",
                s,
                st.line(),
                "Collection '"
                    + name
                    + "' is read inside a loop: one extra query per element (N+1).",
                "Load the collection with a fetch join or @EntityGraph before the loop.");
          }
        }
      }
    }
  }

  private int loopEnd(Src s, int k) {
    int d = 0;
    boolean started = false;
    for (int i = k; i < s.stmts.size(); i++) {
      String text = Src.nostr(s.stmts.get(i).text());
      for (int j = 0; j < text.length(); j++) {
        char c = text.charAt(j);
        if (c == '{') {
          d++;
          started = true;
        } else if (c == '}') d--;
      }
      if (started && d <= 0) return i;
      if (!started && i > k) return i;
    }
    return s.stmts.size() - 1;
  }

  // R04: findAll() without paging in a controller.
  private void r04(Src s) {
    if (!isController(s)) return;
    Pattern p = Pattern.compile("\\.findAll\\s*\\(\\s*\\)");
    for (int i = 0; i < s.code.size(); i++) {
      if (p.matcher(s.code.get(i)).find()) {
        add(
            "R04",
            "medium",
            s,
            i + 1,
            "findAll() with no paging in a controller returns every row.",
            "Accept a Pageable and call findAll(pageable), and cap the page size.");
      }
    }
  }

  // R05: permissive SecurityFilterChain, CSRF disabled without a reason.
  private void r05(Src s) {
    String j = s.joined;
    if (!j.contains("SecurityFilterChain") && !j.contains("HttpSecurity")) return;
    Matcher m = Pattern.compile("anyRequest\\(\\)\\s*\\.\\s*permitAll\\(\\)").matcher(j);
    while (m.find()) {
      add(
          "R05",
          "high",
          s,
          s.lineAt(m.start()),
          "anyRequest().permitAll() leaves every endpoint open by default.",
          "End the chain with anyRequest().authenticated() and list the public paths explicitly.");
    }
    m =
        Pattern.compile(
                "(?:requestMatchers|antMatchers|mvcMatchers)\\(\\s*\"([^\"]*)\"\\s*\\)\\s*\\.\\s*permitAll\\(\\)")
            .matcher(j);
    while (m.find()) {
      String path = m.group(1);
      boolean all = path.equals("/**") || path.equals("/*");
      boolean broad =
          path.endsWith("/**")
              && path.substring(0, path.length() - 3).chars().filter(c -> c == '/').count() <= 1
              && !path.matches(
                  "^/(public|static|css|js|images|img|assets|webjars|resources|favicon).*");
      if (all || broad) {
        add(
            "R05",
            all ? "high" : "medium",
            s,
            s.lineAt(m.start()),
            "permitAll() on the broad path '"
                + path
                + "' opens a whole area without authentication.",
            "Narrow the pattern to the public endpoints and authenticate the rest.");
      }
    }
    m = Pattern.compile("csrf\\s*\\(.{0,80}?(?:disable\\s*\\(|::\\s*disable)").matcher(j);
    while (m.find()) {
      int line = s.lineAt(m.start());
      if (j.contains("SessionCreationPolicy.STATELESS") || justified(s, line)) continue;
      add(
          "R05",
          "medium",
          s,
          line,
          "CSRF protection is disabled with no stated reason.",
          "Keep CSRF on for cookie sessions, or add a comment and use stateless token authentication.");
    }
  }

  private static boolean justified(Src s, int line) {
    Pattern why =
        Pattern.compile(
            "(?i)stateless|bearer|jwt|token|justif|because|reason|no cookies|no session|api.only");
    for (int i = Math.max(0, line - 4); i < line && i < s.raw.size(); i++) {
      String r = s.raw.get(i);
      int c = r.indexOf("//");
      int b = r.indexOf("/*");
      int at = c < 0 ? b : (b < 0 ? c : Math.min(c, b));
      if (at >= 0 && why.matcher(r.substring(at)).find()) return true;
      if (r.trim().startsWith("*") && why.matcher(r).find()) return true;
    }
    return false;
  }

  // R06: POST handler with no idempotency key or duplicate control.
  private void r06(Src s) {
    if (!isController(s)) return;
    Pattern evidence =
        Pattern.compile(
            "(?i)idempoten|existsBy|DuplicateKey|DataIntegrityViolation|request-?id|dedup");
    Pattern readLike =
        Pattern.compile(
            "(?i)search|query|filter|login|logout|signin|token|validate|calculate|preview|verify");
    for (Src.Decl d : s.decls) {
      if (!d.method()) continue;
      boolean post =
          d.ann().containsKey("PostMapping")
              || (d.ann().containsKey("RequestMapping")
                  && d.annText().get("RequestMapping").contains("POST"));
      if (!post) continue;
      StringBuilder text = new StringBuilder(d.sig());
      for (String a : d.annText().values()) text.append(' ').append(a);
      for (int i = d.stmtIdx() + 1; i <= d.endIdx() && i < s.stmts.size(); i++)
        text.append('\n').append(s.stmts.get(i).text());
      String ann =
          d.annText().getOrDefault("PostMapping", d.annText().getOrDefault("RequestMapping", ""));
      if (evidence.matcher(text).find() || readLike.matcher(d.name() + " " + ann).find()) continue;
      int line =
          d.ann().containsKey("PostMapping")
              ? d.ann().get("PostMapping")
              : d.ann().get("RequestMapping");
      add(
          "R06",
          "medium",
          s,
          line,
          "POST handler '"
              + d.name()
              + "' has no idempotency key or duplicate control: a client retry can create the record twice.",
          "Accept an Idempotency-Key header and store it, or enforce a unique constraint and handle the duplicate.");
    }
  }

  // R07: unbounded input.
  private void r07() {
    Set<String> bodyTypes = new LinkedHashSet<>();
    Src firstController = null;
    for (Src s : files) {
      if (s.config || !isController(s)) continue;
      if (firstController == null) firstController = s;
      for (Src.Decl d : s.decls) {
        if (!d.method()) continue;
        int open = d.sig().indexOf('(');
        for (String p : Src.splitTop(Src.parens(d.sig(), open))) {
          if (!p.contains("@RequestBody")) continue;
          boolean valid = p.contains("@Valid") || p.contains("@Validated");
          String type = paramType(p, s.kotlin);
          if (type.matches(
              "^(String|byte\\[\\]|ByteArray|Object|Any|JsonNode|InputStream|Map<.*>|MutableMap<.*>)$")) {
            add(
                "R07",
                "medium",
                s,
                d.line(),
                "@RequestBody of type " + type + " has no structure or size limit.",
                "Bind to a DTO with @Valid and @Size limits, and set a request body size cap.");
          } else if (!valid) {
            add(
                "R07",
                "medium",
                s,
                d.line(),
                "@RequestBody " + type + " is not validated, so its constraints never run.",
                "Add @Valid (or @Validated) to the parameter.");
          }
          Matcher m = Pattern.compile("[A-Z]\\w*").matcher(type);
          while (m.find()) bodyTypes.add(m.group());
        }
      }
    }
    Set<String> visited = new HashSet<>();
    List<String> queue = new ArrayList<>(bodyTypes);
    for (int q = 0; q < queue.size(); q++) {
      String name = queue.get(q);
      if (!visited.add(name) || !typeInfo.containsKey(name)) continue;
      Src s = typeFile.get(name);
      Src.TypeInfo ti = typeInfo.get(name);
      List<String[]> fields = new ArrayList<>();
      List<Integer> lines = new ArrayList<>();
      if (ti.components()) {
        for (String c : Src.splitTop(ti.params())) {
          Matcher a = Src.ANN.matcher(c);
          StringBuilder anns = new StringBuilder();
          while (a.find())
            anns.append(a.group(1)).append(a.group(2) == null ? "" : a.group(2)).append(' ');
          String clean =
              c.replaceAll("@(?:\\w+:)?[\\w.]+(\\((?:[^()]|\\([^)]*\\))*\\))?", " ")
                  .replaceAll("\\bfinal\\b", " ")
                  .trim();
          String type =
              s.kotlin
                  ? clean.replaceFirst("^(?:va[lr]\\s+)?\\w+\\s*:\\s*", "")
                  : clean.replaceFirst("\\s+\\w+$", "");
          fields.add(new String[] {type.trim(), anns.toString()});
          lines.add(ti.line());
        }
      } else {
        for (Src.Decl d : s.decls) {
          if (d.method() || d.sig().contains(" static ") || d.sig().startsWith("static ")) continue;
          StringBuilder anns = new StringBuilder();
          for (Map.Entry<String, String> e : d.annText().entrySet())
            anns.append(e.getKey()).append(e.getValue()).append(' ');
          fields.add(new String[] {d.type(), anns.toString(), d.name()});
          lines.add(d.line());
        }
      }
      for (int i = 0; i < fields.size(); i++) {
        String type = fields.get(i)[0].replace("?", "").trim();
        String anns = fields.get(i)[1];
        Matcher nm = Pattern.compile("[A-Z]\\w*").matcher(type);
        while (nm.find()) queue.add(nm.group());
        boolean bounded =
            type.equals("String")
                || type.matches("^(List|Set|Collection|Iterable|MutableList|Array)<.+>$")
                || type.endsWith("[]");
        if (!bounded) continue;
        boolean limited =
            Pattern.compile("(?:Size|Length)\\([^)]*max|Pattern\\(|Digits\\(").matcher(anns).find();
        if (!limited) {
          String fname = fields.get(i).length > 2 ? fields.get(i)[2] : "a component";
          add(
              "R07",
              "low",
              s,
              lines.get(i),
              "Input field '" + fname + "' of '" + name + "' has no @Size(max = ...) limit.",
              "Add @Size(max = ...) so oversized input is rejected.");
        }
      }
    }
    if (firstController != null) {
      boolean limiter = false;
      for (Src s : files)
        if (!s.config
            && Pattern.compile("(?i)ratelimit|bucket4j|resilience4j|throttl")
                .matcher(s.joined)
                .find()) limiter = true;
      if (!limiter) {
        Matcher m = CONTROLLER.matcher(firstController.joined);
        int line = m.find() ? firstController.lineAt(m.start()) : 1;
        add(
            "R07",
            "low",
            firstController,
            line,
            "The project has controllers but no rate limiting was found (RateLimiter, Bucket4j, Resilience4j).",
            "Add a rate limit in the application or confirm that the gateway enforces one.");
      }
    }
  }

  private static String paramType(String p, boolean kotlin) {
    String clean =
        p.replaceAll("@(?:\\w+:)?[\\w.]+(\\((?:[^()]|\\([^)]*\\))*\\))?", " ")
            .replaceAll("\\bfinal\\b", " ")
            .trim();
    if (kotlin && clean.contains(":"))
      return clean.substring(clean.indexOf(':') + 1).replace("?", "").trim();
    int sp = clean.lastIndexOf(' ');
    return (sp < 0 ? clean : clean.substring(0, sp)).trim();
  }

  // R08: secrets in application config, Actuator exposure.
  private void r08(Src s) {
    String name = s.rel.substring(s.rel.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
    Matcher pm = Pattern.compile("^application-(\\w+)\\.").matcher(name);
    boolean dev = pm.find() && pm.group(1).matches("dev|local|test|h2|docker|demo|sample");
    Pattern secret =
        Pattern.compile("(password|passwd|pwd|secret|token|apikey|privatekey|accesskey)$");
    for (String[] e : Config.flatten(s)) {
      String key = e[0].toLowerCase(Locale.ROOT).replaceAll("[-_]", "");
      String value = e[1].trim();
      int line = Integer.parseInt(e[2]);
      if ((value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2)
          || (value.startsWith("'") && value.endsWith("'") && value.length() >= 2)) {
        value = value.substring(1, value.length() - 1);
      }
      if (secret.matcher(key).find()
          && !value.isEmpty()
          && !value.startsWith("${")
          && !value.startsWith("ENC(")
          && !value.startsWith("{cipher}")
          && !value.equalsIgnoreCase("true")
          && !value.equalsIgnoreCase("false")) {
        add(
            "R08",
            dev ? "medium" : "high",
            s,
            line,
            "Plain-text secret in '"
                + e[0]
                + "' (value masked: "
                + mask(value)
                + ")"
                + (dev ? " in a development profile." : "."),
            "Read it from a placeholder backed by the environment or a secrets store, and rotate the exposed value.");
      }
      if (key.equals("management.endpoints.web.exposure.include")) {
        for (String item : value.split(",", -1)) {
          String it = item.trim().toLowerCase(Locale.ROOT);
          boolean hi =
              it.equals("*") || it.matches("env|heapdump|threaddump|configprops|shutdown|loggers");
          boolean med = it.matches("beans|mappings|httpexchanges|conditions");
          if (hi || med) {
            String sev = hi ? (dev ? "medium" : "high") : (dev ? "low" : "medium");
            add(
                "R08",
                sev,
                s,
                line,
                "Actuator exposes '" + it + "' over HTTP without a restriction.",
                "Expose only health and info, and secure the management endpoints (separate port or authentication).");
          }
        }
      }
      if (key.equals("management.endpoint.shutdown.enabled") && value.equalsIgnoreCase("true")) {
        add(
            "R08",
            dev ? "medium" : "high",
            s,
            line,
            "The Actuator shutdown endpoint is enabled.",
            "Disable it, or secure it behind authentication.");
      }
      if (key.equals("management.endpoint.health.showdetails")
          && value.equalsIgnoreCase("always")) {
        add(
            "R08",
            "low",
            s,
            line,
            "Health details are shown to every caller.",
            "Use when-authorized.");
      }
    }
  }

  static String mask(String v) {
    return v.length() <= 4 ? "****" : v.substring(0, 4) + "****";
  }
}
