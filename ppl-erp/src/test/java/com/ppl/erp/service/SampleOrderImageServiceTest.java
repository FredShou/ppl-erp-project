package com.ppl.erp.service;

import com.ppl.erp.common.BizException;
import com.ppl.erp.config.MinioProperties;
import io.minio.BucketExistsArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SampleOrderImageServiceTest {

    @Test
    void uploadsImageToMinioAndBuildsContentUrl() throws Exception {
        MinioClient client = mock(MinioClient.class);
        when(client.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);

        MinioProperties props = new MinioProperties();
        props.setBucket("ppl-erp");
        SampleOrderImageService service = new SampleOrderImageService(client, props);

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "SLS0007-1.png",
                "image/png",
                new byte[]{1, 2, 3, 4}
        );

        var result = service.upload(file, "SM26-0793", "SLS0007");

        assertThat(result.objectKey()).startsWith("sample-orders/SM26-0793/SLS0007/").endsWith(".png");
        assertThat(result.url()).startsWith("/api/product-development/sample-orders/images/content?objectKey=");
        assertThat(result.originalFilename()).isEqualTo("SLS0007-1.png");
        assertThat(result.contentType()).isEqualTo("image/png");
        assertThat(result.size()).isEqualTo(4L);
        verify(client).putObject(any(PutObjectArgs.class));
    }

    @Test
    void rejectsNonImageFile() {
        MinioClient client = mock(MinioClient.class);
        SampleOrderImageService service = new SampleOrderImageService(client, new MinioProperties());

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "notes.txt",
                "text/plain",
                "hello".getBytes()
        );

        assertThatThrownBy(() -> service.upload(file, "SM26-0793", "SLS0007"))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("仅支持");
    }

    @Test
    void deletesValidObjectKeyAndRejectsPathTraversal() throws Exception {
        MinioClient client = mock(MinioClient.class);
        SampleOrderImageService service = new SampleOrderImageService(client, new MinioProperties());

        service.delete("sample-orders/SM26-0793/SLS0007/abc.png");
        verify(client).removeObject(any(RemoveObjectArgs.class));

        assertThatThrownBy(() -> service.delete("../secret.png"))
                .isInstanceOf(BizException.class);
        assertThatThrownBy(() -> service.delete("other-bucket/abc.png"))
                .isInstanceOf(BizException.class);
    }
}
