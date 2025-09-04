package org.miniotesting;

import org.junit.jupiter.api.*;
import org.miniotesting.service.MinioService;
import org.miniotesting.service.PolicyService;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class PolicyServiceTest {
    private static PolicyService policyService;
    private static MinioService minioService;
    private static final String TEST_BUCKET = "policy-test-bucket";
    
    @BeforeAll
    static void setUp() {
        policyService = new PolicyService();
        minioService = new MinioService();
        
        minioService.createBucket(TEST_BUCKET);
    }
    
    @Test
    @Order(1)
    @DisplayName("Set READ_ONLY policy")
    void testSetReadOnlyPolicy() {
        assertDoesNotThrow(() -> {
            policyService.setBucketPolicy(TEST_BUCKET, PolicyService.BucketPolicyType.READ_ONLY);
        });
    }
    
    @Test
    @Order(2)
    @DisplayName("Get bucket policy")
    void testGetBucketPolicy() throws Exception {
        String policy = policyService.getBucketPolicy(TEST_BUCKET);
        assertNotNull(policy);
        assertTrue(policy.contains("GetObject"));
        assertTrue(policy.contains(TEST_BUCKET));
    }
    
    @Test
    @Order(3)
    @DisplayName("Set WRITE_ONLY policy")
    void testSetWriteOnlyPolicy() {
        assertDoesNotThrow(() -> {
            policyService.setBucketPolicy(TEST_BUCKET, PolicyService.BucketPolicyType.WRITE_ONLY);
        });
    }
    
    @Test
    @Order(4)
    @DisplayName("Set READ_WRITE policy")
    void testSetReadWritePolicy() {
        assertDoesNotThrow(() -> {
            policyService.setBucketPolicy(TEST_BUCKET, PolicyService.BucketPolicyType.READ_WRITE);
        });
        
        assertDoesNotThrow(() -> {
            String policy = policyService.getBucketPolicy(TEST_BUCKET);
            assertTrue(policy.contains("GetObject"));
            assertTrue(policy.contains("PutObject"));
            assertTrue(policy.contains("DeleteObject"));
            assertTrue(policy.contains("ListBucket"));
        });
    }
    
    @Test
    @Order(5)
    @DisplayName("Set PRIVATE policy")
    void testSetPrivatePolicy() {
        assertDoesNotThrow(() -> {
            policyService.setBucketPolicy(TEST_BUCKET, PolicyService.BucketPolicyType.PRIVATE);
        });
        
        assertDoesNotThrow(() -> {
            String policy = policyService.getBucketPolicy(TEST_BUCKET);
            assertNotNull(policy);
            assertTrue(policy.contains("[]") || policy.contains("\"Statement\": []"));
        });
    }
    
    @Test
    @Order(6)
    @DisplayName("Handle non-existent bucket policy")
    void testNonExistentBucketPolicy() {
        assertThrows(RuntimeException.class, () -> {
            policyService.getBucketPolicy("non-existent-bucket");
        });
    }
    
    @AfterAll
    static void tearDown() {
        try {
            minioService.deleteBucket(TEST_BUCKET);
        } catch (Exception e) {
            System.err.println("Error during cleanup: " + e.getMessage());
        }
    }
}