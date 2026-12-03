package sb3review;

record Finding(String rule, String severity, String file, int line, String message, String fix) {
    static int rank(String severity) {
        return switch (severity) {
            case "high" -> 3;
            case "medium" -> 2;
            default -> 1;
        };
    }
}
