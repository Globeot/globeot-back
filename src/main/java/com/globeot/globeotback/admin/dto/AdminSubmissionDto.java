package com.globeot.globeotback.admin.dto;

import com.globeot.globeotback.application.domain.Application;
import com.globeot.globeotback.application.enums.EnglishTestType;
import com.globeot.globeotback.application.enums.Status;
import com.globeot.globeotback.user.domain.User;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/** 관리자 성적 검수 목록의 한 건 (프론트 types/verification.ts 의 Submission) */
@Getter
@Builder
public class AdminSubmissionDto {

    private Long id;
    private String nickname;
    private String email;
    /** TOEFL_NEW | IELTS (개정 전 TOEFL은 더 이상 받지 않음) */
    private String testType;
    private String semester;
    private LocalDateTime submittedAt;
    /** pending | approved */
    private String status;
    private String gpaImageUrl;
    private String languageImageUrl;
    private Double convertedScore;
    private LocalDateTime approvedAt;

    public static AdminSubmissionDto from(Application application) {
        User user = application.getUser();
        boolean approved = application.getStatus() == Status.APPROVED;
        return AdminSubmissionDto.builder()
                .id(application.getId())
                .nickname(user != null ? user.getNickname() : null)
                .email(user != null ? user.getEmail() : null)
                .testType(application.getEnglishTestType() == EnglishTestType.IELTS ? "IELTS" : "TOEFL_NEW")
                .semester(application.getSemester())
                .submittedAt(application.getCreatedAt())
                .status(approved ? "approved" : "pending")
                .gpaImageUrl(application.getGpaImageUrl())
                .languageImageUrl(application.getEnglishTestImageUrl())
                .convertedScore(approved ? application.getConvertedScore() : null)
                .approvedAt(approved ? application.getApprovedAt() : null)
                .build();
    }
}
