package com.globeot.globeotback.admin.service;

import com.globeot.globeotback.admin.dto.AdminApproveRequest;
import com.globeot.globeotback.admin.dto.AdminApproveResponse;
import com.globeot.globeotback.admin.dto.AdminSubmissionDto;
import com.globeot.globeotback.application.domain.Application;
import com.globeot.globeotback.application.enums.EnglishTestType;
import com.globeot.globeotback.application.enums.Status;
import com.globeot.globeotback.application.repository.ApplicationRepository;
import com.globeot.globeotback.application.score.ScoreCalculator;
import com.globeot.globeotback.global.exception.CustomException;
import com.globeot.globeotback.global.exception.ErrorCode;
import com.globeot.globeotback.user.domain.User;
import com.globeot.globeotback.user.enums.UserRole;
import com.globeot.globeotback.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminVerificationService {

    static final String REJECT_SUBJECT = "[글로벗] 성적 인증을 한 번만 더 부탁드려요";

    private final ApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final JavaMailSender mailSender;

    @Value("${app.notify.front-url:https://globeot.vercel.app}")
    private String frontUrl;

    /** 관리자(users.role = ADMIN)가 아니면 403 */
    public void checkAdmin(Long userId) {
        if (userId == null) {
            throw new CustomException(ErrorCode.UNAUTHORIZED_USER);
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.ADMIN_ONLY));
        if (user.getDeletedAt() != null || user.getRole() != UserRole.ADMIN) {
            throw new CustomException(ErrorCode.ADMIN_ONLY);
        }
    }

    /** 제출 전체 (최신순) */
    @Transactional(readOnly = true)
    public List<AdminSubmissionDto> getSubmissions(Long adminId) {
        checkAdmin(adminId);
        return applicationRepository.findByDeletedAtIsNullOrderByCreatedAtDesc().stream()
                .map(AdminSubmissionDto::from)
                .toList();
    }

    /** 점수 등록: 공식 환산표로 계산해 저장하고 APPROVED 로 바꾼다. 이미 승인된 건은 덮어쓴다 */
    @Transactional
    public AdminApproveResponse approve(Long adminId, Long applicationId, AdminApproveRequest request) {
        checkAdmin(adminId);
        Application application = findApplication(applicationId);

        double gpaPercent;
        double toeflNew;
        try {
            gpaPercent = ScoreCalculator.gpaToPercentile(request.getGpa());
            toeflNew = ScoreCalculator.toToeflNew(application.getEnglishTestType(), request.getLanguageScore());
        } catch (IllegalArgumentException e) {
            throw new CustomException(ErrorCode.INVALID_SCORE);
        }
        double convertedScore = ScoreCalculator.convertedScore(gpaPercent, toeflNew);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        application.setGpa(gpaPercent);
        application.setEnglishScore(String.format("%.1f", request.getLanguageScore()));
        application.setConvertedScore(convertedScore);
        application.setStatus(Status.APPROVED);
        application.setApprovedAt(now);
        application.setUpdatedAt(now);

        log.info("관리자 점수 등록: adminId={}, applicationId={}, convertedScore={}",
                adminId, applicationId, convertedScore);

        return new AdminApproveResponse(application.getId(), gpaPercent,
                request.getLanguageScore(), convertedScore, now);
    }

    /**
     * 누락 처리: 지원자에게 반려 안내 메일을 보낸 뒤 지원서를 삭제한다 (재제출할 수 있도록).
     * 메일 발송에 실패하면 삭제하지 않는다.
     */
    @Transactional
    public void reject(Long adminId, Long applicationId, String type) {
        checkAdmin(adminId);
        String missing = switch (type == null ? "" : type.trim().toLowerCase()) {
            case "gpa" -> "어학 성적은 잘 확인됐습니다.\n"
                    + "다만 학업 성적이 보이지 않아, 학업 성적이 보이는 화면으로 다시 한번 제출 부탁드려요!";
            case "language" -> "학업 성적은 잘 확인됐습니다.\n"
                    + "다만 어학 성적이 보이지 않아, 어학 성적이 보이는 성적표로 다시 한번 제출 부탁드려요!";
            case "both" -> "제출해주신 서류에서 학업 성적과 어학 성적이 보이지 않아,\n"
                    + "두 가지 모두 보이는 화면으로 다시 한번 제출 부탁드려요!";
            default -> throw new CustomException(ErrorCode.INVALID_REJECT_TYPE);
        };

        Application application = findApplication(applicationId);
        User user = application.getUser();
        if (user != null && user.getEmail() != null && !user.getEmail().isBlank()) {
            sendRejectMail(user.getEmail(), missing);
        }

        applicationRepository.delete(application);
        log.info("관리자 누락 처리: adminId={}, applicationId={}, type={}", adminId, applicationId, type);
    }

    private Application findApplication(Long applicationId) {
        return applicationRepository.findById(applicationId)
                .filter(a -> a.getDeletedAt() == null)
                .orElseThrow(() -> new CustomException(ErrorCode.APPLICATION_NOT_FOUND));
    }

    private void sendRejectMail(String email, String missing) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(email);
            message.setSubject(REJECT_SUBJECT);
            message.setText(rejectBody(missing, frontUrl + "/application-db"));
            mailSender.send(message);
        } catch (Exception e) {
            log.warn("반려 안내 메일 발송 실패: {}", e.getMessage());
            throw new CustomException(ErrorCode.EMAIL_SEND_FAILED);
        }
    }

    /** reason: 누락 종류별 안내 문단 */
    static String rejectBody(String reason, String resubmitUrl) {
        return "안녕하세요, 글로벗입니다 :)\n\n"
                + "글로벗에 지원 정보를 등록해 주셔서 감사합니다.\n\n"
                + reason + "\n\n"
                + "아래 내용을 참고해서 다시 제출해 주시면\n"
                + "바로 확인 후 랭킹 반영하겠습니다!\n\n"
                + "- 학업 성적: 누적 평점(4.3 만점)이 보이는 화면\n"
                + "- 어학 성적: Overall 점수가 보이는 성적표\n\n"
                + "다시 제출하기: " + resubmitUrl + "\n\n"
                + "교환학생 준비를 글로벗이 응원합니다!\n\n"
                + "글로벗 드림";
    }
}
