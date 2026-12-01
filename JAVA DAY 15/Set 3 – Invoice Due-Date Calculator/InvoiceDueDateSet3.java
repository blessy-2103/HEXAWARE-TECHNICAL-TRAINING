import java.time.*;
import java.time.format.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.*;
import java.util.stream.Collectors;

public class InvoiceDueDateSet3 {

    static class Invoice {
        private final String invoiceId;
        private final String customerZone;
        private final LocalDate invoiceDate;
        private final double amount;

        public Invoice(String invoiceId, String customerZone, LocalDate invoiceDate, double amount) {
            this.invoiceId = invoiceId;
            this.customerZone = customerZone;
            this.invoiceDate = invoiceDate;
            this.amount = amount;
        }

        public String getInvoiceId() {
            return invoiceId;
        }

        public String getCustomerZone() {
            return customerZone;
        }

        public LocalDate getInvoiceDate() {
            return invoiceDate;
        }

        public double getAmount() {
            return amount;
        }

        // Task 1: Due date (invoice date + 30 days using Period) and overdue days (using ChronoUnit)
        public LocalDate calculateDueDate() {
            return invoiceDate.plus(Period.ofDays(30));
        }

        public long calculateOverdueDays(LocalDate referenceDate) {
            long days = ChronoUnit.DAYS.between(calculateDueDate(), referenceDate);
            return Math.max(0L, days);
        }

        @Override
        public String toString() {
            return String.format("%s [zone=%s, issued=%s, due=%s, amount=%.2f]",
                    invoiceId, customerZone, invoiceDate, calculateDueDate(), amount);
        }
    }

    // Task 2: Convert a UTC Instant across UTC, Asia/Kolkata, and America/New_York
    public static Map<String, ZonedDateTime> convertAcrossZones(Instant utcInstant) {
        Map<String, ZonedDateTime> result = new LinkedHashMap<>();
        result.put("UTC", utcInstant.atZone(ZoneOffset.UTC));
        result.put("Asia/Kolkata", utcInstant.atZone(ZoneId.of("Asia/Kolkata")));
        result.put("America/New_York", utcInstant.atZone(ZoneId.of("America/New_York")));
        return result;
    }

    // Task 3: Next working day skipping Saturday, Sunday, and supplied holidays
    public static LocalDate getNextWorkingDay(LocalDate startDate, Set<LocalDate> holidays) {
        Objects.requireNonNull(startDate, "startDate must not be null");
        Set<LocalDate> holidaySet = holidays == null ? Collections.emptySet() : holidays;

        LocalDate candidate = startDate.plusDays(1);
        while (candidate.getDayOfWeek() == DayOfWeek.SATURDAY
                || candidate.getDayOfWeek() == DayOfWeek.SUNDAY
                || holidaySet.contains(candidate)) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }

    // Task 4: Format and parse dates with two DateTimeFormatter patterns & handle DateTimeParseException
    public static Optional<LocalDate> parseDateSafely(String rawDate, DateTimeFormatter formatter) {
        try {
            return Optional.of(LocalDate.parse(rawDate, formatter));
        } catch (DateTimeParseException ex) {
            System.out.printf("Parse failure for '%s': %s%n", rawDate, ex.getMessage());
            return Optional.empty();
        }
    }

