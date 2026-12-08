package com.moviewebsite.api.catalogue.service;

import com.moviewebsite.api.catalogue.error.ImageRejectedException;
import com.moviewebsite.api.catalogue.error.ImageRejectedException.Reason;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.Iterator;
import java.util.Locale;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.event.IIOReadWarningListener;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * NFR-007 image pipeline (SPEC-007 §2.6). Each check runs before the next, so cheap checks protect the
 * expensive ones: size → signature → declared type → header dimensions (no pixels decoded) → bounded
 * decode → re-encode to an RGB baseline JPEG written without any metadata (SPEC-007 A-2).
 * No URLs are involved: input is always uploaded bytes.
 */
@Component
public class ImageSanitizer {

    public static final int MAX_BYTES = 5_242_880;
    public static final int MAX_DIMENSION = 4096;
    public static final String OUTPUT_CONTENT_TYPE = "image/jpeg";
    private static final float JPEG_QUALITY = 0.85f;

    /** Accepted input formats, identified by file signature (magic bytes). */
    enum Format {
        JPEG("image/jpeg", "jpeg"),
        PNG("image/png", "png"),
        WEBP("image/webp", "webp");

        final String mimeType;
        final String readerFormat;

        Format(String mimeType, String readerFormat) {
            this.mimeType = mimeType;
            this.readerFormat = readerFormat;
        }
    }

    /** The stored copy: always JPEG bytes plus the decoded dimensions. */
    public record SanitizedImage(byte[] bytes, String contentType, int width, int height) {}

    private final Semaphore decodePermits;
    private final Duration decodeWait;

    @Autowired
    public ImageSanitizer(
            @Value("${app.catalogue.images.max-concurrent-decodes:2}") int maxConcurrentDecodes,
            @Value("${app.catalogue.images.decode-wait-seconds:20}") long decodeWaitSeconds) {
        this(new Semaphore(Math.max(1, maxConcurrentDecodes), true), Duration.ofSeconds(decodeWaitSeconds));
    }

    ImageSanitizer(Semaphore decodePermits, Duration decodeWait) {
        this.decodePermits = decodePermits;
        this.decodeWait = decodeWait;
    }

