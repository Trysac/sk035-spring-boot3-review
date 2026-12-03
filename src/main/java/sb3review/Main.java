package sb3review;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public final class Main {
    static final String VERSION = "1.0.0";
    static final String HELP = """
            spring-boot3-review %s

            Usage:
              spring-boot3-review check <path> [--format json|md] [--min-severity low|medium|high] [--profile web|batch]
              spring-boot3-review --version
              spring-boot3-review --help

            Scans Java and Kotlin sources and application config files of a Spring Boot 3 project.
            It never runs the code or reads the network.

            Exit codes: 0 no findings, 1 findings, 2 usage or input error.
            """.formatted(VERSION);

    private Main() {}

    public static void main(String[] args) {
        PrintStream out = new PrintStream(System.out, false, StandardCharsets.UTF_8);
        PrintStream err = new PrintStream(System.err, false, StandardCharsets.UTF_8);
        int code = run(args, out, err);
        out.flush();
        err.flush();
        System.exit(code);
    }

    public static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 0) {
            err.print("error: missing command\n" + HELP);
            return 2;
        }
        if (args[0].equals("--version")) {
            out.print("spring-boot3-review " + VERSION + "\n");
            return 0;
        }
        if (args[0].equals("--help") || args[0].equals("-h")) {
            out.print(HELP);
            return 0;
        }
        if (!args[0].equals("check")) {
            err.print("error: unknown command '" + args[0] + "'\n");
            return 2;
        }
        String path = null, format = "md", min = "low", profile = "web";
        for (int i = 1; i < args.length; i++) {
            String a = args[i];
            String value = null;
            String flag = a;
            int eq = a.indexOf('=');
            if (a.startsWith("--") && eq > 0) {
                flag = a.substring(0, eq);
                value = a.substring(eq + 1);
            }
            if (flag.equals("--format") || flag.equals("--min-severity") || flag.equals("--profile")) {
                if (value == null) {
                    if (i + 1 >= args.length) {
                        err.print("error: " + flag + " needs a value\n");
                        return 2;
                    }
                    value = args[++i];
                }
                switch (flag) {
                    case "--format" -> format = value;
                    case "--min-severity" -> min = value;
                    default -> profile = value;
                }
            } else if (a.startsWith("-")) {
                err.print("error: unknown flag '" + a + "'\n");
                return 2;
            } else if (path == null) {
                path = a;
            } else {
                err.print("error: only one path is accepted\n");
                return 2;
            }
        }
        if (path == null) {
            err.print("error: check needs a path\n");
            return 2;
        }
        if (!format.equals("json") && !format.equals("md")) {
            err.print("error: --format must be json or md\n");
            return 2;
        }
        if (!min.matches("low|medium|high")) {
            err.print("error: --min-severity must be low, medium or high\n");
            return 2;
        }
        if (!profile.equals("web") && !profile.equals("batch")) {
            err.print("error: --profile must be web or batch\n");
            return 2;
        }
        List<Src> files;
        try {
            files = load(Path.of(path));
        } catch (IOException | RuntimeException e) {
            err.print("error: cannot read " + path + "\n");
            return 2;
        }
        if (files.isEmpty()) {
            err.print("error: no Java, Kotlin or application config files under " + path + "\n");
            return 2;
        }
        List<Finding> all = Rules.scan(files, profile);
        List<Finding> kept = new ArrayList<>();
        for (Finding f : all) if (Finding.rank(f.severity()) >= Finding.rank(min)) kept.add(f);
        String shown = path.replace('\\', '/');
        out.print(format.equals("json") ? Render.json(shown, profile, files.size(), kept) : Render.md(shown, profile, files.size(), kept));
        return kept.isEmpty() ? 0 : 1;
    }

    static boolean scannable(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".java") || n.endsWith(".kt")) return true;
        return (n.startsWith("application") || n.startsWith("bootstrap"))
                && (n.endsWith(".yml") || n.endsWith(".yaml") || n.endsWith(".properties"));
    }

    static List<Src> load(Path root) throws IOException {
        List<Src> files = new ArrayList<>();
        if (!Files.exists(root)) throw new IOException("missing");
        if (Files.isRegularFile(root)) {
            if (scannable(root.getFileName().toString())) files.add(read(root.getFileName().toString(), root));
            return files;
        }
        List<Path> paths;
        try (Stream<Path> w = Files.walk(root)) {
            paths = w.filter(Files::isRegularFile).toList();
        }
        List<String[]> rels = new ArrayList<>();
        for (Path p : paths) {
            String rel = root.relativize(p).toString().replace('\\', '/');
            if (!scannable(p.getFileName().toString())) continue;
            if (("/" + rel).matches(".*/(\\.git|build|target|out|node_modules)/.*") || ("/" + rel).contains("/src/test/")) continue;
            rels.add(new String[] {rel, p.toString()});
        }
        rels.sort((a, b) -> a[0].compareTo(b[0]));
        for (String[] r : rels) files.add(read(r[0], Path.of(r[1])));
        return files;
    }

    private static Src read(String rel, Path p) throws IOException {
        String text = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
        return new Src(rel, new ArrayList<>(List.of(text.split("\r?\n", -1))));
    }
}
