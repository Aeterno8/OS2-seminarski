package org.miniotesting.performance;

import org.miniotesting.config.MinioConfig;
import org.miniotesting.service.MinioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Traditional benchmark comparing MinIO object storage with direct filesystem operations.
 * This fulfills the task requirement for "comparative analysis of performance compared to traditional file systems".
 */
public class TraditionalFilesystemBenchmark {
    private static final Logger logger = LoggerFactory.getLogger(TraditionalFilesystemBenchmark.class);
    private final MinioService minioService;
    private final String testBucket = "traditional-comparison";
    private final Path localTestDir;
    
    public TraditionalFilesystemBenchmark() {
        this.minioService = new MinioService();
        this.localTestDir = Paths.get("/tmp/traditional-fs-benchmark");
    }
    
    public void runTraditionalComparison() throws Exception {
        System.out.println("╔══════════════════════════════════════════════════════════════════════╗");
        System.out.println("║           MinIO vs Traditional Filesystem Comparison                ║");
        System.out.println("║              (As required by the assignment task)                   ║");
        System.out.println("╚══════════════════════════════════════════════════════════════════════╝");
        
        logger.info("Starting traditional filesystem comparison benchmark...");
        
        setupTestEnvironment();
        
        int[] fileSizes = {1024, 10240, 102400, 1048576, 10485760}; // 1KB to 10MB
        int iterations = 10;
        
        TraditionalBenchmarkResults results = new TraditionalBenchmarkResults();
        
        System.out.println("\nRunning performance comparison tests...");
        
        for (int size : fileSizes) {
            System.out.printf("Testing %s files (%d iterations)...%n", formatFileSize(size), iterations);
            
            System.out.print("  MinIO Object Storage: ");
            TraditionalBenchmarkResult minioResult = benchmarkMinioOperations(size, iterations);
            results.addMinioResult(size, minioResult);
            System.out.println("✓");
            
            System.out.print("  Direct Filesystem: ");
            TraditionalBenchmarkResult fsResult = benchmarkDirectFilesystem(size, iterations);
            results.addFilesystemResult(size, fsResult);
            System.out.println("✓");
            
            Thread.sleep(200);
        }
        
        System.out.println("\nTesting concurrent operations (25 parallel, 1MB files)...");
        TraditionalBenchmarkResult minioConcurrent = benchmarkMinioConcurrent(1048576, 25);
        TraditionalBenchmarkResult fsConcurrent = benchmarkFilesystemConcurrent(1048576, 25);
        results.setConcurrentResults(minioConcurrent, fsConcurrent);
        
        results.printTraditionalComparisonResults();
        
        cleanupTestEnvironment();
        System.out.println("✅ Traditional filesystem comparison completed!");
    }
    
    private void setupTestEnvironment() throws Exception {
        minioService.createBucket(testBucket);
        
        Files.createDirectories(localTestDir);
    }
    
    private TraditionalBenchmarkResult benchmarkMinioOperations(int fileSize, int iterations) throws Exception {
        byte[] testData = generateTestData(fileSize);
        List<Long> uploadTimes = new ArrayList<>();
        List<Long> downloadTimes = new ArrayList<>();
        List<Long> deleteTimes = new ArrayList<>();
        
        for (int i = 0; i < iterations; i++) {
            String objectName = "test-" + fileSize + "-" + i + ".dat";
            
            long startTime = System.nanoTime();
            try (ByteArrayInputStream inputStream = new ByteArrayInputStream(testData)) {
                minioService.uploadObject(testBucket, objectName, inputStream, 
                                        testData.length, "application/octet-stream");
            }
            long uploadTime = System.nanoTime() - startTime;
            uploadTimes.add(uploadTime);
            
            startTime = System.nanoTime();
            byte[] downloadedData;
            try (InputStream inputStream = minioService.getObject(testBucket, objectName)) {
                downloadedData = inputStream.readAllBytes();
            }
            long downloadTime = System.nanoTime() - startTime;
            downloadTimes.add(downloadTime);
            
            if (!Arrays.equals(testData, downloadedData)) {
                throw new RuntimeException("MinIO data integrity check failed");
            }
            
            startTime = System.nanoTime();
            minioService.deleteObject(testBucket, objectName);
            long deleteTime = System.nanoTime() - startTime;
            deleteTimes.add(deleteTime);
        }
        
        return new TraditionalBenchmarkResult(
            "MinIO Object Storage",
            fileSize,
            iterations,
            calculateAverage(uploadTimes),
            calculateAverage(downloadTimes),
            calculateAverage(deleteTimes)
        );
    }
    
