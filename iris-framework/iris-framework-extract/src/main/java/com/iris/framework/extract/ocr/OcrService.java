package com.iris.framework.extract.ocr;

import java.awt.image.BufferedImage;

public interface OcrService {
    boolean isEnabled();

    String recognize(BufferedImage image);
}
