package com.byteforge.setorabackend.common.storage;

import com.byteforge.setorabackend.error.exceptions.FileStorageException;
import com.byteforge.setorabackend.error.exceptions.InvalidFileException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.Set;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Component
public class ImageProcessor {

    private static final Set<String> ALLOWED_INPUT_FORMATS = Set.of("jpeg", "png");

    static {
        ImageIO.setUseCache(false);
    }

    public byte[] process(MultipartFile file, ImageProfile profile) {
        BufferedImage decoded = readAndValidate(file, profile);
        try {
            return resizeAndEncode(decoded, profile);
        } catch (IOException e) {
            log.error("Failed to encode image as {}", profile.outputFormat(), e);
            throw new FileStorageException("Could not encode processed image", e);
        }
    }

    private BufferedImage readAndValidate(MultipartFile file, ImageProfile profile) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("No file received");
        }
        if (file.getSize() > profile.maxBytes()) {
            long maxMb = profile.maxBytes() / (1024 * 1024);
            throw new InvalidFileException("Image is too large, max size is " + maxMb + "MB");
        }

        try (InputStream in = file.getInputStream();
                ImageInputStream iis = ImageIO.createImageInputStream(in)) {

            if (iis == null) {
                throw new InvalidFileException("Invalid image file");
            }

            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw new InvalidFileException("Unsupported or invalid image format");
            }

            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase();
                if (!ALLOWED_INPUT_FORMATS.contains(format)) {
                    throw new InvalidFileException("Only JPEG and PNG images are accepted");
                }

                reader.setInput(iis, true, true);
                long w = reader.getWidth(0);
                long h = reader.getHeight(0);
                if (w <= 0 || h <= 0) {
                    throw new InvalidFileException("Invalid image dimensions");
                }

                long pixels;
                try {
                    pixels = Math.multiplyExact(w, h);
                } catch (ArithmeticException ex) {
                    throw new InvalidFileException("Image dimensions are too large");
                }
                if (pixels > profile.maxPixels()) {
                    throw new InvalidFileException("Image dimensions are too large");
                }

                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw new InvalidFileException("Invalid image file");
                }
                return decoded;
            } finally {
                reader.dispose();
            }
        } catch (InvalidFileException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw new InvalidFileException("Could not read uploaded image");
        }
    }

    private byte[] resizeAndEncode(BufferedImage src, ImageProfile profile) throws IOException {
        double scale = Math.min(1.0, (double) profile.maxDimension() / Math.max(src.getWidth(), src.getHeight()));
        int w = Math.max(1, (int) Math.round(src.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(src.getHeight() * scale));

        boolean isJpeg = "jpeg".equalsIgnoreCase(profile.outputFormat());
        int imageType = isJpeg ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB;

        BufferedImage out = new BufferedImage(w, h, imageType);
        Graphics2D g = out.createGraphics();
        try {
            if (isJpeg) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, w, h);
            }
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(src, 0, 0, w, h, null);
        } finally {
            g.dispose();
        }

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        if (isJpeg) {
            writeJpeg(out, bos, profile.jpegQuality());
        } else {
            if (!ImageIO.write(out, profile.outputFormat(), bos)) {
                throw new IOException("No writer available for format: " + profile.outputFormat());
            }
        }

        byte[] result = bos.toByteArray();
        log.trace(
                "Processed image {}x{} -> {}x{} ({}, {} bytes)",
                src.getWidth(),
                src.getHeight(),
                w,
                h,
                profile.outputFormat(),
                result.length);
        return result;
    }

    private void writeJpeg(BufferedImage image, ByteArrayOutputStream bos, float quality) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("No JPEG writer available");
        }
        ImageWriter writer = writers.next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(bos)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
    }
}