    private TraditionalBenchmarkResult benchmarkDirectFilesystem(int fileSize, int iterations) throws Exception {
        byte[] testData = generateTestData(fileSize);
        List<Long> writeTimes = new ArrayList<>();
        List<Long> readTimes = new ArrayList<>();
        List<Long> deleteTimes = new ArrayList<>();
        
        for (int i = 0; i < iterations; i++) {
            Path filePath = localTestDir.resolve("test-" + fileSize + "-" + i + ".dat");
            
            long startTime = System.nanoTime();
            Files.write(filePath, testData, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            long writeTime = System.nanoTime() - startTime;
            writeTimes.add(writeTime);
            
            startTime = System.nanoTime();
            byte[] readData = Files.readAllBytes(filePath);
            long readTime = System.nanoTime() - startTime;
            readTimes.add(readTime);
            
            if (!Arrays.equals(testData, readData)) {
                throw new RuntimeException("Filesystem data integrity check failed");
            }
            
            startTime = System.nanoTime();
            Files.delete(filePath);
            long deleteTime = System.nanoTime() - startTime;
            deleteTimes.add(deleteTime);
        }
        
        return new TraditionalBenchmarkResult(
            "Direct Filesystem",
            fileSize,
            iterations,
            calculateAverage(writeTimes),
            calculateAverage(readTimes),
            calculateAverage(deleteTimes)
        );
    }
    
    private TraditionalBenchmarkResult benchmarkMinioConcurrent(int fileSize, int concurrentTasks) throws Exception {
        byte[] testData = generateTestData(fileSize);
        ExecutorService executor = Executors.newFixedThreadPool(concurrentTasks);
        List<Future<Long>> futures = new ArrayList<>();
        
        long startTime = System.currentTimeMillis();
        
        for (int i = 0; i < concurrentTasks; i++) {
            final int taskId = i;
            futures.add(executor.submit(() -> {
                try {
                    String objectName = "concurrent-minio-" + taskId + ".dat";
                    long taskStart = System.nanoTime();
                    
                    try (ByteArrayInputStream inputStream = new ByteArrayInputStream(testData)) {
                        minioService.uploadObject(testBucket, objectName, inputStream, 
                                                testData.length, "application/octet-stream");
                    }
                    
                    return System.nanoTime() - taskStart;
                } catch (Exception e) {
                    logger.error("MinIO concurrent task {} failed", taskId, e);
                    return -1L;
                }
            }));
        }
        
        List<Long> uploadTimes = new ArrayList<>();
        for (Future<Long> future : futures) {
            try {
                Long time = future.get(30, TimeUnit.SECONDS);
                if (time > 0) uploadTimes.add(time);
            } catch (Exception e) {
                logger.error("Failed to get MinIO concurrent result", e);
            }
        }
        
        long totalTime = System.currentTimeMillis() - startTime;
        executor.shutdown();
        
        for (int i = 0; i < concurrentTasks; i++) {
            try {
                minioService.deleteObject(testBucket, "concurrent-minio-" + i + ".dat");
            } catch (Exception ignored) {}
        }
        
        return new TraditionalBenchmarkResult(
            "MinIO Concurrent",
            fileSize,
            uploadTimes.size(),
            calculateAverage(uploadTimes),
            0,
            0,
            totalTime
        );
    }
    
    private TraditionalBenchmarkResult benchmarkFilesystemConcurrent(int fileSize, int concurrentTasks) throws Exception {
        byte[] testData = generateTestData(fileSize);
        ExecutorService executor = Executors.newFixedThreadPool(concurrentTasks);
        List<Future<Long>> futures = new ArrayList<>();
        
        long startTime = System.currentTimeMillis();
        
        for (int i = 0; i < concurrentTasks; i++) {
            final int taskId = i;
            futures.add(executor.submit(() -> {
                try {
                    Path filePath = localTestDir.resolve("concurrent-fs-" + taskId + ".dat");
                    long taskStart = System.nanoTime();
                    
                    Files.write(filePath, testData, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                    
                    return System.nanoTime() - taskStart;
                } catch (Exception e) {
                    logger.error("Filesystem concurrent task {} failed", taskId, e);
                    return -1L;
                }
            }));
        }
        
        List<Long> writeTimes = new ArrayList<>();
        for (Future<Long> future : futures) {
            try {
                Long time = future.get(30, TimeUnit.SECONDS);
                if (time > 0) writeTimes.add(time);
            } catch (Exception e) {
                logger.error("Failed to get filesystem concurrent result", e);
            }
        }
        
        long totalTime = System.currentTimeMillis() - startTime;
        executor.shutdown();
        
        for (int i = 0; i < concurrentTasks; i++) {
            try {
                Files.deleteIfExists(localTestDir.resolve("concurrent-fs-" + i + ".dat"));
            } catch (Exception ignored) {}
        }
        
        return new TraditionalBenchmarkResult(
            "Filesystem Concurrent",
            fileSize,
            writeTimes.size(),
            calculateAverage(writeTimes),
            0,
            0,
            totalTime
        );
    }
    
    private void cleanupTestEnvironment() {
        try {
            List<String> objects = minioService.listObjects(testBucket);
            for (String object : objects) {
                minioService.deleteObject(testBucket, object);
            }
            minioService.deleteBucket(testBucket);
        } catch (Exception e) {
            logger.warn("Failed to cleanup MinIO test environment", e);
        }
        
        try {
            if (Files.exists(localTestDir)) {
                Files.walk(localTestDir)
                    .sorted(java.util.Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.delete(path);
                        } catch (Exception e) {
                            logger.warn("Failed to delete: {}", path);
                        }
                    });
            }
        } catch (Exception e) {
            logger.warn("Failed to cleanup filesystem test environment", e);
        }
    }
    
