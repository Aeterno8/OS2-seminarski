package org.miniotesting.config;

public class MinioConfig {
    public static final String ENDPOINT = "http://localhost:9000";
    public static final String ACCESS_KEY = "minioadmin";
    public static final String SECRET_KEY = "minioadmin123";
    public static final String DEFAULT_BUCKET = "test-bucket";
    public static final String REGION = "us-east-1";
    
    public static final String PERFORMANCE_BUCKET = "performance-test";
    public static final String POLICY_TEST_BUCKET = "policy-test";
    
    private MinioConfig() {
    }
}
