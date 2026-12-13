package com.globeot.globeotback.admin.controller;

import com.globeot.globeotback.admin.dto.AdminApproveRequest;
import com.globeot.globeotback.admin.dto.AdminApproveResponse;
import com.globeot.globeotback.admin.dto.AdminRejectRequest;
import com.globeot.globeotback.admin.dto.AdminSubmissionDto;
import com.globeot.globeotback.admin.service.AdminVerificationService;
import com.globeot.globeotback.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 관리자 성적 검수 (users.role = ADMIN 만 사용 가능) */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/verifications")
public class AdminVerificationController {

    private final AdminVerificationService adminVerificationService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AdminSubmissionDto>>> getSubmissions(
            @AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(ApiResponse.onSuccess(adminVerificationService.getSubmissions(userId)));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<AdminApproveResponse>> approve(
            @PathVariable Long id,
            @Valid @RequestBody AdminApproveRequest request,
            @AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(ApiResponse.onSuccess(adminVerificationService.approve(userId, id, request)));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<String>> reject(
            @PathVariable Long id,
            @Valid @RequestBody AdminRejectRequest request,
            @AuthenticationPrincipal Long userId) {
        adminVerificationService.reject(userId, id, request.getType());
        return ResponseEntity.ok(ApiResponse.onSuccess("반려 안내 메일을 보내고 지원서를 삭제했습니다."));
    }
}
