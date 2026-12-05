package sb3review;

import java.util.List;

final class Render {
  private Render() {}

  private static int count(List<Finding> fs, String sev) {
    int n = 0;
    for (Finding f : fs) if (f.severity().equals(sev)) n++;
    return n;
  }

  static String esc(String s) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case '"' -> b.append("\\\"");
        case '\\' -> b.append("\\\\");
        case '\n' -> b.append("\\n");
        case '\r' -> b.append("\\r");
        case '\t' -> b.append("\\t");
        default -> {
          if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
          else b.append(c);
        }
      }
    }
    return b.toString();
  }

  static String json(String path, String profile, int files, List<Finding> fs) {
    StringBuilder b = new StringBuilder();
    b.append("{\n  \"tool\": \"spring-boot3-review\",\n  \"version\": \"")
        .append(Main.VERSION)
        .append("\",\n");
    b.append("  \"path\": \"")
        .append(esc(path))
        .append("\",\n  \"profile\": \"")
        .append(profile)
        .append("\",\n");
    b.append("  \"summary\": {\"files\": ")
        .append(files)
        .append(", \"findings\": ")
        .append(fs.size())
        .append(", \"high\": ")
        .append(count(fs, "high"))
        .append(", \"medium\": ")
        .append(count(fs, "medium"))
        .append(", \"low\": ")
        .append(count(fs, "low"))
        .append("},\n");
    b.append("  \"findings\": [");
    for (int i = 0; i < fs.size(); i++) {
      Finding f = fs.get(i);
      b.append(i == 0 ? "\n" : ",\n");
      b.append("    {\"rule\": \"")
          .append(f.rule())
          .append("\", \"severity\": \"")
          .append(f.severity())
          .append("\", \"file\": \"")
          .append(esc(f.file()))
          .append("\", \"line\": ")
          .append(f.line())
          .append(", \"message\": \"")
          .append(esc(f.message()))
          .append("\", \"fix\": \"")
          .append(esc(f.fix()))
          .append("\"}");
    }
    b.append(fs.isEmpty() ? "]\n}\n" : "\n  ]\n}\n");
    return b.toString();
  }

  static String md(String path, String profile, int files, List<Finding> fs) {
    StringBuilder b = new StringBuilder();
    b.append("# Spring Boot 3 review\n\nPath: ")
        .append(path)
        .append("\nProfile: ")
        .append(profile)
        .append("\nFiles scanned: ")
        .append(files)
        .append('\n');
    b.append("Findings: ")
        .append(fs.size())
        .append(" (high ")
        .append(count(fs, "high"))
        .append(", medium ")
        .append(count(fs, "medium"))
        .append(", low ")
        .append(count(fs, "low"))
        .append(")\n");
    if (fs.isEmpty()) b.append("\nNo findings.\n");
    for (String sev : new String[] {"high", "medium", "low"}) {
      boolean head = false;
      for (Finding f : fs) {
        if (!f.severity().equals(sev)) continue;
        if (!head) {
          b.append("\n## ")
              .append(Character.toUpperCase(sev.charAt(0)))
              .append(sev.substring(1))
              .append("\n\n");
          head = true;
        }
        b.append("- ")
            .append(f.rule())
            .append(' ')
            .append(f.file())
            .append(':')
            .append(f.line())
            .append(' ')
            .append(f.message())
            .append("\n  Fix: ")
            .append(f.fix())
            .append('\n');
      }
    }
    return b.toString();
  }
}
