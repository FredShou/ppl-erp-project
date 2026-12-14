package com.ppl.erp.security;

import com.ppl.erp.common.BizException;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;

final class SignatureImage {

    private static final int MAX_BYTES = 512 * 1024;

    private SignatureImage() {
    }

    static String validate(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        String format;
        if (value.startsWith("data:image/png;base64,")) {
            format = "png";
        } else if (value.startsWith("data:image/jpeg;base64,")) {
            format = "jpeg";
        } else {
            throw invalid();
        }
        try {
            byte[] data = Base64.getDecoder().decode(value.substring(value.indexOf(',') + 1));
            if (data.length > MAX_BYTES) {
                throw invalid();
            }
            try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
                var readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext()) {
                    throw invalid();
                }
                var reader = readers.next();
                try {
                    reader.setInput(input, true, true);
                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    if (!format.equalsIgnoreCase(reader.getFormatName()) || width < 1 || height < 1
                            || width > 2048 || height > 2048) {
                        throw invalid();
                    }
                    reader.read(0);
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException | IllegalArgumentException ex) {
            throw invalid();
        }
        return value;
    }

    private static BizException invalid() {
        return new BizException("电子签名须为 512 KB 以内、尺寸不超过 2048 × 2048 的 PNG 或 JPEG 图片");
    }
}
