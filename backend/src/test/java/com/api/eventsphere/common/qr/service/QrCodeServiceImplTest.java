
package com.api.eventsphere.common.qr.service;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class QrCodeServiceImplTest {

    private QrCodeServiceImpl qrCodeService;

    @BeforeEach
    void setUp() {
        qrCodeService = new QrCodeServiceImpl();
    }

    @Test
    void generateQrCodeShouldReturnValidPng() throws Exception {

        byte[] qrBytes = qrCodeService.generateQrCode(
                "https://eventsphere.com/event/ABC12345",
                300,
                300
        );

        assertNotNull(qrBytes);
        assertTrue(qrBytes.length > 0);

        BufferedImage image = ImageIO.read(
                new ByteArrayInputStream(qrBytes)
        );

        assertNotNull(image);
        assertEquals(300, image.getWidth());
        assertEquals(300, image.getHeight());
    }

    @Test
    void generatedQrCodeShouldDecodeToOriginalPayload()
            throws Exception {

        String originalPayload =
                "https://eventsphere.com/join/ABC12345";

        byte[] qrBytes = qrCodeService.generateQrCode(
                originalPayload,
                300,
                300
        );

        BufferedImage image = ImageIO.read(
                new ByteArrayInputStream(qrBytes)
        );

        BinaryBitmap bitmap = new BinaryBitmap(
                new HybridBinarizer(
                        new BufferedImageLuminanceSource(image)
                )
        );

        Result result = new MultiFormatReader().decode(
                bitmap,
                Map.of(DecodeHintType.CHARACTER_SET, "UTF-8")
        );

        assertEquals(originalPayload, result.getText());
    }

    @Test
    void generateQrCodeShouldRejectNullPayload() {

        assertThrows(
                IllegalArgumentException.class,
                () -> qrCodeService.generateQrCode(
                        null, 300, 300
                )
        );
    }

    @Test
    void generateQrCodeShouldRejectBlankPayload() {

        assertThrows(
                IllegalArgumentException.class,
                () -> qrCodeService.generateQrCode(
                        "   ", 300, 300
                )
        );
    }

    @Test
    void generateQrCodeShouldRejectInvalidDimensions() {

        assertThrows(
                IllegalArgumentException.class,
                () -> qrCodeService.generateQrCode(
                        "test", 50, 300
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> qrCodeService.generateQrCode(
                        "test", 300, 3000
                )
        );
    }
}
