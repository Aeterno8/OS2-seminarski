package org.miniotesting.filesystem;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * HTTP client for the filesystem service that mirrors MinIO operations
 * for fair performance comparison.
 */
public class FileSystemHttpClient {
    private static final Logger logger = LoggerFactory.getLogger(FileSystemHttpClient.class);
    private final String baseUrl;
    
    public FileSystemHttpClient(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
    
    public void createBucket(String bucketName) throws Exception {
        URL url = new URL(baseUrl + "/bucket/" + bucketName);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("PUT");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(30000);
        
        int responseCode = conn.getResponseCode();
        if (responseCode != 201 && responseCode != 409) { // 409 = already exists
            throw new RuntimeException("Failed to create bucket: " + responseCode + " " + readErrorResponse(conn));
        }
        conn.disconnect();
        logger.debug("Created bucket: {}", bucketName);
    }
    
    public List<String> listBuckets() throws Exception {
        URL url = new URL(baseUrl + "/buckets");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(30000);
        
        if (conn.getResponseCode() != 200) {
            throw new RuntimeException("Failed to list buckets: " + conn.getResponseCode() + " " + readErrorResponse(conn));
        }
        
        String response = readResponse(conn);
        conn.disconnect();
        
        // Parse JSON response: {"buckets":["bucket1","bucket2"]}
        List<String> buckets = new ArrayList<>();
        Pattern pattern = Pattern.compile("\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(response);
        boolean inBucketsArray = false;
        
        while (matcher.find()) {
            String match = matcher.group(1);
            if ("buckets".equals(match)) {
                inBucketsArray = true;
            } else if (inBucketsArray && !match.isEmpty()) {
                buckets.add(match);
            }
        }
        
        logger.debug("Listed {} buckets", buckets.size());
        return buckets;
    }
    
    public void deleteBucket(String bucketName) throws Exception {
        URL url = new URL(baseUrl + "/bucket/" + bucketName);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("DELETE");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(30000);
        
        int responseCode = conn.getResponseCode();
        if (responseCode != 204 && responseCode != 404) { // 404 = doesn't exist
            throw new RuntimeException("Failed to delete bucket: " + responseCode + " " + readErrorResponse(conn));
        }
        conn.disconnect();
        logger.debug("Deleted bucket: {}", bucketName);
    }
    
    public void uploadObject(String bucketName, String objectName, byte[] data) throws Exception {
        URL url = new URL(baseUrl + "/bucket/" + bucketName + "/" + objectName);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("PUT");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(30000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/octet-stream");
        conn.setRequestProperty("Content-Length", String.valueOf(data.length));
        
        try (OutputStream os = conn.getOutputStream()) {
            os.write(data);
            os.flush();
        }
        
        if (conn.getResponseCode() != 201) {
            throw new RuntimeException("Failed to upload object: " + conn.getResponseCode() + " " + readErrorResponse(conn));
        }
        conn.disconnect();
        logger.debug("Uploaded object: {}/{} ({} bytes)", bucketName, objectName, data.length);
    }
    
    public void uploadObject(String bucketName, String objectName, InputStream inputStream, long size) throws Exception {
        URL url = new URL(baseUrl + "/bucket/" + bucketName + "/" + objectName);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("PUT");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(30000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/octet-stream");
        conn.setRequestProperty("Content-Length", String.valueOf(size));
        
        try (OutputStream os = conn.getOutputStream()) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                os.write(buffer, 0, bytesRead);
            }
            os.flush();
        }
        
        if (conn.getResponseCode() != 201) {
            throw new RuntimeException("Failed to upload object: " + conn.getResponseCode() + " " + readErrorResponse(conn));
        }
        conn.disconnect();
        logger.debug("Uploaded object: {}/{} ({} bytes)", bucketName, objectName, size);
    }
    
    public byte[] downloadObject(String bucketName, String objectName) throws Exception {
        URL url = new URL(baseUrl + "/bucket/" + bucketName + "/" + objectName);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(30000);
        
        if (conn.getResponseCode() != 200) {
            throw new RuntimeException("Failed to download object: " + conn.getResponseCode() + " " + readErrorResponse(conn));
        }
        
        byte[] data;
        try (InputStream is = conn.getInputStream();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = is.read(buffer)) != -1) {
                baos.write(buffer, 0, bytesRead);
            }
            data = baos.toByteArray();
        }
        
        conn.disconnect();
        logger.debug("Downloaded object: {}/{} ({} bytes)", bucketName, objectName, data.length);
        return data;
    }
    
    public InputStream getObjectStream(String bucketName, String objectName) throws Exception {
        URL url = new URL(baseUrl + "/bucket/" + bucketName + "/" + objectName);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(30000);
        
        if (conn.getResponseCode() != 200) {
            throw new RuntimeException("Failed to get object stream: " + conn.getResponseCode() + " " + readErrorResponse(conn));
        }
        
        return conn.getInputStream();
    }
    
    public void deleteObject(String bucketName, String objectName) throws Exception {
        URL url = new URL(baseUrl + "/bucket/" + bucketName + "/" + objectName);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("DELETE");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(30000);
        
        int responseCode = conn.getResponseCode();
        if (responseCode != 204 && responseCode != 404) { // 404 = doesn't exist
            throw new RuntimeException("Failed to delete object: " + responseCode + " " + readErrorResponse(conn));
        }
        conn.disconnect();
        logger.debug("Deleted object: {}/{}", bucketName, objectName);
    }
    
    public List<String> listObjects(String bucketName) throws Exception {
        URL url = new URL(baseUrl + "/bucket/" + bucketName);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(30000);
        
        if (conn.getResponseCode() != 200) {
            throw new RuntimeException("Failed to list objects: " + conn.getResponseCode() + " " + readErrorResponse(conn));
        }
        
        String response = readResponse(conn);
        conn.disconnect();
        
        // Parse JSON response: {"objects":["obj1","obj2"]}
        List<String> objects = new ArrayList<>();
        Pattern pattern = Pattern.compile("\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(response);
        boolean inObjectsArray = false;
        
        while (matcher.find()) {
            String match = matcher.group(1);
            if ("objects".equals(match)) {
                inObjectsArray = true;
            } else if (inObjectsArray && !match.isEmpty()) {
                objects.add(match);
            }
        }
        
        logger.debug("Listed {} objects in bucket {}", objects.size(), bucketName);
        return objects;
    }
    
    private String readResponse(HttpURLConnection conn) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            return response.toString();
        }
    }
    
    private String readErrorResponse(HttpURLConnection conn) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8))) {
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            return response.toString();
        } catch (IOException e) {
            return "Unable to read error response";
        }
    }
}