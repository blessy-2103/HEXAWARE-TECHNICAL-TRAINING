import java.util.*;
import java.util.function.*;
import java.util.stream.Collectors;

public class FeeDiscountEngineSet2 {

    // Task 1: Custom @FunctionalInterface with default and static helper methods
    @FunctionalInterface
    public interface DiscountRule {
        double apply(double fee);

        default DiscountRule andThenDiscount(DiscountRule next) {
            Objects.requireNonNull(next, "next rule must not be null");
            return currentFee -> next.apply(this.apply(currentFee));
        }

        static DiscountRule percentageDiscount(double percentOff) {
            if (percentOff < 0.0 || percentOff > 100.0) {
                throw new IllegalArgumentException("Discount percentage must be between 0 and 100");
            }
            return currentFee -> Math.max(0.0, currentFee * (1.0 - percentOff / 100.0));
        }

        static DiscountRule flatDiscount(double amountOff) {
            if (amountOff < 0.0) {
                throw new IllegalArgumentException("Flat discount cannot be negative");
            }
            return currentFee -> Math.max(0.0, currentFee - amountOff);
        }
    }

    public static class StudentFeeRecord {
        private final String studentId;
        private final String studentName;
        private final double baseFee;
        private final boolean earlyBird;
        private final boolean sibling;
        private final boolean meritScholarship;

        public StudentFeeRecord(String studentId, String studentName, double baseFee,
                                boolean earlyBird, boolean sibling, boolean meritScholarship) {
            this.studentId = studentId;
            this.studentName = studentName;
            this.baseFee = baseFee;
            this.earlyBird = earlyBird;
            this.sibling = sibling;
            this.meritScholarship = meritScholarship;
        }

        public String getStudentId() {
            return studentId;
        }

        public String getStudentName() {
            return studentName;
        }

        public double getBaseFee() {
            return baseFee;
        }

        public boolean isEarlyBird() {
            return earlyBird;
        }

        public boolean isSibling() {
            return sibling;
        }

        public boolean isMeritScholarship() {
            return meritScholarship;
        }

        public double applySiblingWaiver(double currentFee) {
            return Math.max(0.0, currentFee - 2500.0);
        }

        @Override
        public String toString() {
            return String.format("StudentFeeRecord{id='%s', name='%s', baseFee=%.2f, earlyBird=%s, sibling=%s, scholarship=%s}",
                    studentId, studentName, baseFee, earlyBird, sibling, meritScholarship);
        }
    }

    public static class FeeCalculator {
        public static double roundFee(double amount) {
            return Math.round(amount);
        }
    }

    public static class FeeAuditLogger {
        private final String channelPrefix;

        public FeeAuditLogger(String channelPrefix) {
            this.channelPrefix = channelPrefix;
        }

        public void log(String message) {
            System.out.println(channelPrefix + " " + message);
        }
    }

    // Procedural implementation (Task 3 "Before")
    public static List<String> generateDiscountSummaryProcedural(List<StudentFeeRecord> records) {
        List<String> summaries = new ArrayList<>();
        if (records == null) {
            return summaries;
        }
        for (StudentFeeRecord record : records) {
            if (record != null && record.getBaseFee() >= 20000.0) {
                double fee = record.getBaseFee();
                if (record.isEarlyBird()) {
                    fee = fee * 0.90;
                }
                if (record.isSibling()) {
                    fee = fee - 2500.0;
                }
                if (record.isMeritScholarship()) {
                    fee = fee - 5000.0;
                }
                if (fee < 0.0) {
                    fee = 0.0;
                }
                long rounded = Math.round(fee);
                summaries.add(record.getStudentId() + " (" + record.getStudentName() + "): INR " + rounded);
            }
        }
        return summaries;
    }

    // Refactored functional implementation with lambdas, method references, and Optional (Task 3 "After")
    public static List<String> generateDiscountSummaryFunctional(List<StudentFeeRecord> records) {
        if (records == null) {
            return Collections.emptyList();
        }
        Predicate<StudentFeeRecord> eligibleForDiscount = r -> r.getBaseFee() >= 20000.0;
        Function<StudentFeeRecord, Long> computeFinalFee = record -> {
            double fee = record.getBaseFee();
            if (record.isEarlyBird()) {
                fee = DiscountRule.percentageDiscount(10.0).apply(fee);
            }
            if (record.isSibling()) {
                fee = ((UnaryOperator<Double>) record::applySiblingWaiver).apply(fee);
            }
            if (record.isMeritScholarship()) {
                fee = DiscountRule.flatDiscount(5000.0).apply(fee);
            }
            return FeeCalculator.roundFee(Math.max(0.0, fee));
        };

        return records.stream()
                .filter(Objects::nonNull)
                .filter(eligibleForDiscount)
                .map(record -> record.getStudentId() + " (" + record.getStudentName() + "): INR " + computeFinalFee.apply(record))
                .collect(Collectors.toList());
    }

    public static Optional<StudentFeeRecord> findStudentById(List<StudentFeeRecord> records, String studentId) {
        if (records == null || studentId == null) {
            return Optional.empty();
        }
        return records.stream()
                .filter(Objects::nonNull)
                .filter(r -> studentId.equals(r.getStudentId()))
                .findFirst();
    }

