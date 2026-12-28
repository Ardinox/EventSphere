package com.api.eventsphere.common.qr.service;

public interface QrCodeService {
    byte[] generateQrCode(String payload, int width, int height);
}
