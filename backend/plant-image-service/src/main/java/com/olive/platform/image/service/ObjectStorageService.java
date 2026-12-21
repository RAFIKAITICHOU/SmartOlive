package com.olive.platform.image.service;

public interface ObjectStorageService {

    void upload(String objectKey, byte[] content, String contentType);

    byte[] download(String objectKey);
}