    public SanitizedImage sanitize(byte[] input, String declaredContentType) {
        if (input == null || input.length == 0) {
            throw new ImageRejectedException(Reason.UNSUPPORTED_TYPE);
        }
        if (input.length > MAX_BYTES) {
            throw new ImageRejectedException(Reason.TOO_LARGE);
        }
        Format format = detect(input);
        if (format == null) {
            throw new ImageRejectedException(Reason.UNSUPPORTED_TYPE);
        }
        if (!format.mimeType.equals(normalize(declaredContentType))) {
            throw new ImageRejectedException(Reason.TYPE_MISMATCH);
        }
        // PNG: read IHDR ourselves, because the JDK reader refuses out-of-range sizes (for example 0×0)
        // with a generic error before we could classify them.
        if (format == Format.PNG) {
            checkPngHeader(input);
            if (!hasPngEnd(input)) {
                throw new ImageRejectedException(Reason.UNREADABLE);
            }
        }
        // JPEG: a truncated file can decode "successfully" (grey fill, no exception), so require the
        // end-of-image marker after the scan data.
        if (format == Format.JPEG && !hasJpegEndOfImage(input)) {
            throw new ImageRejectedException(Reason.UNREADABLE);
        }
        // WebP: the RIFF header states the file size; a shorter file is truncated.
        if (format == Format.WEBP && !hasCompleteRiff(input)) {
            throw new ImageRejectedException(Reason.UNREADABLE);
        }

        ImageReader reader = readerFor(format);
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(input))) {
            if (in == null) {
                throw new ImageRejectedException(Reason.UNREADABLE);
            }
            reader.setInput(in, true, true);
            int width;
            int height;
            try {
                width = reader.getWidth(0);
                height = reader.getHeight(0);
            } catch (IOException | RuntimeException ex) {
                throw new ImageRejectedException(Reason.UNREADABLE);
            }
            if (width < 1 || height < 1 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
                throw new ImageRejectedException(Reason.DIMENSIONS_INVALID);
            }
            return decodeAndReencode(reader);
        } catch (IOException ex) {
            throw new ImageRejectedException(Reason.UNREADABLE);
        } finally {
            reader.dispose();
        }
    }

    private SanitizedImage decodeAndReencode(ImageReader reader) {
        boolean acquired;
        try {
            acquired = decodePermits.tryAcquire(decodeWait.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ImageRejectedException(Reason.PROCESSING_BUSY);
        }
        if (!acquired) {
            throw new ImageRejectedException(Reason.PROCESSING_BUSY);
        }
        try {
            WarningFlag warnings = new WarningFlag();
            reader.addIIOReadWarningListener(warnings);
            BufferedImage decoded;
            try {
                decoded = reader.read(0);
            } catch (IOException | RuntimeException ex) {
                throw new ImageRejectedException(Reason.UNREADABLE);
            }
            // Truncated or corrupt data can decode "successfully" with a warning; refuse it.
            if (decoded == null || warnings.raised) {
                throw new ImageRejectedException(Reason.UNREADABLE);
            }
            BufferedImage rgb = flattenToRgb(decoded);
            return new SanitizedImage(writeJpeg(rgb), OUTPUT_CONTENT_TYPE, rgb.getWidth(), rgb.getHeight());
        } finally {
            decodePermits.release();
        }
    }

    /** Draws onto an opaque black RGB canvas: drops alpha and any colour-space quirks of the source. */
    private static BufferedImage flattenToRgb(BufferedImage source) {
        BufferedImage rgb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        try {
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            g.drawImage(source, 0, 0, null);
        } finally {
            g.dispose();
        }
        return rgb;
    }

    /** Baseline JPEG with no metadata object, so no EXIF, XMP, ICC profile, comment or thumbnail. */
    private static byte[] writeJpeg(BufferedImage rgb) {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IllegalStateException("No JPEG writer available");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(JPEG_QUALITY);
            writer.write(null, new IIOImage(rgb, null, null), param);
        } catch (IOException ex) {
            throw new IllegalStateException("JPEG encoding failed", ex);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static ImageReader readerFor(Format format) {
        Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName(format.readerFormat);
        if (!readers.hasNext()) {
            throw new IllegalStateException("No image reader for " + format);
        }
        return readers.next();
    }

    static Format detect(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return Format.JPEG;
        }
        if (b.length >= 8
                && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return Format.PNG;
        }
        if (b.length >= 12
                && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return Format.WEBP;
        }
        return null;
    }

    private static void checkPngHeader(byte[] b) {
        boolean hasIhdr = b.length >= 24 && b[12] == 'I' && b[13] == 'H' && b[14] == 'D' && b[15] == 'R';
        if (!hasIhdr) {
            throw new ImageRejectedException(Reason.UNREADABLE);
        }
        long width = readUnsignedInt(b, 16);
        long height = readUnsignedInt(b, 20);
        if (width < 1 || height < 1 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
            throw new ImageRejectedException(Reason.DIMENSIONS_INVALID);
        }
    }

    /** Walks the PNG chunks; a complete file reaches an IEND chunk inside the byte array. */
    static boolean hasPngEnd(byte[] b) {
        long i = 8;
        while (i + 12 <= b.length) {
            long length = readUnsignedInt(b, (int) i);
            int type = (int) i + 4;
            if (b[type] == 'I' && b[type + 1] == 'E' && b[type + 2] == 'N' && b[type + 3] == 'D') {
                return i + 12 + length <= b.length;
            }
            i += 12 + length;
        }
        return false;
    }

    static boolean hasCompleteRiff(byte[] b) {
        long riffSize = (b[4] & 0xFFL) | ((b[5] & 0xFFL) << 8) | ((b[6] & 0xFFL) << 16) | ((b[7] & 0xFFL) << 24);
        return riffSize + 8 <= b.length;
    }

    private static long readUnsignedInt(byte[] b, int offset) {
        return ((long) (b[offset] & 0xFF) << 24) | ((b[offset + 1] & 0xFF) << 16)
                | ((b[offset + 2] & 0xFF) << 8) | (b[offset + 3] & 0xFF);
    }

    /**
     * Walks the marker segments to the first start-of-scan, then looks for FF D9 (EOI) in the
     * entropy-coded data. Inside that data FF is always followed by 00 or a restart marker, so FF D9
     * there is the real end, unlike an FF D9 inside an EXIF thumbnail.
     */
    static boolean hasJpegEndOfImage(byte[] b) {
        int i = 2;
        while (i + 3 < b.length) {
            if ((b[i] & 0xFF) != 0xFF) {
                return false;
            }
            int marker = b[i + 1] & 0xFF;
            if (marker == 0xFF) {
                i++;
                continue;
            }
            int length = ((b[i + 2] & 0xFF) << 8) | (b[i + 3] & 0xFF);
            i += 2 + length;
            if (marker == 0xDA) {
                break;
            }
        }
        for (int j = i; j + 1 < b.length; j++) {
            if ((b[j] & 0xFF) == 0xFF && (b[j + 1] & 0xFF) == 0xD9) {
                return true;
            }
        }
        return false;
    }

    private static String normalize(String contentType) {
        if (contentType == null) {
            return "";
        }
        int semicolon = contentType.indexOf(';');
        String base = semicolon >= 0 ? contentType.substring(0, semicolon) : contentType;
        return base.trim().toLowerCase(Locale.ROOT);
    }

    private static final class WarningFlag implements IIOReadWarningListener {
        boolean raised;

        @Override
        public void warningOccurred(ImageReader source, String warning) {
            raised = true;
        }
    }
}
