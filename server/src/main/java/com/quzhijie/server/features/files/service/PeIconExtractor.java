package com.quzhijie.server.features.files.service;

import org.springframework.core.io.Resource;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SeekableByteChannel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Reads only the icon resources in a Windows PE32/PE32+ container. */
final class PeIconExtractor {
    private static final int RT_ICON = 3;
    private static final int RT_GROUP_ICON = 14;
    private static final int PNG_SIZE = 64;
    private static final int MAX_ICON_BYTES = 1024 * 1024;
    private static final long DIRECTORY_FLAG = 0x8000_0000L;

    static byte[] extract(Resource resource) throws IOException {
        try (var channel = resource.readableChannel()) {
            if (!(channel instanceof SeekableByteChannel seekable)) {
                throw new IOException("Icon extraction requires seekable file storage");
            }
            return new PeIconExtractor(seekable).readIcon();
        } catch (EOFException malformed) {
            return null;
        }
    }

    private final SeekableByteChannel file;
    private final long size;
    private final List<Section> sections = new ArrayList<>();
    private long resourceRva;
    private long resourceSize;
    private long resourceOffset;

    private PeIconExtractor(SeekableByteChannel file) throws IOException {
        this.file = file;
        this.size = file.size();
    }

    private byte[] readIcon() throws IOException {
        if (!loadResourceDirectory()) return null;
        long groups = child(0, RT_GROUP_ICON);
        long icons = child(0, RT_ICON);
        if (!directory(groups) || !directory(icons)) return null;
        for (long group : entries(groups & ~DIRECTORY_FLAG).stream().limit(16).toList()) {
            if (!directory(group)) continue;
            ByteBuffer data = data(group, 4096);
            if (data == null || data.remaining() < 6 || u16(data, 0) != 0 || u16(data, 2) != 1) continue;
            int count = u16(data, 4);
            if (count > 256 || count * 14 > data.remaining() - 6) continue;
            var candidates = new ArrayList<Candidate>();
            for (int position = 6; position < 6 + count * 14; position += 14) {
                int width = dimension(data, position);
                int height = dimension(data, position + 1);
                int side = Math.min(width, height);
                // Prefer a 64px icon, then larger images suitable for downsampling.
                int score = side >= PNG_SIZE ? side - PNG_SIZE : 256 + PNG_SIZE - side;
                candidates.add(new Candidate(u16(data, position + 12), score, u16(data, position + 6)));
            }
            candidates.sort(Comparator.comparingInt(Candidate::score)
                    .thenComparing(Comparator.comparingInt(Candidate::depth).reversed()));
            for (Candidate candidate : candidates.stream().limit(16).toList()) {
                ByteBuffer icon = data(child(icons & ~DIRECTORY_FLAG, candidate.id()), MAX_ICON_BYTES);
                if (icon == null) continue;
                BufferedImage image = decode(icon);
                if (image != null) return png(image);
            }
            // Use the first supported icon group, as it normally represents the application.
            if (!candidates.isEmpty()) break;
        }
        return null;
    }

    private boolean loadResourceDirectory() throws IOException {
        ByteBuffer dos = read(0, 64);
        if (u16(dos, 0) != 0x5a4d) return false;
        long peOffset = u32(dos, 60);
        ByteBuffer pe = read(peOffset, 24);
        if (pe.getInt(0) != 0x4550) return false;
        int sectionCount = u16(pe, 6);
        int optionalSize = u16(pe, 20);
        if (sectionCount == 0 || sectionCount > 96 || optionalSize < 2 || optionalSize > 1024) return false;
        ByteBuffer optional = read(peOffset + 24, optionalSize);
        int directoryBase = switch (u16(optional, 0)) {
            case 0x10b -> 96;
            case 0x20b -> 112;
            default -> 0;
        };
        if (directoryBase == 0 || optionalSize < directoryBase + 24 || u32(optional, directoryBase - 4) < 3) return false;
        resourceRva = u32(optional, directoryBase + 16);
        resourceSize = u32(optional, directoryBase + 20);
        if (resourceRva == 0 || resourceSize < 16) return false;

        ByteBuffer table = read(peOffset + 24 + optionalSize, sectionCount * 40);
        for (int position = 0; position < table.remaining(); position += 40) {
            sections.add(new Section(u32(table, position + 12), u32(table, position + 16), u32(table, position + 20)));
        }
        resourceOffset = offset(resourceRva, 16);
        return resourceOffset >= 0;
    }

    private long child(long directoryOffset, int id) throws IOException {
        ByteBuffer table = entryTable(directoryOffset);
        for (int position = 0; position < table.remaining(); position += 8) {
            if (u32(table, position) == id) return u32(table, position + 4);
        }
        return -1;
    }

