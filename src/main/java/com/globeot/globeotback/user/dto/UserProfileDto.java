package com.globeot.globeotback.user.dto;

public record UserProfileDto(
        Long userId,
        String nickname,
        String email,
        com.globeot.globeotback.user.enums.ExchangeStatus exchangeStatus,
        /** USER | ADMIN (관리자 메뉴 노출용. 실제 권한 검사는 서버에서) */
        com.globeot.globeotback.user.enums.UserRole role
) {}