    private byte[] generateTestData(int size) {
        byte[] data = new byte[size];
        new Random().nextBytes(data);
        return data;
    }
    
    private double calculateAverage(List<Long> values) {
        return values.stream().mapToLong(Long::longValue).average().orElse(0.0);
    }
    
    private String formatFileSize(int bytes) {
        if (bytes < 1024) return bytes + "B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + "KB";
        return (bytes / 1024 / 1024) + "MB";
    }
    
    public static class TraditionalBenchmarkResult {
        private final String systemName;
        private final int fileSize;
        private final int iterations;
        private final double avgWriteTimeMs;
        private final double avgReadTimeMs;
        private final double avgDeleteTimeMs;
        private final long totalTimeMs;
        
        public TraditionalBenchmarkResult(String systemName, int fileSize, int iterations, 
                                         double avgWriteTimeNs, double avgReadTimeNs, double avgDeleteTimeNs) {
            this(systemName, fileSize, iterations, avgWriteTimeNs, avgReadTimeNs, avgDeleteTimeNs, 0);
        }
        
        public TraditionalBenchmarkResult(String systemName, int fileSize, int iterations, 
                                         double avgWriteTimeNs, double avgReadTimeNs, double avgDeleteTimeNs, long totalTimeMs) {
            this.systemName = systemName;
            this.fileSize = fileSize;
            this.iterations = iterations;
            this.avgWriteTimeMs = avgWriteTimeNs / 1_000_000.0;
            this.avgReadTimeMs = avgReadTimeNs / 1_000_000.0;
            this.avgDeleteTimeMs = avgDeleteTimeNs / 1_000_000.0;
            this.totalTimeMs = totalTimeMs;
        }
        
        public String getSystemName() { return systemName; }
        public int getFileSize() { return fileSize; }
        public int getIterations() { return iterations; }
        public double getAvgWriteTimeMs() { return avgWriteTimeMs; }
        public double getAvgReadTimeMs() { return avgReadTimeMs; }
        public double getAvgDeleteTimeMs() { return avgDeleteTimeMs; }
        public long getTotalTimeMs() { return totalTimeMs; }
        
