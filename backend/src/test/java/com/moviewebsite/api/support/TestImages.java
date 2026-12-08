package com.moviewebsite.api.support;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.awt.image.WritableRaster;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.zip.CRC32;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/**
 * Generates SPEC-007 image fixtures in code (no binary files committed): plain, metadata-bearing,
 * header-only, truncated, padded, CMYK and WebP images, plus a JPEG marker scanner.
 */
public final class TestImages {

    /** 1×1 lossy and lossless WebP images (well-known feature-detection samples). */
    public static final byte[] WEBP_LOSSY =
            Base64.getDecoder().decode("UklGRiIAAABXRUJQVlA4IBYAAAAwAQCdASoBAAEADsD+JaQAA3AAAAAA");
    public static final byte[] WEBP_LOSSLESS =
            Base64.getDecoder().decode("UklGRhoAAABXRUJQVlA4TA0AAAAvAAAAEAcQERGIiP4HAA==");

    public static final byte[] GIF =
            Base64.getDecoder().decode("R0lGODlhAQABAIAAAP///wAAACH5BAEAAAAALAAAAAABAAEAAAICRAEAOw==");
    public static final byte[] SVG = ("<svg xmlns=\"http://www.w3.org/2000/svg\" onload=\"alert(1)\">"
            + "<rect width=\"10\" height=\"10\"/></svg>").getBytes(StandardCharsets.UTF_8);
    public static final byte[] HTML = "<!DOCTYPE html><script>alert(1)</script>".getBytes(StandardCharsets.UTF_8);

    private TestImages() {}

    public static byte[] jpeg(int width, int height) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(200, 40, 40));
        g.fillRect(0, 0, width, height);
        g.setColor(Color.WHITE);
        g.fillOval(0, 0, Math.max(1, width / 2), Math.max(1, height / 2));
        g.dispose();
        return write(img, "jpeg");
    }

    public static byte[] png(int width, int height) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(30, 120, 200));
        g.fillRect(0, 0, width, height);
        g.dispose();
        return write(img, "png");
    }

    /** A PNG whose every pixel is fully transparent white. */
    public static byte[] transparentPng(int width, int height) {
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                img.setRGB(x, y, 0x00FFFFFF);
            }
        }
        return write(img, "png");
    }

    /** A JPEG carrying EXIF (with a GPS marker string), XMP and a comment segment after SOI. */
    public static byte[] jpegWithMetadata(int width, int height) {
        byte[] base = jpeg(width, height);
        byte[] tiff = {'I', 'I', 42, 0, 8, 0, 0, 0, 0, 0, 0, 0, 0, 0};
        byte[] exif = concat("Exif\0\0".getBytes(StandardCharsets.ISO_8859_1), tiff,
                "GPSLatitude=13.7563N;GPSLongitude=100.5018E".getBytes(StandardCharsets.ISO_8859_1));
        byte[] xmp = concat("http://ns.adobe.com/xap/1.0/\0".getBytes(StandardCharsets.ISO_8859_1),
                "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\">secret-xmp</x:xmpmeta>".getBytes(StandardCharsets.UTF_8));
        byte[] comment = "secret-comment".getBytes(StandardCharsets.UTF_8);
        byte[] segments = concat(segment(0xE1, exif), segment(0xE1, xmp), segment(0xFE, comment));
        return concat(Arrays.copyOfRange(base, 0, 2), segments, Arrays.copyOfRange(base, 2, base.length));
    }

    /**
     * A PNG with a valid signature and IHDR declaring {@code width}×{@code height}, followed by an
     * IDAT chunk of garbage. Reading the header works; decoding would fail.
     */
    public static byte[] pngHeaderWithGarbage(int width, int height) {
        ByteBuffer ihdr = ByteBuffer.allocate(13);
        ihdr.putInt(width).putInt(height).put((byte) 8).put((byte) 2).put((byte) 0).put((byte) 0).put((byte) 0);
        byte[] garbage = new byte[64];
        Arrays.fill(garbage, (byte) 0x5A);
        return concat(
                new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A},
                chunk("IHDR", ihdr.array()), chunk("IDAT", garbage), chunk("IEND", new byte[0]));
    }

    public static byte[] truncated(byte[] image, int keep) {
        return Arrays.copyOf(image, keep);
    }

    /** Appends zero bytes after the image's end so the file is exactly {@code size} bytes. */
    public static byte[] paddedTo(byte[] image, int size) {
        return Arrays.copyOf(image, size);
    }

    /** A 4-channel (CMYK-style) JPEG written from a raster; the plain JDK reader cannot decode it. */
    public static byte[] cmykJpeg(int width, int height) {
        WritableRaster raster = Raster.createInterleavedRaster(
                java.awt.image.DataBuffer.TYPE_BYTE, width, height, 4, null);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                raster.setPixel(x, y, new int[] {10, 200, 100, 20});
            }
        }
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        while (writers.hasNext()) {
            ImageWriter writer = writers.next();
            if (!writer.canWriteRasters()) {
                continue;
            }
            try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
                writer.setOutput(ios);
                writer.write(null, new IIOImage(raster, null, null), null);
                return out.toByteArray();
            } catch (IOException ex) {
                throw new IllegalStateException(ex);
            } finally {
                writer.dispose();
            }
        }
        throw new IllegalStateException("No raster-capable JPEG writer");
    }

    /** JPEG marker bytes (second byte of each FFxx) from SOI up to the start of scan. */
    public static Set<Integer> jpegMarkers(byte[] jpeg) {
        Set<Integer> markers = new HashSet<>();
        int i = 2;
        while (i + 3 < jpeg.length) {
            if ((jpeg[i] & 0xFF) != 0xFF) {
                throw new IllegalArgumentException("Not a marker at " + i);
            }
            int marker = jpeg[i + 1] & 0xFF;
            markers.add(marker);
            if (marker == 0xDA) {
                break;
            }
            int length = ((jpeg[i + 2] & 0xFF) << 8) | (jpeg[i + 3] & 0xFF);
            i += 2 + length;
        }
        return markers;
    }

    public static byte[] write(BufferedImage img, String format) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!ImageIO.write(img, format, out)) {
                throw new IllegalStateException("No writer for " + format);
            }
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static byte[] segment(int marker, byte[] payload) {
        int length = payload.length + 2;
        return concat(new byte[] {(byte) 0xFF, (byte) marker, (byte) (length >> 8), (byte) length}, payload);
    }

    private static byte[] chunk(String type, byte[] data) {
        byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        ByteBuffer buf = ByteBuffer.allocate(12 + data.length);
        buf.putInt(data.length).put(typeBytes).put(data).putInt((int) crc.getValue());
        return buf.array();
    }

    public static byte[] concat(byte[]... parts) {
        int total = 0;
        for (byte[] p : parts) {
            total += p.length;
        }
        byte[] out = new byte[total];
        int pos = 0;
        for (byte[] p : parts) {
            System.arraycopy(p, 0, out, pos, p.length);
            pos += p.length;
        }
        return out;
    }
}
