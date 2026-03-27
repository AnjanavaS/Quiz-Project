/**
 * QuizEvaluator.java
 * Handles auto-evaluation, score calculation, and pass/fail decision.
 */
public class QuizEvaluator {

    /**
     * Evaluates user answers against correct answers.
     *
     * @param userAnswers    Array of user-selected option indices (-1 = skipped/timeout)
     * @param correctAnswers Array of correct option indices
     * @param passMark       Minimum score needed to pass
     * @return               EvaluationResult containing all metrics
     */
    public static EvaluationResult evaluate(int[] userAnswers, int[] correctAnswers, int passMark) {
        if (userAnswers.length != correctAnswers.length) {
            throw new IllegalArgumentException("Answer array lengths must match.");
        }

        int correct = 0, wrong = 0, skipped = 0;

        for (int i = 0; i < userAnswers.length; i++) {
            if (userAnswers[i] == -1) {
                skipped++;
            } else if (userAnswers[i] == correctAnswers[i]) {
                correct++;
            } else {
                wrong++;
            }
        }

        int total = correctAnswers.length;
        int percentage = (int) Math.round((correct * 100.0) / total);
        String verdict = correct >= passMark ? "PASS" : "FAIL";

        return new EvaluationResult(correct, wrong, skipped, correct, percentage, verdict);
    }

    /**
     * Prints a formatted result report to console.
     */
    public static void printReport(String studentId, String studentName, EvaluationResult r) {
        System.out.println("=================================");
        System.out.println("  QUIZ RESULT REPORT");
        System.out.println("=================================");
        System.out.printf("  Student ID   : %s%n", studentId);
        System.out.printf("  Student Name : %s%n", studentName);
        System.out.println("---------------------------------");
        System.out.printf("  Score        : %d / %d%n", r.score, r.correct + r.wrong + r.skipped);
        System.out.printf("  Percentage   : %d%%%n", r.percentage);
        System.out.printf("  Correct      : %d%n", r.correct);
        System.out.printf("  Wrong        : %d%n", r.wrong);
        System.out.printf("  Skipped      : %d%n", r.skipped);
        System.out.printf("  Verdict      : %s%n", r.verdict);
        System.out.println("=================================");
    }
}
