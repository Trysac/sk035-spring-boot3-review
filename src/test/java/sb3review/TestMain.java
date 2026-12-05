package sb3review;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Tiny test harness: `unit` and `e2e` modes, prints PASS lines and a count. */
public class TestMain {
  static int passed = 0;
  static final List<String> failed = new ArrayList<>();

  record Result(int code, String out, String err) {}

  static Result run(String... args) {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    ByteArrayOutputStream e = new ByteArrayOutputStream();
    int code =
        Main.run(
            args,
            new PrintStream(o, true, StandardCharsets.UTF_8),
            new PrintStream(e, true, StandardCharsets.UTF_8));
    return new Result(code, o.toString(StandardCharsets.UTF_8), e.toString(StandardCharsets.UTF_8));
  }

  static Set<String> rules(String fixture, String... extra) {
    List<String> a = new ArrayList<>(List.of("check", "testdata/" + fixture, "--format", "json"));
    a.addAll(List.of(extra));
    Result r = run(a.toArray(new String[0]));
    TreeSet<String> ids = new TreeSet<>();
    Matcher m = Pattern.compile("\"rule\": \"SK035-(R\\d\\d)\"").matcher(r.out());
    while (m.find()) ids.add(m.group(1));
    return ids;
  }

  static void check(String name, boolean ok, String detail) {
    if (ok) {
      passed++;
      System.out.println("PASS " + name);
    } else {
      failed.add(name);
      System.out.println("FAIL " + name + " -> " + detail);
    }
  }

  static void has(String fixture, String rule, String... extra) {
    Set<String> ids = rules(fixture, extra);
    check(fixture + " reports " + rule, ids.contains(rule), ids.toString());
  }

  static void lacks(String fixture, String rule, String... extra) {
    Set<String> ids = rules(fixture, extra);
    check(fixture + " omits " + rule, !ids.contains(rule), ids.toString());
  }

  static void exit(String name, int want, String... args) {
    Result r = run(args);
    check(name, r.code() == want, "exit " + r.code() + " want " + want + " err=" + r.err());
  }

  static void unit() {
    // spec case 1: private @Transactional
    has("r01-private", "R01");
    has("r01-self", "R01");
    has("kotlin", "R01");
    lacks("clean", "R01");
    // spec case 2: EAGER + loop
    has("r03-eager", "R03");
    has("r03-lazy-loop", "R03");
    lacks("clean", "R03");
    // spec case 3: anyRequest().permitAll()
    has("r05-permitall", "R05");
    has("r05-csrf", "R05");
    has("r05-broad", "R05");
    lacks("clean", "R05");
    // spec case 4: POST without idempotency
    has("r06-post", "R06");
    lacks("clean", "R06");
    // spec case 5: plaintext password
    has("r08-secrets", "R08");
    lacks("clean", "R08");
    has("r02-controller-tx", "R02");
    lacks("clean", "R02");
    has("r04-findall", "R04");
    lacks("clean", "R04");
    has("r07-limits", "R07");
    lacks("clean", "R07");
    // spec case 6: clean project
    check("clean has no rules", rules("clean").isEmpty(), rules("clean").toString());
    // spec case 7: batch profile
    Set<String> web = rules("batch");
    Set<String> batch = rules("batch", "--profile", "batch");
    check(
        "batch fixture web profile has web rules",
        web.contains("R02") && web.contains("R04") && web.contains("R07"),
        web.toString());
    check(
        "batch profile omits web rules",
        batch.stream()
            .noneMatch(
                s ->
                    s.equals("R02")
                        || s.equals("R04")
                        || s.equals("R05")
                        || s.equals("R06")
                        || s.equals("R07")),
        batch.toString());
    check(
        "batch profile keeps R01 and R08",
        batch.contains("R01") && batch.contains("R08"),
        batch.toString());

    // severities
    String eager = run("check", "testdata/r03-eager", "--format", "json").out();
    check("EAGER collection is high", eager.contains("\"severity\": \"high\""), eager);
    String priv = run("check", "testdata/r01-private", "--format", "json").out();
    check("private @Transactional is high", priv.contains("\"severity\": \"high\""), priv);
    String self = run("check", "testdata/r01-self", "--format", "json").out();
    check("self-invocation is medium", self.contains("\"severity\": \"medium\""), self);
    String any = run("check", "testdata/r05-permitall", "--format", "json").out();
    check("anyRequest permitAll is high", any.contains("\"severity\": \"high\""), any);

    // secrets masked
    String sec =
        run("check", "testdata/r08-secrets").out()
            + run("check", "testdata/r08-secrets", "--format", "json").out();
    check(
        "secrets masked (4 chars + ****)",
        sec.contains("****")
            && !sec.contains("Sup3rSecret")
            && !sec.contains("fixture-sentinel")
            && !sec.contains("plain-sentinel"),
        sec);
    check(
        "dev profile secret is medium",
        run("check", "testdata/r08-secrets", "--format", "json")
            .out()
            .matches(
                "(?s).*\"severity\": \"medium\", \"file\": \"src/main/resources/application-dev.yml\", \"line\": 3.*"),
        "dev severity");

    // min-severity
    Set<String> hi = rules("r06-post", "--min-severity", "high");
    check("min-severity high drops medium/low", hi.isEmpty(), hi.toString());
    check(
        "min-severity medium keeps R06",
        rules("r06-post", "--min-severity", "medium").contains("R06"),
        "");
    check(
        "min-severity medium drops low R07",
        !rules("r06-post", "--min-severity", "medium").contains("R07"),
        "");

    // relative paths with forward slashes
    String js = run("check", "testdata/r08-secrets", "--format", "json").out();
    check(
        "paths relative with /",
        !js.contains("\\\\")
            && !js.contains("C:")
            && js.contains("\"file\": \"src/main/resources/application.yml\""),
        js);

    // kotlin comment/ string handling
    check(
        "Finding rank order",
        Finding.rank("high") > Finding.rank("medium")
            && Finding.rank("medium") > Finding.rank("low"),
        "");
  }

