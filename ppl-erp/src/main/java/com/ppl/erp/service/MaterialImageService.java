package com.ppl.erp.service;

import com.ppl.erp.common.BizException;
import com.ppl.erp.config.MinioProperties;
import com.ppl.erp.vo.MaterialImageVO;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.errors.ErrorResponseException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MaterialImageService {

    public static final String PREFIX = "materials/";
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            MediaType.IMAGE_PNG_VALUE,
            MediaType.IMAGE_JPEG_VALUE,
            MediaType.IMAGE_GIF_VALUE,
            "image/webp",
            "image/bmp"
    );

    private static final Map<String, String> CONTENT_TYPE_TO_EXT = Map.of(
            MediaType.IMAGE_PNG_VALUE, "png",
            MediaType.IMAGE_JPEG_VALUE, "jpg",
            MediaType.IMAGE_GIF_VALUE, "gif",
            "image/webp", "webp",
            "image/bmp", "bmp"
    );

    private static final Map<String, String> EXT_TO_CONTENT_TYPE = Map.of(
            "png", MediaType.IMAGE_PNG_VALUE,
            "jpg", MediaType.IMAGE_JPEG_VALUE,
            "jpeg", MediaType.IMAGE_JPEG_VALUE,
            "gif", MediaType.IMAGE_GIF_VALUE,
            "webp", "image/webp",
            "bmp", "image/bmp"
    );

    private final MinioClient minioClient;
    private final MinioProperties properties;

    public MaterialImageVO upload(MultipartFile file, String materialCode) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要上传的图片文件");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BizException("图片大小不能超过 10 MB");
        }

        String originalFilename = StringUtils.hasText(file.getOriginalFilename())
                ? file.getOriginalFilename().trim()
                : "material.png";
        String contentType = resolveContentType(file.getContentType(), originalFilename);
        if (!ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new BizException("仅支持 PNG、JPG、GIF、WEBP、BMP 格式的图片");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BizException("读取上传图片失败");
        }

        String ext = CONTENT_TYPE_TO_EXT.getOrDefault(contentType, "png");
        String safeCode = sanitizePathSegment(materialCode, "draft");
        String objectKey = PREFIX + safeCode + "/" + UUID.randomUUID() + "." + ext;

        try {
            ensureBucketExists();
            try (var stream = new ByteArrayInputStream(bytes)) {
                minioClient.putObject(
                        PutObjectArgs.builder()
                                .bucket(properties.getBucket())
                                .object(objectKey)
                                .stream(stream, bytes.length, -1)
                                .contentType(contentType)
                                .build()
                );
            }
            return new MaterialImageVO(
                    objectKey,
                    buildContentUrl(objectKey),
                    originalFilename,
                    contentType,
                    bytes.length,
                    Instant.now()
            );
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("上传物料图片到 MinIO 失败, objectKey={}", objectKey, ex);
            throw new BizException("图片上传失败，请检查对象存储服务是否正常");
        }
    }

    public ImageBinary load(String objectKey) {
        validateObjectKey(objectKey);
        try {
            var stat = minioClient.statObject(
                    StatObjectArgs.builder()
                            .bucket(properties.getBucket())
                            .object(objectKey)
                            .build()
            );
            String contentType = StringUtils.hasText(stat.contentType())
                    ? stat.contentType()
                    : resolveContentType(null, objectKey);
            try (var in = minioClient.getObject(
                    GetObjectArgs.builder()
                            .bucket(properties.getBucket())
                            .object(objectKey)
                            .build())) {
                return new ImageBinary(in.readAllBytes(), contentType);
            }
        } catch (ErrorResponseException ex) {
            if ("NoSuchKey".equalsIgnoreCase(ex.errorResponse().code())
                    || "NoSuchBucket".equalsIgnoreCase(ex.errorResponse().code())) {
                throw new BizException(404, "图片不存在或已被删除");
            }
            log.error("从 MinIO 读取物料图片失败, objectKey={}", objectKey, ex);
            throw new BizException("读取图片失败");
        } catch (BizException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("从 MinIO 读取物料图片失败, objectKey={}", objectKey, ex);
            throw new BizException("读取图片失败");
        }
    }

    public void deleteQuietly(String objectKey) {
        if (!StringUtils.hasText(objectKey) || !objectKey.startsWith(PREFIX)) {
            return;
        }
        try {
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(properties.getBucket())
                            .object(objectKey)
                            .build()
            );
        } catch (Exception ex) {
            log.warn("清理物料图片失败, objectKey={}", objectKey, ex);
        }
    }

    public static String buildContentUrl(String objectKey) {
        if (!StringUtils.hasText(objectKey)) {
            return "";
        }
        return UriComponentsBuilder.fromPath("/api/base-config/materials/images/content")
                .queryParam("objectKey", objectKey)
                .build()
                .encode()
                .toUriString();
    }

    public static void validateObjectKey(String objectKey) {
        if (!StringUtils.hasText(objectKey)
                || !objectKey.startsWith(PREFIX)
                || objectKey.contains("..")
                || objectKey.contains("\\")) {
            throw new BizException("无效的图片对象路径");
        }
    }

    private void ensureBucketExists() throws Exception {
        boolean exists = minioClient.bucketExists(
                BucketExistsArgs.builder().bucket(properties.getBucket()).build()
        );
        if (!exists) {
            minioClient.makeBucket(
                    MakeBucketArgs.builder().bucket(properties.getBucket()).build()
            );
        }
    }

    private static String sanitizePathSegment(String raw, String fallback) {
        if (!StringUtils.hasText(raw)) {
            return fallback;
        }
        String cleaned = raw.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
        while (cleaned.startsWith(".") || cleaned.startsWith("_")) {
            cleaned = cleaned.substring(1);
        }
        if (cleaned.isEmpty()) {
            return fallback;
        }
        return cleaned.length() > 64 ? cleaned.substring(0, 64) : cleaned;
    }

    private static String resolveContentType(String declaredType, String filename) {
        if (StringUtils.hasText(declaredType)) {
            String normalized = declaredType.toLowerCase(Locale.ROOT).split(";")[0].trim();
            if ("image/jpg".equals(normalized)) {
                return MediaType.IMAGE_JPEG_VALUE;
            }
            if (ALLOWED_CONTENT_TYPES.contains(normalized)) {
                return normalized;
            }
        }
        if (StringUtils.hasText(filename)) {
            int dot = filename.lastIndexOf('.');
            if (dot >= 0 && dot < filename.length() - 1) {
                String ext = filename.substring(dot + 1).toLowerCase(Locale.ROOT);
                String mapped = EXT_TO_CONTENT_TYPE.get(ext);
                if (mapped != null) {
                    return mapped;
                }
            }
        }
        return MediaType.APPLICATION_OCTET_STREAM_VALUE;
    }

    public record ImageBinary(byte[] bytes, String contentType) {
    }
}
