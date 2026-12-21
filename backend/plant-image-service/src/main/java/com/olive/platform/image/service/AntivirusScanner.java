package com.olive.platform.image.service;

import com.olive.platform.image.entity.AntivirusStatus;

public interface AntivirusScanner {
    AntivirusStatus scan(byte[] content);
}
