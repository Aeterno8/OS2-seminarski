package org.miniotesting.filesystem;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Executors;

public class FileSystemHttpService {
    private static final Logger logger = LoggerFactory.getLogger(FileSystemHttpService.class);
    private static final int PORT = 9002;
    private final Path storageRoot;
    private HttpServer server;
    
    public FileSystemHttpService() {
        this.storageRoot = Paths.get("/data/filesystem-storage");
    }
    
    public static void main(String[] args) throws Exception {
        FileSystemHttpService service = new FileSystemHttpService();
        service.start();
        
        System.out.println("Filesystem HTTP Service started on port " + PORT);
        System.out.println("Press Ctrl+C to stop");
        Runtime.getRuntime().addShutdownHook(new Thread(service::stop));
        
        Thread.currentThread().join();
    }
    
    public void start() throws IOException {
        Files.createDirectories(storageRoot);
        
        server = HttpServer.create(new InetSocketAddress(PORT), 0);
        
        server.createContext("/health", new HealthHandler());
        server.createContext("/buckets", new ListBucketsHandler());
        server.createContext("/bucket", new BucketHandler());
        
        server.setExecutor(Executors.newFixedThreadPool(10));
        server.start();
        
        logger.info("Filesystem HTTP Service started on port {}", PORT);
    }
    
    public void stop() {
        if (server != null) {
            server.stop(2);
            logger.info("Filesystem HTTP Service stopped");
        }
    }
    
