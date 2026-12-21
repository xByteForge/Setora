package com.byteforge.setorabackend.unit.common.storage;

import static org.junit.jupiter.api.Assertions.*;

import com.byteforge.setorabackend.common.storage.ImageProcessor;
import com.byteforge.setorabackend.common.storage.ImageProfile;
import com.byteforge.setorabackend.error.exceptions.InvalidFileException;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class ImageProcessorTest {

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

    private ImageProcessor imageProcessor;

    @BeforeEach
    void setUp() {
        imageProcessor = new ImageProcessor();
    }

    private static byte[] imageBytes(int width, int height, String format) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.ORANGE);
            graphics.fillRect(0, 0, width, height);
        } finally {
            graphics.dispose();
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, format, out), "no writer for " + format);
        return out.toByteArray();
    }

    private static byte[] transparentPngBytes(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setComposite(AlphaComposite.Clear);
            graphics.fillRect(0, 0, width, height);
        } finally {
            graphics.dispose();
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, "png", out));
        return out.toByteArray();
    }

    private static MockMultipartFile upload(byte[] content, String contentType) {
        return new MockMultipartFile("file", "photo", contentType, content);
    }

    // business photo profile
    @Test
    void process_largeBusinessPhoto_scalesDownAndEncodesAsJpeg() throws IOException {
        byte[] input = imageBytes(3000, 1500, "png");

        byte[] output = imageProcessor.process(upload(input, "image/png"), ImageProfile.BUSINESS_PHOTO);

        assertArrayEquals(JPEG_SIGNATURE, Arrays.copyOf(output, JPEG_SIGNATURE.length));
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(output));
        assertNotNull(decoded);
        assertEquals(ImageProfile.BUSINESS_PHOTO.maxDimension(), decoded.getWidth());
        assertEquals(ImageProfile.BUSINESS_PHOTO.maxDimension() / 2, decoded.getHeight());
    }

    @Test
    void process_transparentPngAsBusinessPhoto_flattensTransparencyToWhite() throws IOException {
        byte[] transparentPng = transparentPngBytes(32, 32);

        byte[] output = imageProcessor.process(upload(transparentPng, "image/png"), ImageProfile.BUSINESS_PHOTO);

        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(output));
        assertNotNull(decoded);
        Color centerPixel = new Color(decoded.getRGB(16, 16));
        assertEquals(Color.WHITE, centerPixel);
    }

    @Test
    void process_fileBetween2MBAnd8MB_succeedsForBusinessPhotoButFailsForAvatar() {
        // Fake a 3MB payload on a valid PNG header by appending trailing bytes
        byte[] validSmallPng;
        try {
            validSmallPng = imageBytes(32, 32, "png");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        byte[] threeMbPayload = Arrays.copyOf(validSmallPng, 3 * 1024 * 1024);

        assertDoesNotThrow(
                () -> imageProcessor.process(upload(threeMbPayload, "image/png"), ImageProfile.BUSINESS_PHOTO));
        assertThrows(
                InvalidFileException.class,
                () -> imageProcessor.process(upload(threeMbPayload, "image/png"), ImageProfile.AVATAR));
    }

    // avatar profile
    @Test
    void process_largeAvatar_scalesTo512AndEncodesAsPng() throws IOException {
        byte[] input = imageBytes(1024, 512, "jpeg");

        byte[] output = imageProcessor.process(upload(input, "image/jpeg"), ImageProfile.AVATAR);

        assertArrayEquals(PNG_SIGNATURE, Arrays.copyOf(output, PNG_SIGNATURE.length));
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(output));
        assertNotNull(decoded);
        assertEquals(512, decoded.getWidth());
        assertEquals(256, decoded.getHeight());
    }

    // validation & security checks
    @Test
    void process_nullOrEmptyFile_throwsInvalidFile() {
        assertThrows(InvalidFileException.class, () -> imageProcessor.process(null, ImageProfile.BUSINESS_PHOTO));
        assertThrows(
                InvalidFileException.class,
                () -> imageProcessor.process(upload(new byte[0], "image/png"), ImageProfile.BUSINESS_PHOTO));
    }

    @Test
    void process_oversizedFile_throwsInvalidFile() {
        byte[] overLimit = new byte[(int) ImageProfile.BUSINESS_PHOTO.maxBytes() + 1];

        assertThrows(
                InvalidFileException.class,
                () -> imageProcessor.process(upload(overLimit, "image/jpeg"), ImageProfile.BUSINESS_PHOTO));
    }

    @Test
    void process_unsupportedFormat_throwsInvalidFile() throws IOException {
        byte[] gif = imageBytes(32, 32, "gif");
        byte[] text = "not an image".getBytes(StandardCharsets.UTF_8);

        assertThrows(
                InvalidFileException.class,
                () -> imageProcessor.process(upload(gif, "image/gif"), ImageProfile.BUSINESS_PHOTO));
        assertThrows(
                InvalidFileException.class,
                () -> imageProcessor.process(upload(text, "image/png"), ImageProfile.BUSINESS_PHOTO));
    }

    @Test
    void process_exceedingMaxPixels_throwsInvalidFile() throws IOException {
        // 5001 x 5000 = 25,005,000 pixels > 25,000,000 BUSINESS_PHOTO limit
        byte[] pixelBomb = imageBytes(5001, 5000, "png");

        assertThrows(
                InvalidFileException.class,
                () -> imageProcessor.process(upload(pixelBomb, "image/png"), ImageProfile.BUSINESS_PHOTO));
    }

    @Test
    void process_truncatedImage_throwsInvalidFile() throws IOException {
        byte[] truncated = Arrays.copyOf(imageBytes(64, 64, "png"), 40);

        assertThrows(
                InvalidFileException.class,
                () -> imageProcessor.process(upload(truncated, "image/png"), ImageProfile.BUSINESS_PHOTO));
    }
}