    // Task 5: Correct way to pass an optional discount override without taking Optional as a parameter
    public static double calculateFeeWithOptionalWaiver(StudentFeeRecord record, Double optionalWaiverAmount) {
        double base = record.getBaseFee();
        double waiver = Optional.ofNullable(optionalWaiverAmount).orElse(0.0);
        return Math.max(0.0, base - waiver);
    }

    public static void main(String[] args) {
        // Task 1: Three configured DiscountRule instances + custom default chaining
        DiscountRule earlyBirdRule = DiscountRule.percentageDiscount(10.0);
        DiscountRule siblingRule = fee -> Math.max(0.0, fee - 2500.0);
        DiscountRule scholarshipRule = DiscountRule.flatDiscount(5000.0);

        DiscountRule allDiscountsCustomChain = earlyBirdRule
                .andThenDiscount(siblingRule)
                .andThenDiscount(scholarshipRule);

        System.out.println("--- Task 1: Custom DiscountRule ---");
        System.out.printf("Base 60000 -> All rules chained: %.2f%n", allDiscountsCustomChain.apply(60000.0));

        // Task 2: Function.andThen vs compose (order comparison)
        Function<Double, Double> earlyBird10Percent = fee -> fee * 0.90;
        Function<Double, Double> scholarship5000Flat = fee -> Math.max(0.0, fee - 5000.0);

        // andThen: earlyBird10Percent runs FIRST, then scholarship5000Flat runs SECOND
        Function<Double, Double> andThenPipeline = earlyBird10Percent.andThen(scholarship5000Flat);

        // compose: argument (scholarship5000Flat) runs FIRST, then earlyBird10Percent runs SECOND
        Function<Double, Double> composePipeline = earlyBird10Percent.compose(scholarship5000Flat);

        double sampleTuition = 50000.0;
        System.out.println("\n--- Task 2: Function.andThen vs compose ---");
        System.out.printf("Tuition: %.2f | andThen (10%% off then -5000): %.2f%n",
                sampleTuition, andThenPipeline.apply(sampleTuition));
        System.out.printf("Tuition: %.2f | compose (-5000 first then 10%% off): %.2f%n",
                sampleTuition, composePipeline.apply(sampleTuition));

        // Task 3: Procedural vs Functional comparison on sample records
        List<StudentFeeRecord> sampleStudents = List.of(
                new StudentFeeRecord("STU-01", "Ananya", 60000.0, true, true, false),
                new StudentFeeRecord("STU-02", "Rohan", 45000.0, false, false, true),
                new StudentFeeRecord("STU-03", "Meera", 15000.0, true, true, true),
                new StudentFeeRecord("STU-04", "Kabir", 50000.0, true, false, true)
        );

        System.out.println("\n--- Task 3: Procedural vs Functional Refactor ---");
        System.out.println("Procedural: " + generateDiscountSummaryProcedural(sampleStudents));
        System.out.println("Functional: " + generateDiscountSummaryFunctional(sampleStudents));

        // Task 4: All four kinds of method references in one example
        System.out.println("\n--- Task 4: All Four Method Reference Kinds ---");
        // 1. Static method reference: ClassName::staticMethod
        LongUnaryOperator roundAmountRef = FeeCalculator::roundFee;

        // 2. Bound instance method reference: instance::instanceMethod
        FeeAuditLogger auditLogger = new FeeAuditLogger("[AUDIT]");
        Consumer<String> logRef = auditLogger::log;

        // 3. Unbound instance method reference: ClassName::instanceMethod
        ToDoubleFunction<StudentFeeRecord> baseFeeRef = StudentFeeRecord::getBaseFee;

        // 4. Constructor reference: ClassName::new
        @FunctionalInterface
        interface StudentFeeFactory {
            StudentFeeRecord create(String id, String name, double fee, boolean eb, boolean sib, boolean sch);
        }
        StudentFeeFactory recordFactory = StudentFeeRecord::new;

        StudentFeeRecord newStudent = recordFactory.create("STU-05", "Diya", 42345.6, true, false, false);
        double rawBase = baseFeeRef.applyAsDouble(newStudent);
        long roundedBase = roundAmountRef.applyAsLong((long) Math.floor(rawBase));
        logRef.accept("Created " + newStudent.getStudentId() + " with rounded base fee: " + roundedBase);

        // Task 5: Optional misuse (anti-pattern) vs proper usage
        System.out.println("\n--- Task 5: Optional Misuse vs Proper Usage ---");
        Optional<StudentFeeRecord> lookup = findStudentById(sampleStudents, "STU-02");

        // Anti-pattern: checking isPresent() then calling get()
        if (lookup.isPresent()) {
            StudentFeeRecord r = lookup.get();
            System.out.println("[Anti-pattern isPresent+get] Found: " + r.getStudentName());
        }

        // Proper usage: map + ifPresentOrElse / orElse
        String studentLabel = findStudentById(sampleStudents, "STU-02")
                .map(r -> r.getStudentId() + " -> " + r.getStudentName())
                .orElse("Student record not found");
        System.out.println("[Proper map+orElse] " + studentLabel);

        System.out.printf("[Proper parameter handling] Fee with 1500 waiver: %.2f%n",
                calculateFeeWithOptionalWaiver(newStudent, 1500.0));
        System.out.printf("[Proper parameter handling] Fee with null waiver: %.2f%n",
                calculateFeeWithOptionalWaiver(newStudent, null));
    }
}
