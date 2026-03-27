/**
 * EvaluationResult.java
 * Plain data class holding the outcome of a quiz attempt.
 */
public class EvaluationResult {
    public final int correct;
    public final int wrong;
    public final int skipped;
    public final int score;         // same as correct (1 mark per correct answer)
    public final int percentage;    // 0-100
    public final String verdict;    // "PASS" or "FAIL"

    public EvaluationResult(int correct, int wrong, int skipped,
                             int score, int percentage, String verdict) {
        this.correct    = correct;
        this.wrong      = wrong;
        this.skipped    = skipped;
        this.score      = score;
        this.percentage = percentage;
        this.verdict    = verdict;
    }

    @Override
    public String toString() {
        return String.format(
            "EvaluationResult{score=%d, correct=%d, wrong=%d, skipped=%d, pct=%d%%, verdict=%s}",
            score, correct, wrong, skipped, percentage, verdict
        );
    }
}
