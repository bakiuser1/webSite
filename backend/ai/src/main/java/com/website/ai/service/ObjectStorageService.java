package com.website.ai.service;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.SetBucketPolicyArgs;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;

/**
 * AI 模块对象存储：附件与生成文件存放于 MinIO，桶公共读以便下载。
 */
@Service
public class ObjectStorageService {

    private final MinioClient client;
    private final String bucket;
    private final String endpoint;

    public ObjectStorageService(@Value("${minio.endpoint}") String endpoint,
                                @Value("${minio.access-key}") String accessKey,
                                @Value("${minio.secret-key}") String secretKey,
                                @Value("${minio.bucket}") String bucket) {
        this.endpoint = endpoint;
        this.bucket = bucket;
        this.client = MinioClient.builder().endpoint(endpoint).credentials(accessKey, secretKey).build();
        ensureBucket();
    }

    private void ensureBucket() {
        try {
            boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!exists) {
                client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
            client.setBucketPolicy(SetBucketPolicyArgs.builder().bucket(bucket).config(publicReadPolicy()).build());
        } catch (Exception e) {
            throw new IllegalStateException("初始化 MinIO 失败", e);
        }
    }

    public String upload(String objectName, InputStream in, long size, String contentType) {
        try {
            client.putObject(PutObjectArgs.builder()
                    .bucket(bucket).object(objectName)
                    .stream(in, size, -1)
                    .contentType(contentType).build());
            return endpoint + "/" + bucket + "/" + objectName;
        } catch (Exception e) {
            throw new IllegalStateException("上传文件失败", e);
        }
    }

    public InputStream download(String objectName) {
        try {
            return client.getObject(GetObjectArgs.builder().bucket(bucket).object(objectName).build());
        } catch (Exception e) {
            throw new IllegalStateException("下载文件失败", e);
        }
    }

    private String publicReadPolicy() {
        return """
                {
                  "Version": "2012-10-17",
                  "Statement": [
                    {"Effect": "Allow", "Principal": {"AWS": ["*"]},
                     "Action": ["s3:GetObject"], "Resource": ["arn:aws:s3:::%s/*"]}
                  ]
                }
                """.formatted(bucket);
    }
}
