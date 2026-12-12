package com.quzhijie.server.features.files.service;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;

/** Decodes uncompressed icon DIBs, including the separate one-bit transparency mask. */
public final class IconBitmap {
    private IconBitmap() {}

    public static BufferedImage decode(ByteBuffer data) {
        if (data.remaining() < 40) return null;
        int header = data.getInt(0);
        int width = data.getInt(4);
        int doubledHeight = data.getInt(8);
        int height = doubledHeight / 2;
        int depth = PeIconExtractor.u16(data, 14);
        if (header < 40 || header > data.remaining() || (doubledHeight & 1) != 0
                || !PeIconExtractor.validSize(width, height) || PeIconExtractor.u16(data, 12) != 1
                || data.getInt(16) != 0 || (depth != 1 && depth != 4 && depth != 8 && depth != 24 && depth != 32)) {
            return null;
        }
        int colors = data.getInt(32);
        if (depth <= 8) {
            if (colors == 0) colors = 1 << depth;
            if (colors < 1 || colors > 1 << depth) return null;
        } else if (colors != 0) {
            return null;
        }
        int stride = ((width * depth + 31) / 32) * 4;
        int maskStride = ((width + 31) / 32) * 4;
        long pixelStart = (long) header + colors * 4;
        long maskStart = pixelStart + stride * height;
        if (maskStart > data.remaining()) return null;
        boolean hasMask = maskStart + maskStride * height <= data.remaining();
        if (depth != 32 && !hasMask) return null;

        boolean hasAlpha = false;
        if (depth == 32) {
            for (int offset = (int) pixelStart + 3; offset < maskStart; offset += 4) {
                if (data.get(offset) != 0) {
                    hasAlpha = true;
                    break;
                }
            }
        }

        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            int row = height - 1 - y;
            int pixel = (int) pixelStart + row * stride;
            int mask = (int) maskStart + row * maskStride;
            for (int x = 0; x < width; x++) {
                int value;
                if (depth == 32) {
                    value = data.getInt(pixel + x * 4);
                    if (!hasAlpha) value |= 0xff000000;
                } else if (depth == 24) {
                    int bgr = pixel + x * 3;
                    value = 0xff000000 | (unsigned(data, bgr + 2) << 16)
                            | (unsigned(data, bgr + 1) << 8) | unsigned(data, bgr);
                } else {
                    int bit = x * depth;
                    int index = (unsigned(data, pixel + bit / 8) >> (8 - depth - bit % 8)) & ((1 << depth) - 1);
                    if (index >= colors) return null;
                    value = 0xff000000 | data.getInt(header + index * 4);
                }
                if (!hasAlpha && hasMask && (unsigned(data, mask + x / 8) & (0x80 >> (x % 8))) != 0) {
                    value = 0;
                }
                image.setRGB(x, y, value);
            }
        }
        return image;
    }

    private static int unsigned(ByteBuffer data, int offset) {
        return Byte.toUnsignedInt(data.get(offset));
    }
}
