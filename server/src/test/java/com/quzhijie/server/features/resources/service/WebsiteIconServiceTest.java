package com.quzhijie.server.features.resources.service;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebsiteIconServiceTest {
    @Test
    void parsesPublicWebsiteLinksRelativeToThePage() throws Exception {
        var html = """
                <html><head><base href="/assets/">
                  <link rel="stylesheet" href="styles.css">
                  <link rel="icon" type="image/svg+xml" href="brand.svg">
                  <link rel="shortcut icon" href="brand.ico">
                  <link rel="apple-touch-icon" href="//cdn.example.org/touch.png">
                </head></html>
                """;
        assertEquals(List.of(URI.create("https://example.org/assets/brand.ico"),
                        URI.create("https://cdn.example.org/touch.png")),
                WebsiteIconService.iconLinks(URI.create("https://example.org/docs/"), html.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void blocksNonpublicDestinationsBeforeOpeningAnHttpConnection() throws Exception {
        for (String address : List.of("127.0.0.1", "10.0.0.1", "172.16.0.1", "192.168.1.1",
                "169.254.169.254", "100.64.0.1", "192.0.2.1", "::1", "fc00::1", "fe80::1", "2001:db8::1")) {
            assertFalse(PublicWebsiteDns.isPublic(InetAddress.getByName(address)), address);
        }
        assertTrue(PublicWebsiteDns.isPublic(InetAddress.getByName("9.9.9.9")));
        assertTrue(PublicWebsiteDns.isPublic(InetAddress.getByName("2606:4700::1111")));
        for (String uri : List.of("file:///icon.png", "https://example.org:8443", "https://a@example.org/",
                "http://127.0.0.1/", "http://[::ffff:127.0.0.1]/")) {
            assertThrows(IOException.class, () -> WebsiteIconService.publicUri(URI.create(uri)), uri);
        }
    }

    @Test
    void normalizesAnIcoWithEmbeddedPng() throws Exception {
        var source = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        source.setRGB(8, 8, 0xff117744);
        var png = new ByteArrayOutputStream();
        ImageIO.write(source, "png", png);
        byte[] ico = ByteBuffer.allocate(22 + png.size()).order(ByteOrder.LITTLE_ENDIAN)
                .putShort((short) 0).putShort((short) 1).putShort((short) 1)
                .put((byte) 16).put((byte) 16).putShort((short) 0)
                .putShort((short) 1).putShort((short) 32).putInt(png.size()).putInt(22)
                .put(png.toByteArray()).array();

        var image = ImageIO.read(new ByteArrayInputStream(ToolIconImage.normalizeWebsiteIcon(ico)));
        assertEquals(64, image.getWidth());
        assertEquals(64, image.getHeight());
        assertTrue((image.getRGB(33, 33) >>> 24) > 0);
    }
}
