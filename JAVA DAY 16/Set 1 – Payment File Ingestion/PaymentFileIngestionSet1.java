import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

public class PaymentFileIngestionSet1 {

    // Task 3: Exception hierarchy
    static class PaymentException extends Exception {
        public PaymentException(String message) {
            super(message);
        }

        public PaymentException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    static class ValidationException extends PaymentException {
        public ValidationException(String message) {
            super(message);
        }

        public ValidationException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    static class ReconciliationException extends PaymentException {
        public ReconciliationException(String message) {
            super(message);
        }
    }

    // Task 1: Custom checked exception supporting cause chaining
    static class InvalidAmountException extends ValidationException {
        public InvalidAmountException(String message) {
            super(message);
        }

        public InvalidAmountException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    // Task 2: AutoCloseable audit writer that logs when closed
    static class AuditWriter implements AutoCloseable {
        private final BufferedWriter writer;
        private final List<String> closeEvents;

        public AuditWriter(Path path, List<String> closeEvents) throws IOException {
            this.writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8);
            this.closeEvents = closeEvents;
        }

        public void writeAudit(String line) throws IOException {
            writer.write(line);
            writer.newLine();
        }

        @Override
        public void close() throws IOException {
            closeEvents.add("AuditWriter.close() executed");
            writer.close();
        }
    }

    static class TrackedBufferedReader implements AutoCloseable {
        private final BufferedReader delegate;
        private final List<String> closeEvents;

        public TrackedBufferedReader(Path path, List<String> closeEvents) throws IOException {
            this.delegate = Files.newBufferedReader(path, StandardCharsets.UTF_8);
            this.closeEvents = closeEvents;
        }

        public BufferedReader reader() {
            return delegate;
        }

        @Override
        public void close() throws IOException {
            closeEvents.add("BufferedReader.close() executed");
            delegate.close();
        }
    }

    static class PaymentRecord {
        private final String paymentId;
        private final String paymentMode;
        private final double amount;
        private final String status;

        public PaymentRecord(String paymentId, String paymentMode, double amount, String status) {
            this.paymentId = paymentId;
            this.paymentMode = paymentMode;
            this.amount = amount;
            this.status = status;
        }

        public String getPaymentId() {
            return paymentId;
        }

        public String getPaymentMode() {
            return paymentMode;
        }

        public double getAmount() {
            return amount;
        }

        public String getStatus() {
            return status;
        }
    }

    static class IngestionError {
        private final int lineNumber;
        private final String errorType;
        private final String rawRow;
        private final String detail;

        public IngestionError(int lineNumber, String errorType, String rawRow, String detail) {
            this.lineNumber = lineNumber;
            this.errorType = errorType;
            this.rawRow = rawRow;
            this.detail = detail;
        }

        public int getLineNumber() {
            return lineNumber;
        }

        public String getErrorType() {
            return errorType;
        }

        public String getRawRow() {
            return rawRow;
        }

        public String getDetail() {
            return detail;
        }
    }

    // Generates a 200-row CSV file (1 header + 200 data rows = 201 lines) with controlled bad rows
    public static void generateTwoHundredRowCsv(Path inputCsv) throws IOException {
        String[] modes = {"UPI", "CARD", "NEFT", "IMPS"};
        List<String> lines = new ArrayList<>(201);
        lines.add("paymentId,paymentMode,amount,status");

        for (int i = 1; i <= 200; i++) {
            String id = String.format("PAY-%04d", i);
            String mode = modes[i % modes.length];

            if (i % 25 == 0) {
                // Triggers NumberFormatException wrapped in InvalidAmountException (chained cause)
                lines.add(id + "," + mode + ",NOT_A_NUMBER,SETTLED");
            } else if (i % 30 == 0) {
                // Triggers InvalidAmountException (negative / zero amount)
                lines.add(id + "," + mode + ",-150.00,SETTLED");
            } else if (i % 40 == 0) {
                // Triggers ValidationException (unsupported payment mode)
                lines.add(id + ",CASH," + (1000 + i) + ",SETTLED");
            } else if (i % 50 == 0) {
                // Triggers ReconciliationException (mismatched status)
                lines.add(id + "," + mode + "," + (2000 + i) + ",MISMATCH");
            } else {
                double amt = Math.round((500.0 + (i * 12.5)) * 100.0) / 100.0;
                lines.add(id + "," + mode + "," + amt + ",SETTLED");
            }
        }
        Files.write(inputCsv, lines, StandardCharsets.UTF_8);
    }

    private static PaymentRecord parseAndValidateRow(int lineNumber, String line) throws PaymentException {
        String[] parts = line.split(",", -1);
        if (parts.length != 4) {
            throw new ValidationException("Expected 4 columns but found " + parts.length);
        }

        String id = parts[0].trim();
        String mode = parts[1].trim();
        String rawAmount = parts[2].trim();
        String status = parts[3].trim();

        if (!Set.of("UPI", "CARD", "NEFT", "IMPS").contains(mode)) {
            throw new ValidationException("Unsupported payment mode: " + mode);
        }

        final double amount;
        try {
            amount = Double.parseDouble(rawAmount);
        } catch (NumberFormatException nfe) {
            // Chaining NumberFormatException as cause of custom checked InvalidAmountException
            throw new InvalidAmountException("Non-numeric amount '" + rawAmount + "' on line " + lineNumber, nfe);
        }

        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount <= 0.0) {
            throw new InvalidAmountException("Amount must be positive, got " + amount + " on line " + lineNumber);
        }

        if ("MISMATCH".equalsIgnoreCase(status)) {
            throw new ReconciliationException("Settlement mismatch for " + id);
        }

        return new PaymentRecord(id, mode, amount, status);
    }

