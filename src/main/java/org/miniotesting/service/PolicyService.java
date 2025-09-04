package org.miniotesting.service;

import io.minio.SetBucketPolicyArgs;
import io.minio.GetBucketPolicyArgs;
import io.minio.MinioClient;
import org.miniotesting.client.MinioClientManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PolicyService {
    private static final Logger logger = LoggerFactory.getLogger(PolicyService.class);
    private final MinioClient minioClient;
    
    public PolicyService() {
        this.minioClient = MinioClientManager.getInstance();
    }
    
    public void setBucketPolicy(String bucketName, BucketPolicyType policyType) throws Exception {
        String policy = generateBucketPolicy(bucketName, policyType);
        try {
            minioClient.setBucketPolicy(
                SetBucketPolicyArgs.builder()
                    .bucket(bucketName)
                    .config(policy)
                    .build()
            );
            logger.info("Policy '{}' applied to bucket '{}'", policyType, bucketName);
        } catch (Exception e) {
            logger.error("Error setting policy for bucket '{}'", bucketName, e);
            throw new RuntimeException("Failed to set bucket policy", e);
        }
    }
    
    public String getBucketPolicy(String bucketName) throws Exception {
        try {
            return minioClient.getBucketPolicy(
                GetBucketPolicyArgs.builder()
                    .bucket(bucketName)
                    .build()
            );
        } catch (Exception e) {
            logger.error("Error getting policy for bucket '{}'", bucketName, e);
            throw new RuntimeException("Failed to get bucket policy", e);
        }
    }
    
    private String generateBucketPolicy(String bucketName, BucketPolicyType policyType) {
        String resource = "arn:aws:s3:::" + bucketName + "/*";
        String bucketResource = "arn:aws:s3:::" + bucketName;
        
        switch (policyType) {
            case READ_ONLY:
                return String.format(READ_ONLY_POLICY_TEMPLATE, resource);
            case WRITE_ONLY:
                return String.format(WRITE_ONLY_POLICY_TEMPLATE, resource, bucketResource);
            case READ_WRITE:
                return String.format(READ_WRITE_POLICY_TEMPLATE, resource, bucketResource, resource);
            case PRIVATE:
                return PRIVATE_POLICY_TEMPLATE;
            default:
                throw new IllegalArgumentException("Unknown policy type: " + policyType);
        }
    }
    
    public enum BucketPolicyType {
        READ_ONLY,
        WRITE_ONLY,
        READ_WRITE,
        PRIVATE
    }
    
    private static final String READ_ONLY_POLICY_TEMPLATE = """
        {
            "Version": "2012-10-17",
            "Statement": [
                {
                    "Effect": "Allow",
                    "Principal": "*",
                    "Action": [
                        "s3:GetObject"
                    ],
                    "Resource": "%s"
                }
            ]
        }
        """;
    
    private static final String WRITE_ONLY_POLICY_TEMPLATE = """
        {
            "Version": "2012-10-17",
            "Statement": [
                {
                    "Effect": "Allow",
                    "Principal": "*",
                    "Action": [
                        "s3:PutObject"
                    ],
                    "Resource": "%s"
                },
                {
                    "Effect": "Allow",
                    "Principal": "*",
                    "Action": [
                        "s3:ListBucket"
                    ],
                    "Resource": "%s"
                }
            ]
        }
        """;
    
    private static final String READ_WRITE_POLICY_TEMPLATE = """
        {
            "Version": "2012-10-17",
            "Statement": [
                {
                    "Effect": "Allow",
                    "Principal": "*",
                    "Action": [
                        "s3:GetObject",
                        "s3:PutObject",
                        "s3:DeleteObject"
                    ],
                    "Resource": "%s"
                },
                {
                    "Effect": "Allow",
                    "Principal": "*",
                    "Action": [
                        "s3:ListBucket"
                    ],
                    "Resource": "%s"
                }
            ]
        }
        """;
    
    private static final String PRIVATE_POLICY_TEMPLATE = """
        {
            "Version": "2012-10-17",
            "Statement": []
        }
        """;
}