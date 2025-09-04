package org.miniotesting;

import org.junit.jupiter.api.*;
import org.miniotesting.config.MinioConfig;
import org.miniotesting.service.MinioService;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class MinioServiceTest {
    private static MinioService minioService;
    private static final String TEST_BUCKET = "junit-test-bucket";
    private static final String TEST_OBJECT = "test-object.txt";
    private static final String TEST_CONTENT = "Hello, MinIO World!";
    
    @BeforeAll
    static void setUp() {
        minioService = new MinioService();
    }
    
    @Test
    @Order(1)
    @DisplayName("Create bucket")
    void testCreateBucket() {
        assertDoesNotThrow(() -> {
            minioService.createBucket(TEST_BUCKET);
        });
    }
    
    @Test
    @Order(2)
    @DisplayName("List buckets should include test bucket")
    void testListBuckets() throws Exception {
        List<String> buckets = minioService.listBuckets();
        assertTrue(buckets.contains(TEST_BUCKET));
    }
    
    @Test
    @Order(3)
    @DisplayName("Upload text object")
    void testUploadTextObject() {
        assertDoesNotThrow(() -> {
            minioService.uploadTextObject(TEST_BUCKET, TEST_OBJECT, TEST_CONTENT);
        });
    }
    
    @Test
    @Order(4)
    @DisplayName("List objects should include uploaded object")
    void testListObjects() throws Exception {
        List<String> objects = minioService.listObjects(TEST_BUCKET);
        assertTrue(objects.contains(TEST_OBJECT));
    }
    
    @Test
    @Order(5)
    @DisplayName("Get text object content")
    void testGetTextObject() throws Exception {
        String content = minioService.getTextObject(TEST_BUCKET, TEST_OBJECT);
        assertEquals(TEST_CONTENT, content);
    }
    
    @Test
    @Order(6)
    @DisplayName("Get object info")
    void testGetObjectInfo() throws Exception {
        MinioService.ObjectStat objectStat = minioService.getObjectInfo(TEST_BUCKET, TEST_OBJECT);
        assertNotNull(objectStat);
        assertEquals(TEST_OBJECT, objectStat.getName());
        assertEquals(TEST_CONTENT.length(), objectStat.getSize());
        assertEquals("text/plain", objectStat.getContentType());
    }
    
    @Test
    @Order(7)
    @DisplayName("Upload and download file")
    void testUploadDownloadFile() throws Exception {
        Path tempFile = Files.createTempFile("test", ".txt");
        Files.write(tempFile, TEST_CONTENT.getBytes());
        
        String fileObject = "file-test.txt";
        
        try {
            minioService.uploadObject(TEST_BUCKET, fileObject, tempFile);
            
            Path downloadPath = Files.createTempFile("download-" + System.currentTimeMillis(), ".txt");
            Files.deleteIfExists(downloadPath);
            minioService.downloadObject(TEST_BUCKET, fileObject, downloadPath.toString());
            
            String downloadedContent = Files.readString(downloadPath);
            assertEquals(TEST_CONTENT, downloadedContent);
            
            minioService.deleteObject(TEST_BUCKET, fileObject);
            Files.deleteIfExists(downloadPath);
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }
    
    @Test
    @Order(8)
    @DisplayName("Upload with InputStream")
    void testUploadWithInputStream() throws Exception {
        String streamObject = "stream-test.txt";
        byte[] data = TEST_CONTENT.getBytes();
        
        try (ByteArrayInputStream inputStream = new ByteArrayInputStream(data)) {
            minioService.uploadObject(TEST_BUCKET, streamObject, inputStream, data.length, "text/plain");
        }
        
        String content = minioService.getTextObject(TEST_BUCKET, streamObject);
        assertEquals(TEST_CONTENT, content);
        
        minioService.deleteObject(TEST_BUCKET, streamObject);
    }
    
    @Test
    @Order(9)
    @DisplayName("List objects with prefix")
    void testListObjectsWithPrefix() throws Exception {
        String prefix = "prefix-test-";
        String object1 = prefix + "1.txt";
        String object2 = prefix + "2.txt";
        String object3 = "different-prefix.txt";
        
        minioService.uploadTextObject(TEST_BUCKET, object1, "content1");
        minioService.uploadTextObject(TEST_BUCKET, object2, "content2");
        minioService.uploadTextObject(TEST_BUCKET, object3, "content3");
        
        List<String> prefixObjects = minioService.listObjects(TEST_BUCKET, prefix);
        
        assertTrue(prefixObjects.contains(object1));
        assertTrue(prefixObjects.contains(object2));
        assertFalse(prefixObjects.contains(object3));
        
        minioService.deleteObject(TEST_BUCKET, object1);
        minioService.deleteObject(TEST_BUCKET, object2);
        minioService.deleteObject(TEST_BUCKET, object3);
    }
    
    @Test
    @Order(10)
    @DisplayName("Delete object")
    void testDeleteObject() throws Exception {
        String deleteTest = "delete-test.txt";
        minioService.uploadTextObject(TEST_BUCKET, deleteTest, "to be deleted");
        
        List<String> objects = minioService.listObjects(TEST_BUCKET);
        assertTrue(objects.contains(deleteTest));
        
        minioService.deleteObject(TEST_BUCKET, deleteTest);
        
        objects = minioService.listObjects(TEST_BUCKET);
        assertFalse(objects.contains(deleteTest));
    }
    
    @Test
    @Order(11)
    @DisplayName("Get object as InputStream")
    void testGetObjectAsInputStream() throws Exception {
        try (InputStream inputStream = minioService.getObject(TEST_BUCKET, TEST_OBJECT)) {
            String content = new String(inputStream.readAllBytes());
            assertEquals(TEST_CONTENT, content);
        }
    }
    
    @Test
    @Order(12)
    @DisplayName("Handle non-existent object")
    void testNonExistentObject() {
        assertThrows(RuntimeException.class, () -> {
            minioService.getTextObject(TEST_BUCKET, "non-existent-object.txt");
        });
    }
    
    @Test
    @Order(13)
    @DisplayName("Handle non-existent bucket")
    void testNonExistentBucket() {
        assertThrows(RuntimeException.class, () -> {
            minioService.listObjects("non-existent-bucket");
        });
    }
    
    @AfterAll
    static void tearDown() {
        try {
            List<String> objects = minioService.listObjects(TEST_BUCKET);
            for (String object : objects) {
                minioService.deleteObject(TEST_BUCKET, object);
            }
            
            minioService.deleteBucket(TEST_BUCKET);
        } catch (Exception e) {
            System.err.println("Error during cleanup: " + e.getMessage());
        }
    }
}