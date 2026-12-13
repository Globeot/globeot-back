package com.globeot.globeotback.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;

/** 점수 등록 결과: 서버가 공식 환산표로 계산한 값 */
@Getter
@AllArgsConstructor
public class AdminApproveResponse {
    private Long id;
    private Double gpaPercent;
    private Double languageScore;
    private Double convertedScore;
    private LocalDateTime approvedAt;
}