  static void e2e() {
    exit("clean exits 0", 0, "check", "testdata/clean");
    exit("findings exit 1", 1, "check", "testdata/r01-private");
    exit("findings exit 1 json", 1, "check", "testdata/r08-secrets", "--format", "json");
    exit(
        "min-severity filters to clean exit 0",
        0,
        "check",
        "testdata/r06-post",
        "--min-severity",
        "high");
    exit("empty dir exits 2", 2, "check", "testdata/empty");
    exit("missing path exits 2", 2, "check", "testdata/nope");
    exit("no path exits 2", 2, "check");
    exit("bad format exits 2", 2, "check", "testdata/clean", "--format", "xml");
    exit("bad severity exits 2", 2, "check", "testdata/clean", "--min-severity", "urgent");
    exit("bad profile exits 2", 2, "check", "testdata/clean", "--profile", "worker");
    exit("unknown flag exits 2", 2, "check", "testdata/clean", "--bogus");
    exit("unknown command exits 2", 2, "frobnicate");
    exit("no args exits 2", 2);
    exit("--version exits 0", 0, "--version");
    exit("--help exits 0", 0, "--help");
    check(
        "--version text",
        run("--version").out().trim().equals("spring-boot3-review 1.0.0"),
        run("--version").out());
    check("--help lists check", run("--help").out().contains("check"), "");

    Result a = run("check", "testdata/r08-secrets", "--format", "json");
    Result b = run("check", "testdata/r08-secrets", "--format", "json");
    check("json deterministic", a.out().equals(b.out()) && !a.out().isEmpty(), "differs");
    Result c = run("check", "testdata/r03-eager");
    Result d = run("check", "testdata/r03-eager");
    check("markdown deterministic", c.out().equals(d.out()), "differs");
    check(
        "markdown has header and fix",
        c.out().startsWith("# Spring Boot 3 review") && c.out().contains("Fix:"),
        c.out());
    check(
        "json has summary",
        a.out().contains("\"summary\"") && a.out().contains("\"tool\": \"spring-boot3-review\""),
        a.out());
    check("error goes to stderr, stdout empty", run("check", "testdata/empty").out().isEmpty(), "");
    check(
        "error message names the problem",
        run("check", "testdata/empty").err().startsWith("error:"),
        run("check", "testdata/empty").err());

    for (String f :
        new String[] {"r01-private", "r03-eager", "r05-permitall", "r06-post", "r08-secrets"}) {
      String o = run("check", "testdata/" + f).out();
      check(f + " markdown names rule and line", o.matches("(?s).*SK035-R0\\d [^\\n]*:\\d+.*"), o);
    }
    check("every rule fixture produces exit 1", allExit1(), "");
    check(
        "batch profile e2e omits web rules",
        rules("batch", "--profile", "batch").stream()
            .noneMatch(s -> s.equals("R02") || s.equals("R04") || s.equals("R07")),
        "");
    check("tests under src/test are skipped", rules("clean").isEmpty(), "");
  }

  static boolean allExit1() {
    for (String f :
        new String[] {
          "r01-private",
          "r01-self",
          "r02-controller-tx",
          "r03-eager",
          "r03-lazy-loop",
          "r04-findall",
          "r05-permitall",
          "r05-csrf",
          "r05-broad",
          "r06-post",
          "r07-limits",
          "r08-secrets"
        }) {
      if (run("check", "testdata/" + f).code() != 1) return false;
    }
    return true;
  }

  public static void main(String[] args) {
    String mode = args.length > 0 ? args[0] : "unit";
    if (mode.equals("unit")) unit();
    else if (mode.equals("e2e")) e2e();
    else {
      System.err.println("mode must be unit or e2e");
      System.exit(2);
    }
    if (!failed.isEmpty()) {
      System.out.println(mode + " tests FAILED: " + failed);
      System.exit(1);
    }
    if (passed == 0) {
      System.out.println("no tests ran");
      System.exit(1);
    }
    System.out.println(mode + " tests passed: " + passed);
  }
}
