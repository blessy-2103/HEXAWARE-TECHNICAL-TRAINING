import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.*;

public class ServerLogAnalyticsSet2 {

    // Task 1: LogEntry data carrier (Java 8 compatible class with final fields)
    public static final class LogEntry {
        private final LocalDateTime timestamp;
        private final String service;
        private final String level;
        private final double responseTimeMs;
        private final String message;
        private final List<String> tags;

        public LogEntry(LocalDateTime timestamp, String service, String level,
                        double responseTimeMs, String message, List<String> tags) {
            this.timestamp = timestamp;
            this.service = service;
            this.level = level;
            this.responseTimeMs = responseTimeMs;
            this.message = message;
            this.tags = tags;
        }

        public LocalDateTime getTimestamp() {
            return timestamp;
        }

        public int getHour() {
            return timestamp.getHour();
        }

        public String getService() {
            return service;
        }

        public String getLevel() {
            return level;
        }

        public double getResponseTimeMs() {
            return responseTimeMs;
        }

        public String getMessage() {
            return message;
        }

        public List<String> getTags() {
            return tags;
        }
    }

    // Expected format: 2026-12-01T10:15:30 | auth-service | ERROR | 142.5 | Token validation failed | jwt,auth
    public static Optional<LogEntry> parseLine(String rawLine, List<String> malformedLines) {
        if (rawLine == null || rawLine.isBlank()) {
            malformedLines.add("<BLANK_LINE>");
            return Optional.empty();
        }
        String[] parts = rawLine.split("\\|", -1);
        if (parts.length < 5) {
            malformedLines.add(rawLine);
            return Optional.empty();
        }
        try {
            LocalDateTime ts = LocalDateTime.parse(parts[0].trim());
            String service = parts[1].trim();
            String level = parts[2].trim();
            double respTime = Double.parseDouble(parts[3].trim());
            String message = parts[4].trim();
            List<String> tags = parts.length >= 6 && !parts[5].trim().isEmpty()
                    ? Arrays.stream(parts[5].split(",")).map(String::trim).collect(Collectors.toList())
                    : Collections.emptyList();

            if (service.isEmpty() || level.isEmpty() || message.isEmpty() || respTime < 0) {
                malformedLines.add(rawLine);
                return Optional.empty();
            }
            return Optional.of(new LogEntry(ts, service, level, respTime, message, tags));
        } catch (DateTimeParseException | NumberFormatException ex) {
            malformedLines.add(rawLine);
            return Optional.empty();
        }
    }

    public static void writeSampleLogFile(Path logPath) throws IOException {
        List<String> lines = List.of(
                "2026-12-01T08:05:10 | auth-service | INFO | 24.0 | Login succeeded | auth,ok",
                "2026-12-01T08:12:44 | billing-api | ERROR | 310.5 | Payment gateway timeout | payment,retry",
                "2026-12-01T08:19:02 | auth-service | ERROR | 145.0 | Token signature invalid | jwt,security",
                "2026-12-01T08:25:19 | inventory-svc | WARN | 88.2 | Low stock threshold reached | stock",
                "CORRUPT_LINE_WITHOUT_PIPES",
                "2026-12-01T09:02:11 | billing-api | ERROR | 412.8 | Payment gateway timeout | payment,db",
                "2026-12-01T09:14:55 | search-svc | ERROR | 195.4 | Index shard unreachable | search,cluster",
                "2026-12-01T09:30:00 | search-svc | BAD_NUM | Search query timed out | search",
                "2026-12-01T09:45:21 | auth-service | ERROR | 160.0 | Token signature invalid | jwt,auth",
                "2026-12-01T10:03:09 | order-svc | INFO | 42.1 | Order placed | order",
                "2026-12-01T10:18:37 | order-svc | ERROR | 520.0 | Deadlock detected on order table | db,lock",
                "2026-12-01T10:29:48 | billing-api | ERROR | 275.6 | Currency rate service unavailable | fx,payment",
                "2026-12-01T10:41:12 | inventory-svc | ERROR | 389.3 | Warehouse sync failed | sync,inventory",
                "2026-12-01T11:05:00 | order-svc | ERROR | 520.0 | Deadlock detected on order table | db,retry",
                "2026-12-01T11:22:19 | auth-service | ERROR | 132.7 | LDAP bind failed | ldap,auth"
        );
        Files.write(logPath, lines, StandardCharsets.UTF_8);
    }

    // Task 5: Loop comparison on 100,000 synthetic lines
    public static Map<String, Long> countErrorsByServiceLoop(List<LogEntry> entries) {
        Map<String, Long> counts = new HashMap<>();
        for (LogEntry entry : entries) {
            if ("ERROR".equals(entry.getLevel())) {
                counts.put(entry.getService(), counts.getOrDefault(entry.getService(), 0L) + 1L);
            }
        }
        return counts;
    }

