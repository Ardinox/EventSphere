package com.api.eventsphere.common.qr.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Service
public class QrCodeServiceImpl implements QrCodeService {
    @Override
    public byte[] generateQrCode(String payload, int width, int height) {
        if (payload == null || payload.isBlank()) {
            throw new IllegalArgumentException(
                    "QR code payload cannot be empty"
            );
        }

        if (width < 100 || height < 100
                || width > 2000 || height > 2000) {
            throw new IllegalArgumentException(
                    "QR dimensions must be between 100 and 2000 pixels"
            );
        }

        try{
            Map<EncodeHintType, Object> hints = new HashMap<>();

            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.ERROR_CORRECTION,
                    ErrorCorrectionLevel.M);
            hints.put(EncodeHintType.MARGIN, 2);

            QRCodeWriter qrCodeWriter = new QRCodeWriter();

            BitMatrix bitMatrix = qrCodeWriter.encode(
                    payload,
                    BarcodeFormat.QR_CODE,
                    width,
                    height,
                    hints
            );

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

            MatrixToImageWriter.writeToStream(
                    bitMatrix,
                    "PNG",
                    outputStream
            );
            return outputStream.toByteArray();
        }catch (WriterException | IOException exception){
            throw new IllegalStateException(
                    "Failed to generate QR code",
                    exception
            );
        }
    }
}
