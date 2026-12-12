package com.quzhijie.server.features.resources.service;

import com.quzhijie.server.features.files.service.IconBitmap;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;

final class ToolIconImage {
    private static final int SIZE = 64;
    static final int MAX_BYTES = 256 * 1024;
    private static final int MAX_SIDE = 1024;
    private static final long PNG_SIGNATURE = 0x89504e470d0a1a0aL;

    private ToolIconImage() {
    }

    static byte[] normalize(String encoded) {
        BufferedImage image;
        try {
            byte[] source = Base64.getDecoder().decode(encoded);
            if (source.length > MAX_BYTES) {
                throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "图标文件最多 256 KB");
            }
            image = read(source, false);
        } catch (IOException | IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择有效的 PNG 或 JPEG 图标", invalid);
        }
        return render(image);
    }

    static byte[] normalizeWebsiteIcon(byte[] source) throws IOException {
        var data = ByteBuffer.wrap(source).order(ByteOrder.LITTLE_ENDIAN);
        var image = data.limit() >= 6 && data.getShort(0) == 0 && data.getShort(2) == 1
                ? readIco(data) : read(source, true);
        return render(image);
    }

    private static BufferedImage readIco(ByteBuffer data) throws IOException {
        int count = Short.toUnsignedInt(data.getShort(4));
        int directoryEnd = 6 + count * 16;
        if (count > 64 || directoryEnd > data.limit()) throw new IOException("Invalid ICO directory");
        var frames = new ArrayList<IcoFrame>();
        for (int entry = 6; entry < directoryEnd; entry += 16) {
            int length = data.getInt(entry + 8);
            int offset = data.getInt(entry + 12);
            if (length < 8 || offset < directoryEnd || offset > data.limit() - length) continue;
            int width = Byte.toUnsignedInt(data.get(entry));
            int height = Byte.toUnsignedInt(data.get(entry + 1));
            int side = Math.min(width == 0 ? 256 : width, height == 0 ? 256 : height);
            int score = side >= SIZE ? side - SIZE : 256 + SIZE - side;
            frames.add(new IcoFrame(score, offset, length));
        }
        frames.sort(Comparator.comparingInt(IcoFrame::score));
        for (var frame : frames.stream().limit(8).toList()) {
            var icon = data.slice(frame.offset(), frame.length());
            try {
                if (icon.getLong(0) == PNG_SIGNATURE) {
                    byte[] bytes = new byte[frame.length()];
                    icon.get(bytes);
                    return read(bytes, true);
                }
                var image = IconBitmap.decode(icon.order(ByteOrder.LITTLE_ENDIAN));
                if (image != null) return image;
            } catch (IOException invalidFrame) {
                // Try the next size in the icon directory.
            }
        }
        throw new IOException("No supported ICO frame");
    }

    private record IcoFrame(int score, int offset, int length) {
    }

    private static byte[] render(BufferedImage image) {
        double scale = (double) SIZE / Math.max(image.getWidth(), image.getHeight());
        int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
        var canvas = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        var graphics = canvas.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(image, (SIZE - width) / 2, (SIZE - height) / 2, width, height, null);
        } finally {
            graphics.dispose();
        }
        var output = new ByteArrayOutputStream();
        try {
            ImageIO.write(canvas, "png", output);
        } catch (IOException failure) {
            throw new IllegalStateException("无法生成收藏图标", failure);
        }
        return output.toByteArray();
    }

    private static BufferedImage read(byte[] source, boolean website) throws IOException {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(source))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("Unknown image format");
            var reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!"PNG".equalsIgnoreCase(format) && !"JPEG".equalsIgnoreCase(format)
                        && !(website && "GIF".equalsIgnoreCase(format))) {
                    throw new IOException("Unsupported image format");
                }
                reader.setInput(input, true, true);
                if (reader.getWidth(0) > MAX_SIDE || reader.getHeight(0) > MAX_SIDE) {
                    if (website) throw new IOException("Icon dimensions exceed 1024 pixels");
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "图标宽高均须在 1024 像素以内");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }
}
