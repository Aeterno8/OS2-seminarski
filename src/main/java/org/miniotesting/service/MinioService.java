package org.miniotesting.service;

import io.minio.*;
import io.minio.errors.*;
import io.minio.messages.Bucket;
import io.minio.messages.Item;
import org.miniotesting.client.MinioClientManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Path;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MinioService {
    private static final Logger logger = LoggerFactory.getLogger(MinioService.class);
    private final MinioClient minioClient;
    
    public MinioService() {
        this.minioClient = MinioClientManager.getInstance();
    }
    
    public void createBucket(String bucketName) {
        try {
            boolean found = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build());
            if (!found) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucketName).build());
                logger.info("Bucket '{}' created successfully", bucketName);
            } else {
                logger.info("Bucket '{}' already exists", bucketName);
            }
        } catch (Exception e) {
            logger.error("Error creating bucket '{}'", bucketName, e);
            throw new RuntimeException("Failed to create bucket", e);
        }
    }
    
    public List<String> listBuckets() {
        try {
            List<Bucket> buckets = minioClient.listBuckets();
            List<String> bucketNames = new ArrayList<>();
            for (Bucket bucket : buckets) {
                bucketNames.add(bucket.name());
            }
            logger.info("Listed {} buckets", bucketNames.size());
            return bucketNames;
        } catch (Exception e) {
            logger.error("Error listing buckets", e);
            throw new RuntimeException("Failed to list buckets", e);
        }
    }
    
    public void deleteBucket(String bucketName) {
        try {
            minioClient.removeBucket(RemoveBucketArgs.builder().bucket(bucketName).build());
            logger.info("Bucket '{}' deleted successfully", bucketName);
        } catch (Exception e) {
            logger.error("Error deleting bucket '{}'", bucketName, e);
            throw new RuntimeException("Failed to delete bucket", e);
        }
    }
    
    public void uploadObject(String bucketName, String objectName, Path filePath) {
        try {
            minioClient.uploadObject(
                UploadObjectArgs.builder()
                    .bucket(bucketName)
                    .object(objectName)
                    .filename(filePath.toString())
                    .build()
            );
            logger.info("Object '{}' uploaded successfully to bucket '{}'", objectName, bucketName);
        } catch (Exception e) {
            logger.error("Error uploading object '{}' to bucket '{}'", objectName, bucketName, e);
            throw new RuntimeException("Failed to upload object", e);
        }
    }
    
    public void uploadObject(String bucketName, String objectName, InputStream inputStream, 
                           long size, String contentType) {
        try {
            minioClient.putObject(
                PutObjectArgs.builder()
                    .bucket(bucketName)
                    .object(objectName)
                    .stream(inputStream, size, -1)
                    .contentType(contentType)
                    .build()
            );
            logger.info("Object '{}' uploaded successfully to bucket '{}'", objectName, bucketName);
        } catch (Exception e) {
            logger.error("Error uploading object '{}' to bucket '{}'", objectName, bucketName, e);
            throw new RuntimeException("Failed to upload object", e);
        }
    }
    
    public void uploadTextObject(String bucketName, String objectName, String content) throws Exception {
        try (ByteArrayInputStream inputStream = new ByteArrayInputStream(content.getBytes())) {
            uploadObject(bucketName, objectName, inputStream, content.length(), "text/plain");
        }
    }
    
    public void downloadObject(String bucketName, String objectName, String downloadPath) {
        try {
            minioClient.downloadObject(
                DownloadObjectArgs.builder()
                    .bucket(bucketName)
                    .object(objectName)
                    .filename(downloadPath)
                    .build()
            );
            logger.info("Object '{}' downloaded successfully from bucket '{}' to '{}'", 
                       objectName, bucketName, downloadPath);
        } catch (Exception e) {
            logger.error("Error downloading object '{}' from bucket '{}'", objectName, bucketName, e);
            throw new RuntimeException("Failed to download object", e);
        }
    }
    
    public InputStream getObject(String bucketName, String objectName) throws Exception {
        try {
            return minioClient.getObject(
                GetObjectArgs.builder()
                    .bucket(bucketName)
                    .object(objectName)
                    .build()
            );
        } catch (Exception e) {
            logger.error("Error getting object '{}' from bucket '{}'", objectName, bucketName, e);
            throw new RuntimeException("Failed to get object", e);
        }
    }
    
    public String getTextObject(String bucketName, String objectName) throws Exception {
        try (InputStream inputStream = getObject(bucketName, objectName)) {
            return new String(inputStream.readAllBytes());
        }
    }
    
    public List<String> listObjects(String bucketName) throws Exception {
        return listObjects(bucketName, null);
    }
    
    public List<String> listObjects(String bucketName, String prefix) {
        try {
            Iterable<Result<Item>> results = minioClient.listObjects(
                ListObjectsArgs.builder()
                    .bucket(bucketName)
                    .prefix(prefix)
                    .recursive(true)
                    .build()
            );
            
            List<String> objectNames = new ArrayList<>();
            for (Result<Item> result : results) {
                Item item = result.get();
                objectNames.add(item.objectName());
            }
            logger.info("Listed {} objects in bucket '{}'", objectNames.size(), bucketName);
            return objectNames;
        } catch (Exception e) {
            logger.error("Error listing objects in bucket '{}'", bucketName, e);
            throw new RuntimeException("Failed to list objects", e);
        }
    }
    
    public void deleteObject(String bucketName, String objectName) {
        try {
            minioClient.removeObject(
                RemoveObjectArgs.builder()
                    .bucket(bucketName)
                    .object(objectName)
                    .build()
            );
            logger.info("Object '{}' deleted successfully from bucket '{}'", objectName, bucketName);
        } catch (Exception e) {
            logger.error("Error deleting object '{}' from bucket '{}'", objectName, bucketName, e);
            throw new RuntimeException("Failed to delete object", e);
        }
    }
    
    public ObjectStat getObjectInfo(String bucketName, String objectName) {
        try {
            StatObjectResponse response = minioClient.statObject(
                StatObjectArgs.builder()
                    .bucket(bucketName)
                    .object(objectName)
                    .build()
            );
            
            return new ObjectStat(
                response.object(),
                response.size(),
                response.lastModified(),
                response.etag(),
                response.contentType(),
                response.userMetadata()
            );
        } catch (Exception e) {
            logger.error("Error getting object info for '{}' in bucket '{}'", objectName, bucketName, e);
            throw new RuntimeException("Failed to get object info", e);
        }
    }
    
    public static class ObjectStat {
        private final String name;
        private final long size;
        private final ZonedDateTime lastModified;
        private final String etag;
        private final String contentType;
        private final Map<String, String> userMetadata;
        
        public ObjectStat(String name, long size, ZonedDateTime lastModified, 
                         String etag, String contentType, Map<String, String> userMetadata) {
            this.name = name;
            this.size = size;
            this.lastModified = lastModified;
            this.etag = etag;
            this.contentType = contentType;
            this.userMetadata = userMetadata;
        }
        
        public String getName() { return name; }
        public long getSize() { return size; }
        public ZonedDateTime getLastModified() { return lastModified; }
        public String getEtag() { return etag; }
        public String getContentType() { return contentType; }
        public Map<String, String> getUserMetadata() { return userMetadata; }
        
        @Override
        public String toString() {
            return String.format("ObjectStat{name='%s', size=%d, lastModified=%s, contentType='%s'}", 
                               name, size, lastModified, contentType);
        }
    }
}