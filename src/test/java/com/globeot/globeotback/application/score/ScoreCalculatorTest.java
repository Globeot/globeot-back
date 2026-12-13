package com.globeot.globeotback.application.score;

import com.globeot.globeotback.application.enums.EnglishTestType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 운영진이 손으로 승인했던 실제 값과 같게 계산되는지 확인 */
class ScoreCalculatorTest {

    private double calc(double gpa, EnglishTestType type, double score) {
        return ScoreCalculator.convertedScore(
                ScoreCalculator.gpaToPercentile(gpa), ScoreCalculator.toToeflNew(type, score));
    }

    @Test
    void 학점_백분위_환산표() {
        assertThat(ScoreCalculator.gpaToPercentile(4.30)).isEqualTo(100.0);
        assertThat(ScoreCalculator.gpaToPercentile(4.08)).isEqualTo(98.3);
        assertThat(ScoreCalculator.gpaToPercentile(3.73)).isEqualTo(95.1);
        assertThat(ScoreCalculator.gpaToPercentile(3.71)).isEqualTo(94.9);
        assertThat(ScoreCalculator.gpaToPercentile(3.34)).isEqualTo(90.9);
        assertThat(ScoreCalculator.gpaToPercentile(0.00)).isEqualTo(55.8);
    }

    @Test
    void 기존_승인건과_같은_환산점수() {
        assertThat(calc(4.30, EnglishTestType.TOEFL, 5.5)).isEqualTo(95.83);
        assertThat(calc(3.71, EnglishTestType.TOEFL, 5.0)).isEqualTo(89.12);
        assertThat(calc(3.83, EnglishTestType.TOEFL, 6.0)).isEqualTo(98.00);
        assertThat(calc(3.95, EnglishTestType.TOEFL, 4.5)).isEqualTo(86.00);
        assertThat(calc(3.86, EnglishTestType.TOEFL, 5.0)).isEqualTo(89.77);
    }

    @Test
    void IELTS는_개정_TOEFL로_바꿔서_계산() {
        assertThat(ScoreCalculator.toToeflNew(EnglishTestType.IELTS, 6.5)).isEqualTo(4.5);
        assertThat(ScoreCalculator.toToeflNew(EnglishTestType.IELTS, 8.0)).isEqualTo(6.0);
        assertThatThrownBy(() -> ScoreCalculator.toToeflNew(EnglishTestType.IELTS, 5.5))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 범위_밖_점수는_거부() {
        assertThatThrownBy(() -> ScoreCalculator.gpaToPercentile(4.31)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ScoreCalculator.toToeflNew(EnglishTestType.TOEFL, 5.3)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ScoreCalculator.toToeflNew(EnglishTestType.TOEFL, 100)).isInstanceOf(IllegalArgumentException.class);
    }
}