    private List<Long> entries(long directoryOffset) throws IOException {
        ByteBuffer table = entryTable(directoryOffset);
        var children = new ArrayList<Long>();
        for (int position = 0; position < table.remaining(); position += 8) {
            children.add(u32(table, position + 4));
        }
        return children;
    }

    private ByteBuffer entryTable(long directoryOffset) throws IOException {
        ByteBuffer header = resourceRead(directoryOffset, 16);
        int count = u16(header, 12) + u16(header, 14);
        if (count > 2048) throw new EOFException("Too many resource entries");
        return resourceRead(directoryOffset + 16, count * 8);
    }

    private ByteBuffer data(long node, int limit) throws IOException {
        if (!directory(node)) return null;
        // Prefer the first language with a readable resource.
        for (long entry : entries(node & ~DIRECTORY_FLAG)) {
            if (directory(entry)) continue;
            ByteBuffer descriptor = resourceRead(entry, 16);
            long length = u32(descriptor, 4);
            if (length == 0 || length > limit) continue;
            long position = offset(u32(descriptor, 0), (int) length);
            if (position >= 0) return read(position, (int) length);
        }
        return null;
    }

    private ByteBuffer resourceRead(long relative, int length) throws IOException {
        if (relative < 0 || relative > resourceSize - length) throw new EOFException("Resource offset out of range");
        long position = offset(resourceRva + relative, length);
        if (position != resourceOffset + relative) throw new EOFException("Resource directory exceeds its section");
        return read(position, length);
    }

    private long offset(long rva, int length) {
        for (Section section : sections) {
            long delta = rva - section.rva();
            if (delta >= 0 && delta <= section.length() - length
                    && section.offset() + delta <= size - length) {
                return section.offset() + delta;
            }
        }
        return -1;
    }

    private ByteBuffer read(long position, int length) throws IOException {
        if (position < 0 || position > size - length) throw new EOFException("PE offset out of range");
        ByteBuffer data = ByteBuffer.allocate(length).order(ByteOrder.LITTLE_ENDIAN);
        file.position(position);
        while (data.hasRemaining()) {
            if (file.read(data) < 0) throw new EOFException("Truncated PE file");
        }
        return data.flip();
    }

    private static BufferedImage decode(ByteBuffer icon) throws IOException {
        if (icon.remaining() >= 24 && icon.getLong(0) == 0x0a1a0a0d474e5089L) {
            ByteBuffer png = icon.duplicate().order(ByteOrder.BIG_ENDIAN);
            if (png.getInt(8) != 13 || png.getInt(12) != 0x49484452
                    || !validSize(png.getInt(16), png.getInt(20))) return null;
            var readers = ImageIO.getImageReadersByFormatName("PNG");
            if (!readers.hasNext()) return null;
            var reader = readers.next();
            try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(icon.array()))) {
                reader.setInput(input, true, true);
                return reader.read(0);
            } catch (IOException invalidPng) {
                return null;
            } finally {
                reader.dispose();
            }
        }
        return IconBitmap.decode(icon);
    }

    private static byte[] png(BufferedImage image) throws IOException {
        var canvas = new BufferedImage(PNG_SIZE, PNG_SIZE, BufferedImage.TYPE_INT_ARGB);
        double scale = (double) PNG_SIZE / Math.max(image.getWidth(), image.getHeight());
        int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
        Graphics2D graphics = canvas.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.drawImage(image, (PNG_SIZE - width) / 2, (PNG_SIZE - height) / 2, width, height, null);
        } finally {
            graphics.dispose();
        }
        var output = new ByteArrayOutputStream();
        ImageIO.write(canvas, "png", output);
        return output.toByteArray();
    }

    static boolean validSize(int width, int height) {
        return width > 0 && width <= 256 && height > 0 && height <= 256;
    }

    private static boolean directory(long pointer) {
        return pointer >= 0 && (pointer & DIRECTORY_FLAG) != 0;
    }

    private static int dimension(ByteBuffer data, int offset) {
        int dimension = Byte.toUnsignedInt(data.get(offset));
        return dimension == 0 ? 256 : dimension;
    }

    static int u16(ByteBuffer data, int offset) {
        return Short.toUnsignedInt(data.getShort(offset));
    }

    private static long u32(ByteBuffer data, int offset) {
        return Integer.toUnsignedLong(data.getInt(offset));
    }

    private record Section(long rva, long length, long offset) {}
    private record Candidate(int id, int score, int depth) {}
}