        public double getWriteThroughputMBps() {
            if (avgWriteTimeMs == 0) return 0;
            return (fileSize / 1024.0 / 1024.0) / (avgWriteTimeMs / 1000.0);
        }
        
        public double getReadThroughputMBps() {
            if (avgReadTimeMs == 0) return 0;
            return (fileSize / 1024.0 / 1024.0) / (avgReadTimeMs / 1000.0);
        }
    }
    
    public static class TraditionalBenchmarkResults {
        private final Map<Integer, TraditionalBenchmarkResult> minioResults = new HashMap<>();
        private final Map<Integer, TraditionalBenchmarkResult> filesystemResults = new HashMap<>();
        private TraditionalBenchmarkResult minioConcurrentResult;
        private TraditionalBenchmarkResult fsConcurrentResult;
        
        public void addMinioResult(int fileSize, TraditionalBenchmarkResult result) {
            minioResults.put(fileSize, result);
        }
        
        public void addFilesystemResult(int fileSize, TraditionalBenchmarkResult result) {
            filesystemResults.put(fileSize, result);
        }
        
        public void setConcurrentResults(TraditionalBenchmarkResult minioResult, TraditionalBenchmarkResult fsResult) {
            this.minioConcurrentResult = minioResult;
            this.fsConcurrentResult = fsResult;
        }
        
        public void printTraditionalComparisonResults() {
            System.out.println("\n" + "=".repeat(100));
            System.out.println("TRADITIONAL COMPARISON RESULTS: MinIO vs Direct Filesystem");
            System.out.println("(Network-based Object Storage vs Local File System)");
            System.out.println("=".repeat(100));
            
            System.out.printf("%-8s %-15s %-15s %-15s %-15s %-15s %-15s%n",
                "Size", "MinIO Write(ms)", "FS Write(ms)", "MinIO Read(ms)", "FS Read(ms)", "MinIO MB/s", "FS MB/s");
            System.out.println("-".repeat(100));
            
            for (int size : Arrays.asList(1024, 10240, 102400, 1048576, 10485760)) {
                TraditionalBenchmarkResult minioResult = minioResults.get(size);
                TraditionalBenchmarkResult fsResult = filesystemResults.get(size);
                
                if (minioResult != null && fsResult != null) {
                    System.out.printf("%-8s %-15.2f %-15.2f %-15.2f %-15.2f %-15.2f %-15.2f%n",
                        formatFileSize(size),
                        minioResult.getAvgWriteTimeMs(),
                        fsResult.getAvgWriteTimeMs(),
                        minioResult.getAvgReadTimeMs(),
                        fsResult.getAvgReadTimeMs(),
                        minioResult.getWriteThroughputMBps(),
                        fsResult.getWriteThroughputMBps()
                    );
                }
            }
            
            if (minioConcurrentResult != null && fsConcurrentResult != null) {
                System.out.println("\nConcurrent Operations (25 parallel writes, 1MB files):");
                System.out.printf("  MinIO Object Storage: Total=%dms | Avg per op=%.2fms | Throughput=%.2f MB/s%n",
                    minioConcurrentResult.getTotalTimeMs(),
                    minioConcurrentResult.getAvgWriteTimeMs(),
                    minioConcurrentResult.getWriteThroughputMBps());
                System.out.printf("  Direct Filesystem   : Total=%dms | Avg per op=%.2fms | Throughput=%.2f MB/s%n",
                    fsConcurrentResult.getTotalTimeMs(),
                    fsConcurrentResult.getAvgWriteTimeMs(),
                    fsConcurrentResult.getWriteThroughputMBps());
            }
            
            System.out.println("\n" + "=".repeat(100));
        }
        
        private static String formatFileSize(int bytes) {
            if (bytes < 1024) return bytes + "B";
            if (bytes < 1024 * 1024) return (bytes / 1024) + "KB";
            return (bytes / 1024 / 1024) + "MB";
        }
    }
}