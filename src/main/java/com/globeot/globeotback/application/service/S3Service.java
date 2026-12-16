package com.globeot.globeotback.application.service;

import com.globeot.globeotback.global.exception.CustomException;
import com.globeot.globeotback.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class S3Service {

    @Value("${aws.s3.bucket}")
    private String bucket;

    @Value("${aws.s3.region}")
    private String region;

    /** 게시글 이미지 업로드 (jpg, png, heic) */
    public String upload(MultipartFile file) {
        return upload(file, UploadFileType.IMAGES);
    }

    /** 지원서 증빙 업로드 (jpg, png, heic, pdf) */
    public String uploadDocument(MultipartFile file) {
        return upload(file, UploadFileType.DOCUMENTS);
    }

    /**
     * 파일 앞부분(매직 바이트)으로 실제 형식을 확인한다. 허용하지 않는 형식이면 INVALID_FILE_TYPE.
     * 여러 파일을 올릴 때 하나라도 잘못되면 아무것도 올리지 않도록, 업로드 전에 먼저 호출할 수 있다.
     */
    public UploadFileType validate(MultipartFile file, Set<UploadFileType> allowed) {
        ErrorCode error = allowed.contains(UploadFileType.PDF)
                ? ErrorCode.INVALID_FILE_TYPE
                : ErrorCode.INVALID_IMAGE_TYPE;
        if (file == null || file.isEmpty()) {
            throw new CustomException(error);
        }
        byte[] header;
        try (InputStream in = file.getInputStream()) {
            header = in.readNBytes(UploadFileType.HEADER_SIZE);
        } catch (IOException e) {
            throw new CustomException(error);
        }
        return UploadFileType.detect(header)
                .filter(allowed::contains)
                .orElseThrow(() -> new CustomException(error));
    }

    private String upload(MultipartFile file, Set<UploadFileType> allowed) {
        UploadFileType type = validate(file, allowed);
        // 원본 파일명은 쓰지 않는다 (특수문자·경로 문자 방지). 확장자와 Content-Type 은 실제 형식 기준
        String fileName = UUID.randomUUID() + "." + type.getExtension();

        try {
            S3Client s3 = S3Client.builder()
                    .region(software.amazon.awssdk.regions.Region.of(region))
                    .credentialsProvider(DefaultCredentialsProvider.create())
                    .build();

            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(fileName)
                    .contentType(type.getContentType())
                    .build();

            s3.putObject(
                    putObjectRequest,
                    RequestBody.fromInputStream(file.getInputStream(), file.getSize())
            );

            return "https://" + bucket + ".s3." + region + ".amazonaws.com/" + fileName;

        } catch (Exception e) {
            e.printStackTrace(); // 로그 남기는 건 유지하는 게 좋음
            throw new CustomException(ErrorCode.S3_UPLOAD_FAILED);
        }
    }
}