package org.miniotesting.client;

import io.minio.MinioClient;
import org.miniotesting.config.MinioConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MinioClientManager {
    private static final Logger logger = LoggerFactory.getLogger(MinioClientManager.class);
    private static MinioClient minioClient;
    
    public static synchronized MinioClient getInstance() {
        if (minioClient == null) {
            try {
                minioClient = MinioClient.builder()
                    .endpoint(MinioConfig.ENDPOINT)
                    .credentials(MinioConfig.ACCESS_KEY, MinioConfig.SECRET_KEY)
                    .region(MinioConfig.REGION)
                    .build();
                logger.info("MinIO client initialized successfully");
            } catch (Exception e) {
                logger.error("Failed to initialize MinIO client", e);
                throw new RuntimeException("Failed to initialize MinIO client", e);
            }
        }
        return minioClient;
    }
    
    public static void closeClient() {
        if (minioClient != null) {
            minioClient = null;
            logger.info("MinIO client closed");
        }
    }
}