    // Task 4: Anti-pattern removal
    // BEFORE (anti-patterns):
    //   try { riskyOperation(); } catch (Exception e) { /* swallowed exception! */ }
    //
    // AFTER (fixed): catch specific exceptions, log/record with context, never silently swallow
    public static Optional<String> safeLookupSettlementRef(String paymentId) {
        try {
            if (paymentId == null || paymentId.isBlank()) {
                throw new IllegalArgumentException("paymentId cannot be blank");
            }
            return Optional.of("REF-" + paymentId);
        } catch (IllegalArgumentException ex) {
            System.err.println("[WARN] Invalid lookup key '" + paymentId + "': " + ex.getMessage());
            return Optional.empty();
        }
    }

    public static void main(String[] args) throws IOException {
        Path inputCsv = Paths.get("payments_200.csv");
        Path auditLog = Paths.get("audit_close_order.log");
        Path outputReport = Paths.get("payment_ingestion_output.txt");

        generateTwoHundredRowCsv(inputCsv);

        List<PaymentRecord> validRecords = new ArrayList<>();
        List<IngestionError> errors = new ArrayList<>();
        List<String> closeOrder = new ArrayList<>();

        // Task 2: try-with-resources declares BufferedReader first, AuditWriter second.
        // Java closes resources in REVERSE order of declaration: AuditWriter first, then BufferedReader.
        try (TrackedBufferedReader trackedReader = new TrackedBufferedReader(inputCsv, closeOrder);
             AuditWriter auditWriter = new AuditWriter(auditLog, closeOrder)) {

            BufferedReader br = trackedReader.reader();
            String header = br.readLine();
            auditWriter.writeAudit("Started ingestion with header: " + header);

            String line;
            int lineNumber = 1;
            while ((line = br.readLine()) != null) {
                lineNumber++;
                try {
                    PaymentRecord record = parseAndValidateRow(lineNumber, line);
                    validRecords.add(record);
                } catch (InvalidAmountException ex) {
                    // Task 3: More specific subclass caught BEFORE parent ValidationException / PaymentException
                    String causeInfo = ex.getCause() != null
                            ? ex.getCause().getClass().getSimpleName() + ": " + ex.getCause().getMessage()
                            : "none";
                    errors.add(new IngestionError(lineNumber, "InvalidAmountException", line,
                            ex.getMessage() + " [cause=" + causeInfo + "]"));
                    auditWriter.writeAudit("Line " + lineNumber + " InvalidAmountException -> " + ex.getMessage());
                } catch (ValidationException ex) {
                    errors.add(new IngestionError(lineNumber, "ValidationException", line, ex.getMessage()));
                    auditWriter.writeAudit("Line " + lineNumber + " ValidationException -> " + ex.getMessage());
                } catch (ReconciliationException ex) {
                    errors.add(new IngestionError(lineNumber, "ReconciliationException", line, ex.getMessage()));
                    auditWriter.writeAudit("Line " + lineNumber + " ReconciliationException -> " + ex.getMessage());
                } catch (PaymentException ex) {
                    // Parent fallback caught LAST
                    errors.add(new IngestionError(lineNumber, "PaymentException", line, ex.getMessage()));
                    auditWriter.writeAudit("Line " + lineNumber + " PaymentException -> " + ex.getMessage());
                }
            }
            auditWriter.writeAudit("Finished ingestion. Valid=" + validRecords.size() + ", Errors=" + errors.size());
        }

        // Task 5: Stream aggregations with Collectors.groupingBy
        Map<String, Long> failuresPerErrorType = errors.stream()
                .collect(Collectors.groupingBy(IngestionError::getErrorType, Collectors.counting()));

        Map<String, Double> totalAmountPerPaymentMode = validRecords.stream()
                .collect(Collectors.groupingBy(
                        PaymentRecord::getPaymentMode,
                        Collectors.summingDouble(PaymentRecord::getAmount)
                ));

        List<String> outputLines = new ArrayList<>();
        outputLines.add("=== PAYMENT SETTLEMENT INGESTION REPORT ===");
        outputLines.add("Total data rows read : 200");
        outputLines.add("Valid records        : " + validRecords.size());
        outputLines.add("Failed records       : " + errors.size());
        outputLines.add("");
        outputLines.add("--- Closing Order (try-with-resources) ---");
        outputLines.addAll(closeOrder);
        outputLines.add("");
        outputLines.add("--- Failures per Error Type ---");
        failuresPerErrorType.forEach((type, count) ->
                outputLines.add(String.format("  %-26s : %d", type, count)));
        outputLines.add("");
        outputLines.add("--- Total Settled Amount per Payment Mode ---");
        totalAmountPerPaymentMode.forEach((mode, sum) ->
                outputLines.add(String.format("  %-10s : %.2f", mode, sum)));
        outputLines.add("");
        outputLines.add("--- Error Details ---");
        for (IngestionError err : errors) {
            outputLines.add(String.format("  Row %d [%s]: %s", err.getLineNumber(), err.getErrorType(), err.getDetail()));
        }

        Files.write(outputReport, outputLines, StandardCharsets.UTF_8);
        outputLines.forEach(System.out::println);
        System.out.println("\nSample ref lookup: " + safeLookupSettlementRef("PAY-0001").orElse("N/A"));
    }
}