    public static void main(String[] args) {
        LocalDate billingReferenceDate = LocalDate.of(2026, 12, 1);

        Set<LocalDate> companyHolidays = Set.of(
                LocalDate.of(2026, 1, 1),   // New Year's Day
                LocalDate.of(2026, 1, 26),  // Republic Day
                LocalDate.of(2026, 12, 25), // Christmas Day (Friday)
                LocalDate.of(2026, 12, 28)  // Boxing Day observed (Monday)
        );

        System.out.println("=== CASE 1: Time-Zone Conversion (Late-Night IST Date Rollover) ===");
        // 2026-12-01T20:30:00Z -> Dec 1 in UTC, Dec 2 (02:00 IST) in Kolkata, Dec 1 (15:30 EST) in New York
        Instant nightBillingCutoff = Instant.parse("2026-12-01T20:30:00Z");
        convertAcrossZones(nightBillingCutoff).forEach((zone, zdt) ->
                System.out.printf("%-18s -> %s (Local Date: %s)%n", zone, zdt, zdt.toLocalDate())
        );

        System.out.println("\n=== CASE 2: US Daylight Saving Time (DST) Spring-Forward Boundary ===");
        // US DST starts 2026-03-08 at 02:00 EST -> jumps to 03:00 EDT (-05:00 to -04:00)
        Instant beforeDst = Instant.parse("2026-03-08T06:30:00Z");
        Instant afterDst = Instant.parse("2026-03-08T07:30:00Z");
        System.out.println("Before US DST (06:30Z): " + convertAcrossZones(beforeDst));
        System.out.println("After  US DST (07:30Z): " + convertAcrossZones(afterDst));

        System.out.println("\n=== CASE 3: Month-End & Leap-Year Boundary Due Dates (+30 Days) ===");
        Invoice jan31Invoice = new Invoice("INV-JAN31", "Asia/Kolkata", LocalDate.of(2026, 1, 31), 5000.0);
        Invoice leapFebInvoice = new Invoice("INV-LEAP24", "UTC", LocalDate.of(2024, 1, 31), 7500.0);
        System.out.println("Non-leap Jan 31, 2026 + 30 days -> " + jan31Invoice.calculateDueDate());
        System.out.println("Leap     Jan 31, 2024 + 30 days -> " + leapFebInvoice.calculateDueDate());

        System.out.println("\n=== CASE 4: Next Working Day Across Weekend + Multi-Day Holiday Bridge ===");
        // Thursday Dec 24, 2026 -> skips Fri Dec 25 (holiday), Sat Dec 26, Sun Dec 27, Mon Dec 28 (holiday) -> Tue Dec 29
        LocalDate dec24 = LocalDate.of(2026, 12, 24);
        LocalDate fridayNormal = LocalDate.of(2026, 12, 4);
        System.out.println("After Thu 2026-12-24 (holiday + weekend + holiday) -> " + getNextWorkingDay(dec24, companyHolidays));
        System.out.println("After Fri 2026-12-04 (standard weekend)            -> " + getNextWorkingDay(fridayNormal, companyHolidays));

        System.out.println("\n=== CASE 5: DateTimeFormatter Two Patterns & Invalid Date Exception Handling ===");
        DateTimeFormatter isoPattern = DateTimeFormatter.ISO_LOCAL_DATE;               // yyyy-MM-dd
        DateTimeFormatter customPattern = DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH);

        System.out.println("Formatted ISO    : " + billingReferenceDate.format(isoPattern));
        System.out.println("Formatted Custom : " + billingReferenceDate.format(customPattern));
        System.out.println("Valid parse      : " + parseDateSafely("15-Nov-2026", customPattern));
        System.out.println("Invalid parse    : " + parseDateSafely("31-Feb-2026", customPattern));

        System.out.println("\n=== CASE 6: Supplier, Consumer, BiPredicate & Overdue Sorting (Boundary: Due Today vs Overdue) ===");
        Supplier<Invoice> fallbackInvoiceSupplier = () ->
                new Invoice("INV-000", "UTC", LocalDate.of(2026, 10, 15), 2200.0);

        BiPredicate<Invoice, LocalDate> isStrictlyOverdue = (inv, refDate) -> inv.calculateOverdueDays(refDate) > 0;

        Consumer<Invoice> overdueAlertPrinter = inv ->
                System.out.printf("OVERDUE -> %s | Overdue by %d days%n",
                        inv, inv.calculateOverdueDays(billingReferenceDate));

        List<Invoice> invoices = new ArrayList<>(List.of(
                fallbackInvoiceSupplier.get(),
                new Invoice("INV-201", "Asia/Kolkata", LocalDate.of(2026, 11, 1), 4500.0),  // Due 2026-12-01 (0 days overdue boundary)
                new Invoice("INV-202", "America/New_York", LocalDate.of(2026, 10, 31), 9800.0), // Due 2026-11-30 (1 day overdue boundary)
                new Invoice("INV-203", "UTC", LocalDate.of(2026, 9, 20), 12500.0),          // Due 2026-10-20 (42 days overdue)
                new Invoice("INV-204", "Asia/Kolkata", LocalDate.of(2026, 11, 20), 3100.0)  // Due 2026-12-20 (not yet due)
        ));

        Comparator<Invoice> byOverdueDaysDesc = (first, second) ->
                Long.compare(second.calculateOverdueDays(billingReferenceDate),
                        first.calculateOverdueDays(billingReferenceDate));

        List<Invoice> overdueInvoices = invoices.stream()
                .filter(inv -> isStrictlyOverdue.test(inv, billingReferenceDate))
                .sorted(byOverdueDaysDesc)
                .collect(Collectors.toList());

        overdueInvoices.forEach(overdueAlertPrinter);
    }
}
