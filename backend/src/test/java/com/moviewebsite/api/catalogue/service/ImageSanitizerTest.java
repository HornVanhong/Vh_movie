package com.moviewebsite.api.catalogue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.moviewebsite.api.catalogue.error.ImageRejectedException;
import com.moviewebsite.api.catalogue.error.ImageRejectedException.Reason;
import com.moviewebsite.api.catalogue.service.ImageSanitizer.SanitizedImage;
import com.moviewebsite.api.support.TestImages;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.Semaphore;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** NFR-007 pipeline order, metadata stripping and format handling (TC-113). */
class ImageSanitizerTest {

    private final ImageSanitizer sanitizer = new ImageSanitizer(new Semaphore(2), Duration.ofSeconds(5));

    @Test
    void headerDimensionsAreCheckedBeforeAnyDecode_TC113() {
        // Garbage pixel data: if the sanitizer decoded first, this would be UNREADABLE.
        byte[] png = TestImages.pngHeaderWithGarbage(4097, 100);
        assertRejected(png, "image/png", Reason.DIMENSIONS_INVALID);
        assertRejected(TestImages.pngHeaderWithGarbage(100, 4097), "image/png", Reason.DIMENSIONS_INVALID);
        assertRejected(TestImages.pngHeaderWithGarbage(0, 0), "image/png", Reason.DIMENSIONS_INVALID);
        // Same garbage within the limit gets past the header check and fails at decode instead.
        assertRejected(TestImages.pngHeaderWithGarbage(100, 100), "image/png", Reason.UNREADABLE);
    }

    @Test
    void dimensionCheckNeedsNoDecodePermit_TC113() {
        Semaphore permits = new Semaphore(1);
        permits.acquireUninterruptibly();
        ImageSanitizer busy = new ImageSanitizer(permits, Duration.ofMillis(50));

        assertThatThrownBy(() -> busy.sanitize(TestImages.pngHeaderWithGarbage(4097, 1), "image/png"))
                .extracting(ex -> ((ImageRejectedException) ex).getReason()).isEqualTo(Reason.DIMENSIONS_INVALID);
        assertThatThrownBy(() -> busy.sanitize(TestImages.png(10, 10), "image/png"))
                .extracting(ex -> ((ImageRejectedException) ex).getReason()).isEqualTo(Reason.PROCESSING_BUSY);
    }

    @Test
    void stripsAllMetadataAndOutputsBaselineRgbJpeg_TC113() throws IOException {
        byte[] input = TestImages.jpegWithMetadata(120, 180);
        assertThat(TestImages.jpegMarkers(input)).contains(0xE1, 0xFE);
        assertThat(new String(input, StandardCharsets.ISO_8859_1)).contains("GPSLatitude", "secret-xmp");

        SanitizedImage out = sanitizer.sanitize(input, "image/jpeg");

        assertThat(out.contentType()).isEqualTo("image/jpeg");
        assertThat(out.width()).isEqualTo(120);
        assertThat(out.height()).isEqualTo(180);
        assertThat(TestImages.jpegMarkers(out.bytes()))
                .doesNotContain(0xE1, 0xE2, 0xED, 0xFE) // EXIF/XMP, ICC, IPTC, comment
                .contains(0xC0); // baseline SOF0
        String text = new String(out.bytes(), StandardCharsets.ISO_8859_1);
        assertThat(text).doesNotContain("GPSLatitude", "secret-xmp", "secret-comment", "Exif");
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(out.bytes()));
        assertThat(decoded.getColorModel().hasAlpha()).isFalse();
    }

    @Test
    void acceptsPngWebpAndCmykJpeg_TC113() {
        assertThat(sanitizer.sanitize(TestImages.png(30, 20), "image/png").width()).isEqualTo(30);
        assertThat(sanitizer.sanitize(TestImages.WEBP_LOSSY, "image/webp").contentType()).isEqualTo("image/jpeg");
        assertThat(sanitizer.sanitize(TestImages.WEBP_LOSSLESS, "image/webp").width()).isEqualTo(1);
        SanitizedImage cmyk = sanitizer.sanitize(TestImages.cmykJpeg(16, 8), "image/jpeg");
        assertThat(cmyk.width()).isEqualTo(16);
        assertThat(cmyk.height()).isEqualTo(8);
    }

    @Test
    void flattensTransparencyOntoBlack_TC113() throws IOException {
        SanitizedImage out = sanitizer.sanitize(TestImages.transparentPng(8, 8), "image/png");
        int rgb = ImageIO.read(new ByteArrayInputStream(out.bytes())).getRGB(4, 4);
        assertThat((rgb >> 16) & 0xFF).isLessThan(16);
        assertThat((rgb >> 8) & 0xFF).isLessThan(16);
        assertThat(rgb & 0xFF).isLessThan(16);
    }

    @Test
    void signatureAndDeclaredTypeChecks_TC113() {
        assertRejected(TestImages.SVG, "image/svg+xml", Reason.UNSUPPORTED_TYPE);
        assertRejected(TestImages.GIF, "image/gif", Reason.UNSUPPORTED_TYPE);
        assertRejected(TestImages.HTML, "image/png", Reason.UNSUPPORTED_TYPE);
        assertRejected(new byte[0], "image/png", Reason.UNSUPPORTED_TYPE);
        assertRejected(TestImages.png(4, 4), "image/jpeg", Reason.TYPE_MISMATCH);
        assertRejected(TestImages.jpeg(4, 4), null, Reason.TYPE_MISMATCH);
        // Parameters and case in the declared type are tolerated.
        assertThat(sanitizer.sanitize(TestImages.png(4, 4), "IMAGE/PNG; charset=binary").width()).isEqualTo(4);
    }

    @Test
    void sizeLimitIsExactly5MiB_TC113() {
        byte[] jpeg = TestImages.jpeg(64, 64);
        assertThat(sanitizer.sanitize(TestImages.paddedTo(jpeg, ImageSanitizer.MAX_BYTES), "image/jpeg").width())
                .isEqualTo(64);
        assertRejected(TestImages.paddedTo(jpeg, ImageSanitizer.MAX_BYTES + 1), "image/jpeg", Reason.TOO_LARGE);
    }

    @Test
    void truncatedImagesAreUnreadable_TC113() {
        byte[] jpeg = TestImages.jpeg(200, 200);
        assertRejected(TestImages.truncated(jpeg, jpeg.length / 2), "image/jpeg", Reason.UNREADABLE);
        byte[] png = TestImages.png(200, 200);
        assertRejected(TestImages.truncated(png, png.length - 20), "image/png", Reason.UNREADABLE);
        byte[] webp = TestImages.WEBP_LOSSY;
        assertRejected(TestImages.truncated(webp, webp.length - 4), "image/webp", Reason.UNREADABLE);
    }

    private void assertRejected(byte[] bytes, String declared, Reason reason) {
        assertThatThrownBy(() -> sanitizer.sanitize(bytes, declared))
                .isInstanceOf(ImageRejectedException.class)
                .extracting(ex -> ((ImageRejectedException) ex).getReason())
                .isEqualTo(reason);
    }
}
