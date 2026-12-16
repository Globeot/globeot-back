package com.globeot.globeotback.application.upload;

import com.globeot.globeotback.application.service.UploadFileType;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class UploadFileTypeTest {

    private static byte[] bytes(int... v) {
        byte[] b = new byte[v.length];
        for (int i = 0; i < v.length; i++) b[i] = (byte) v[i];
        return b;
    }

    @Test
    void 허용_형식을_매직바이트로_판별한다() {
        assertThat(UploadFileType.detect(bytes(0xFF, 0xD8, 0xFF, 0xE0, 0, 0, 0, 0, 0, 0, 0, 0)))
                .contains(UploadFileType.JPEG);
        assertThat(UploadFileType.detect(bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0)))
                .contains(UploadFileType.PNG);
        assertThat(UploadFileType.detect("%PDF-1.7\n%abc".getBytes(StandardCharsets.US_ASCII)))
                .contains(UploadFileType.PDF);
        byte[] heic = new byte[12];
        System.arraycopy("ftypheic".getBytes(StandardCharsets.US_ASCII), 0, heic, 4, 8);
        assertThat(UploadFileType.detect(heic)).contains(UploadFileType.HEIC);
    }

    @Test
    void 그_외_형식은_거부한다() {
        assertThat(UploadFileType.detect("<html><script>".getBytes(StandardCharsets.US_ASCII))).isEqualTo(Optional.empty());
        assertThat(UploadFileType.detect("<svg xmlns=".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        assertThat(UploadFileType.detect(bytes(0x47, 0x49, 0x46, 0x38, 0x39, 0x61))).isEmpty(); // GIF
        assertThat(UploadFileType.detect(new byte[0])).isEmpty();
        assertThat(UploadFileType.detect(null)).isEmpty();
    }

    @Test
    void 게시글은_이미지만_지원서는_PDF까지() {
        assertThat(UploadFileType.IMAGES).doesNotContain(UploadFileType.PDF);
        assertThat(UploadFileType.DOCUMENTS).contains(UploadFileType.PDF);
    }
}
