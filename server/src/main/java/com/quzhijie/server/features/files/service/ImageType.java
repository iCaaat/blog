package com.quzhijie.server.features.files.service;

import org.springframework.core.io.Resource;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;

final class ImageType {
    private static final Map<String, String> FORMATS = Map.of(
            "png", "image/png", "jpeg", "image/jpeg", "gif", "image/gif");
    private static final long MAX_PIXELS = 16_000_000;

    private ImageType() {
    }

    static String detect(Resource resource) throws IOException {
        try (var input = resource.getInputStream();
             var image = new MemoryCacheImageInputStream(input)) {
            var readers = ImageIO.getImageReaders(image);
            if (!readers.hasNext()) return null;
            var reader = readers.next();
            try {
                String type = FORMATS.get(reader.getFormatName().toLowerCase(Locale.ROOT));
                if (type == null) return null;
                reader.setInput(image, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                return pixels > 0 && pixels <= MAX_PIXELS && reader.read(0) != null ? type : null;
            } finally {
                reader.dispose();
            }
        } catch (javax.imageio.IIOException invalidImage) {
            return null;
        }
    }
}
