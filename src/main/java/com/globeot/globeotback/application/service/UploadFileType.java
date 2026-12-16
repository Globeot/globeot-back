package com.globeot.globeotback.application.service;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

/**
 * 업로드를 허용하는 파일 형식.
 * 파일 이름·클라이언트가 보낸 Content-Type 은 조작할 수 있으므로 파일 앞부분(매직 바이트)으로 판별한다.
 */
public enum UploadFileType {

    JPEG("jpg", "image/jpeg"),
    PNG("png", "image/png"),
    HEIC("heic", "image/heic"),
    PDF("pdf", "application/pdf");

    /** 게시글 이미지 */
    public static final Set<UploadFileType> IMAGES = Set.of(JPEG, PNG, HEIC);
    /** 지원서 증빙 (성적표는 PDF 로 받는 경우가 많음) */
    public static final Set<UploadFileType> DOCUMENTS = Set.of(JPEG, PNG, HEIC, PDF);

    /** 판별에 필요한 앞부분 바이트 수 */
    public static final int HEADER_SIZE = 12;

    private static final Set<String> HEIC_BRANDS =
            Set.of("heic", "heix", "hevc", "hevx", "heim", "heis", "mif1", "msf1");

    private final String extension;
    private final String contentType;

    UploadFileType(String extension, String contentType) {
        this.extension = extension;
        this.contentType = contentType;
    }

    public String getExtension() {
        return extension;
    }

    public String getContentType() {
        return contentType;
    }

    public static Optional<UploadFileType> detect(byte[] header) {
        if (header == null) {
            return Optional.empty();
        }
        if (startsWith(header, 0xFF, 0xD8, 0xFF)) {
            return Optional.of(JPEG);
        }
        if (startsWith(header, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) {
            return Optional.of(PNG);
        }
        if (startsWith(header, '%', 'P', 'D', 'F', '-')) {
            return Optional.of(PDF);
        }
        // HEIC: [4바이트 크기]["ftyp"][브랜드 4바이트]
        if (header.length >= 12
                && "ftyp".equals(ascii(header, 4, 8))
                && HEIC_BRANDS.contains(ascii(header, 8, 12))) {
            return Optional.of(HEIC);
        }
        return Optional.empty();
    }

    private static boolean startsWith(byte[] data, int... prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if ((data[i] & 0xFF) != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static String ascii(byte[] data, int from, int to) {
        return new String(Arrays.copyOfRange(data, from, to), StandardCharsets.US_ASCII);
    }
}
