package com.globeot.globeotback.admin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 점수 등록 요청.
 * 백분위·환산점수는 서버가 공식 환산표로 계산하므로 프론트가 보낸 gpaPercent, convertedScore 는 쓰지 않는다.
 */
@Getter
@NoArgsConstructor
public class AdminApproveRequest {

    /** 학점 원점수 (4.3 만점, 예: 3.92) */
    @NotNull
    private Double gpa;

    /** 어학 원점수 (TOEFL 1.0~6.0 / IELTS 6.0~9.0, 0.5 단위) */
    @NotNull
    private Double languageScore;
}