    private class HealthHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String response = "OK";
            exchange.getResponseHeaders().set("Content-Type", "text/plain");
            exchange.sendResponseHeaders(200, response.length());
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response.getBytes());
            }
        }
    }
    
    private class ListBucketsHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendError(exchange, 405, "Method not allowed");
                return;
            }
            
            try {
                List<String> buckets = new ArrayList<>();
                if (Files.exists(storageRoot)) {
                    Files.walk(storageRoot, 1)
                        .filter(Files::isDirectory)
                        .filter(path -> !path.equals(storageRoot))
                        .forEach(path -> buckets.add(path.getFileName().toString()));
                }
                
                // Simple JSON response
                StringBuilder json = new StringBuilder();
                json.append("{\"buckets\":[");
                for (int i = 0; i < buckets.size(); i++) {
                    if (i > 0) json.append(",");
                    json.append("\"").append(buckets.get(i)).append("\"");
                }
                json.append("]}");
                
                String response = json.toString();
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, response.length());
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(response.getBytes());
                }
                
                logger.debug("Listed {} buckets", buckets.size());
            } catch (Exception e) {
                logger.error("Error listing buckets", e);
                sendError(exchange, 500, "Internal server error");
            }
        }
    }
    
    private class BucketHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();
            
            String[] pathParts = path.split("/");
            if (pathParts.length < 3) {
                sendError(exchange, 400, "Invalid path");
                return;
            }
            
            String bucketName = pathParts[2];
            String objectName = pathParts.length > 3 ? String.join("/", Arrays.copyOfRange(pathParts, 3, pathParts.length)) : null;
            
            try {
                switch (method) {
                    case "PUT":
                        if (objectName == null) {
                            handleCreateBucket(exchange, bucketName);
                        } else {
                            handleUploadObject(exchange, bucketName, objectName);
                        }
                        break;
                    case "GET":
                        if (objectName == null) {
                            handleListObjects(exchange, bucketName);
                        } else {
                            handleDownloadObject(exchange, bucketName, objectName);
                        }
                        break;
                    case "DELETE":
                        if (objectName == null) {
                            handleDeleteBucket(exchange, bucketName);
                        } else {
                            handleDeleteObject(exchange, bucketName, objectName);
                        }
                        break;
                    default:
                        sendError(exchange, 405, "Method not allowed");
                }
            } catch (Exception e) {
                logger.error("Error handling request: {} {}", method, path, e);
                sendError(exchange, 500, "Internal server error");
            }
        }
        
        private void handleCreateBucket(HttpExchange exchange, String bucketName) throws IOException {
            Path bucketPath = storageRoot.resolve(bucketName);
            if (Files.exists(bucketPath)) {
                sendError(exchange, 409, "Bucket already exists");
                return;
            }
            
            Files.createDirectories(bucketPath);
            exchange.sendResponseHeaders(201, 0);
            exchange.getResponseBody().close();
            logger.debug("Created bucket: {}", bucketName);
        }
        
        private void handleUploadObject(HttpExchange exchange, String bucketName, String objectName) throws IOException {
            Path bucketPath = storageRoot.resolve(bucketName);
            if (!Files.exists(bucketPath)) {
                sendError(exchange, 404, "Bucket not found");
                return;
            }
            
            Path objectPath = bucketPath.resolve(objectName);
            Files.createDirectories(objectPath.getParent());
            
            try (InputStream is = exchange.getRequestBody();
                 OutputStream os = Files.newOutputStream(objectPath, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
                
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = is.read(buffer)) != -1) {
                    os.write(buffer, 0, bytesRead);
                }
                
                if (os instanceof FileOutputStream fos) {
                    fos.getFD().sync();
                }
            }
            
            exchange.sendResponseHeaders(201, 0);
            exchange.getResponseBody().close();
            logger.debug("Uploaded object: {}/{}", bucketName, objectName);
        }
        
        private void handleDownloadObject(HttpExchange exchange, String bucketName, String objectName) throws IOException {
            Path objectPath = storageRoot.resolve(bucketName).resolve(objectName);
            if (!Files.exists(objectPath)) {
                sendError(exchange, 404, "Object not found");
                return;
            }
            
            long fileSize = Files.size(objectPath);
            exchange.getResponseHeaders().set("Content-Type", "application/octet-stream");
            exchange.getResponseHeaders().set("Content-Length", String.valueOf(fileSize));
            exchange.sendResponseHeaders(200, fileSize);
            
            try (InputStream is = Files.newInputStream(objectPath);
                 OutputStream os = exchange.getResponseBody()) {
                
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = is.read(buffer)) != -1) {
                    os.write(buffer, 0, bytesRead);
                }
            }
            
            logger.debug("Downloaded object: {}/{}", bucketName, objectName);
        }
        
        private void handleListObjects(HttpExchange exchange, String bucketName) throws IOException {
            Path bucketPath = storageRoot.resolve(bucketName);
            if (!Files.exists(bucketPath)) {
                sendError(exchange, 404, "Bucket not found");
                return;
            }
            
            List<String> objects = new ArrayList<>();
            Files.walk(bucketPath)
                .filter(Files::isRegularFile)
                .forEach(path -> {
                    Path relativePath = bucketPath.relativize(path);
                    objects.add(relativePath.toString().replace('\\', '/'));
                });
            
            StringBuilder json = new StringBuilder();
            json.append("{\"objects\":[");
            for (int i = 0; i < objects.size(); i++) {
                if (i > 0) json.append(",");
                json.append("\"").append(objects.get(i)).append("\"");
            }
            json.append("]}");
            
            String response = json.toString();
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length());
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(response.getBytes());
            }
            
            logger.debug("Listed {} objects in bucket {}", objects.size(), bucketName);
        }
        
        private void handleDeleteObject(HttpExchange exchange, String bucketName, String objectName) throws IOException {
            Path objectPath = storageRoot.resolve(bucketName).resolve(objectName);
            if (!Files.exists(objectPath)) {
                sendError(exchange, 404, "Object not found");
                return;
            }
            
            Files.delete(objectPath);
            exchange.sendResponseHeaders(204, 0);
            exchange.getResponseBody().close();
            logger.debug("Deleted object: {}/{}", bucketName, objectName);
        }
        
        private void handleDeleteBucket(HttpExchange exchange, String bucketName) throws IOException {
            Path bucketPath = storageRoot.resolve(bucketName);
            if (!Files.exists(bucketPath)) {
                sendError(exchange, 404, "Bucket not found");
                return;
            }
            
            try (var stream = Files.walk(bucketPath)) {
                if (stream.filter(Files::isRegularFile).findAny().isPresent()) {
                    sendError(exchange, 409, "Bucket not empty");
                    return;
                }
            }
            
            Files.delete(bucketPath);
            exchange.sendResponseHeaders(204, 0);
            exchange.getResponseBody().close();
            logger.debug("Deleted bucket: {}", bucketName);
        }
    }
    
    private void sendError(HttpExchange exchange, int statusCode, String message) throws IOException {
        String response = "{\"error\":\"" + message + "\"}";
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(statusCode, response.length());
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response.getBytes());
        }
    }
}
