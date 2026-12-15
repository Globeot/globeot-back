package com.globeot.globeotback.admin.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 누락 처리 요청. type: gpa(학업 성적 누락) | language(어학 성적표 누락) | both(둘 다 누락) */
@Getter
@NoArgsConstructor
public class AdminRejectRequest {

    @NotBlank
    private String type;
}
