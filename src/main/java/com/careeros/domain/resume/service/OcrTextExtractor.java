package com.careeros.domain.resume.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class OcrTextExtractor {

    // OCR fallback for scanned PDFs — stub for MVP.
    public String extract(byte[] pdfBytes) {
        log.debug("OcrTextExtractor: stub — OCR not implemented in MVP");
        return "";
    }
}
