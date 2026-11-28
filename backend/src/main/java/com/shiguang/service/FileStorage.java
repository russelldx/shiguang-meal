package com.shiguang.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * 文件存储抽象。当前实现写本地磁盘，单机演示足够；
 * 多实例部署时替换为对象存储（MinIO/OSS）实现即可，业务层不感知。
 */
public interface FileStorage {

    /** 保存图片并返回可直接访问的相对地址。 */
    String storeImage(MultipartFile file, String category);
}