    public static Map<String, Long> countErrorsByServiceStream(List<LogEntry> entries) {
        return entries.stream()
                .filter(e -> "ERROR".equals(e.getLevel()))
                .collect(Collectors.groupingBy(LogEntry::getService, Collectors.counting()));
    }

    public static void main(String[] args) throws IOException {
        Path sampleLog = Paths.get("server_logs.txt");
        writeSampleLogFile(sampleLog);

        List<String> malformedLines = Collections.synchronizedList(new ArrayList<>());
        List<LogEntry> entries;

        // Task 1: Read with Files.lines inside try-with-resources and handle malformed lines inline
        try (Stream<String> lines = Files.lines(sampleLog, StandardCharsets.UTF_8)) {
            entries = lines
                    .map(line -> parseLine(line, malformedLines))
                    .filter(Optional::isPresent)
                    .map(Optional::get)
                    .collect(Collectors.toList());
        }

        System.out.println("Parsed valid entries : " + entries.size());
        System.out.println("Skipped malformed    : " + malformedLines.size() + " -> " + malformedLines);

        // Task 2: filter, map, flatMap, sorted, distinct, limit -> first 10 distinct error messages
        List<String> top10DistinctErrors = entries.stream()
                .filter(e -> "ERROR".equals(e.getLevel()))
                .flatMap(e -> e.getTags().stream().map(tag -> e.getMessage() + " [" + tag + "]"))
                .map(String::trim)
                .sorted()
                .distinct()
                .limit(10)
                .collect(Collectors.toList());

        System.out.println("\n--- Task 2: First 10 Distinct Tagged Error Messages ---");
        top10DistinctErrors.forEach(System.out::println);

        // Task 3: groupingBy + counting() for errors per hour; groupingBy + averagingDouble() for avg response time
        Map<Integer, Long> errorsPerHour = entries.stream()
                .filter(e -> "ERROR".equals(e.getLevel()))
                .collect(Collectors.groupingBy(LogEntry::getHour, TreeMap::new, Collectors.counting()));

        Map<String, Double> avgResponsePerService = entries.stream()
                .collect(Collectors.groupingBy(
                        LogEntry::getService,
                        TreeMap::new,
                        Collectors.averagingDouble(LogEntry::getResponseTimeMs)
                ));

        System.out.println("\n--- Task 3: Errors per Hour ---");
        errorsPerHour.forEach((hour, count) -> System.out.printf("Hour %02d -> %d errors%n", hour, count));

        System.out.println("\n--- Task 3: Average Response Time per Service (ms) ---");
        avgResponsePerService.forEach((svc, avg) -> System.out.printf("%-15s -> %.2f ms%n", svc, avg));

        // Task 4: reduce vs max() for max response time, and joining() for service list
        Optional<Double> maxViaReduce = entries.stream()
                .map(LogEntry::getResponseTimeMs)
                .reduce(Double::max);

        Optional<LogEntry> maxEntryViaMax = entries.stream()
                .max(Comparator.comparingDouble(LogEntry::getResponseTimeMs));

        String distinctServicesJoined = entries.stream()
                .map(LogEntry::getService)
                .distinct()
                .sorted()
                .collect(Collectors.joining(", ", "[", "]"));

        System.out.println("\n--- Task 4: reduce vs max() & joining() ---");
        System.out.println("Max response time via reduce() : " + maxViaReduce.orElse(0.0) + " ms");
        System.out.println("Max response time via max()    : " +
                maxEntryViaMax.map(e -> e.getResponseTimeMs() + " ms (" + e.getService() + ")").orElse("N/A"));
        System.out.println("Services list via joining()    : " + distinctServicesJoined);

        // Task 5: 100,000-line benchmark + parallel stream observation
        List<LogEntry> hundredThousandLogs = new ArrayList<>(100_000);
        for (int i = 0; i < 100_000; i++) {
            LogEntry template = entries.get(i % entries.size());
            hundredThousandLogs.add(template);
        }

        long t0 = System.nanoTime();
        Map<String, Long> loopResult = countErrorsByServiceLoop(hundredThousandLogs);
        long loopMs = (System.nanoTime() - t0) / 1_000_000;

        long t1 = System.nanoTime();
        Map<String, Long> streamResult = countErrorsByServiceStream(hundredThousandLogs);
        long streamMs = (System.nanoTime() - t1) / 1_000_000;

        long t2 = System.nanoTime();
        Map<String, Long> parallelResult = hundredThousandLogs.parallelStream()
                .filter(e -> "ERROR".equals(e.getLevel()))
                .collect(Collectors.groupingByConcurrent(LogEntry::getService, Collectors.counting()));
        long parallelMs = (System.nanoTime() - t2) / 1_000_000;

        System.out.println("\n--- Task 5: 100,000 Entries Loop vs Stream vs Parallel Stream ---");
        System.out.printf("Loop     : %d ms | %s%n", loopMs, loopResult);
        System.out.printf("Stream   : %d ms | %s%n", streamMs, streamResult);
        System.out.printf("Parallel : %d ms | %s%n", parallelMs, parallelResult);
    }
}
