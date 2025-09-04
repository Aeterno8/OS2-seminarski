package org.miniotesting.performance;

import org.miniotesting.config.MinioConfig;
import org.miniotesting.filesystem.FileSystemHttpClient;
import org.miniotesting.service.MinioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.*;

/**
 * Fair comparison benchmark that tests both MinIO and Filesystem HTTP services
 * using identical HTTP-based client operations.
 */
public class FairComparisonBenchmark {
    private static final Logger logger = LoggerFactory.getLogger(FairComparisonBenchmark.class);
    private final MinioService minioService;
    private final FileSystemHttpClient fileSystemClient;
    private final String minioTestBucket = "fair-comparison-minio";
    private final String fsTestBucket = "fair-comparison-fs";
    
    public FairComparisonBenchmark() {
        this.minioService = new MinioService();
        this.fileSystemClient = new FileSystemHttpClient("http://localhost:9002");
    }
    
    public void runFairComparison() throws Exception {
        System.out.println("╔══════════════════════════════════════════════════════════════════════╗");
        System.out.println("║                 FAIR MinIO vs Filesystem HTTP Comparison            ║");
        System.out.println("║                    (Both using HTTP REST APIs)                      ║");
        System.out.println("╚══════════════════════════════════════════════════════════════════════╝");
        
        logger.info("Starting fair comparison benchmark...");
        
        System.out.println("Setting up test environment...");
        setupTestEnvironment();
        
        int[] fileSizes = {1024, 10240, 102400, 1048576, 5242880}; // 1KB to 5MB
        int iterations = 10;
        
        FairComparisonResults results = new FairComparisonResults();
        
        System.out.println("Measuring network latency baseline...");
        NetworkLatencyResult minioLatency = measureMinioLatency();
        NetworkLatencyResult fsLatency = measureFileSystemLatency();
        results.setLatencyResults(minioLatency, fsLatency);
        
        for (int size : fileSizes) {
            System.out.printf("Testing %s files (%d iterations)...%n", formatFileSize(size), iterations);
            
            System.out.print("  MinIO HTTP: ");
            FairBenchmarkResult minioResult = benchmarkMinioHttp(size, iterations);
            results.addMinioResult(size, minioResult);
            System.out.println("✓");
            
            System.out.print("  FileSystem HTTP: ");
            FairBenchmarkResult fsResult = benchmarkFileSystemHttp(size, iterations);
            results.addFileSystemResult(size, fsResult);
            System.out.println("✓");
            
            Thread.sleep(500);
        }
        
        System.out.println("Testing concurrent operations (20 parallel, 1MB files)...");
        FairBenchmarkResult minioConcurrent = benchmarkMinioConcurrent(1048576, 20);
        FairBenchmarkResult fsConcurrent = benchmarkFileSystemConcurrent(1048576, 20);
        results.setConcurrentResults(minioConcurrent, fsConcurrent);
        
        results.printFairComparisonResults();
        
        cleanupTestEnvironment();
        System.out.println("✅ Fair comparison benchmark completed!");
    }
    
    private void setupTestEnvironment() throws Exception {
        minioService.createBucket(minioTestBucket);
        
        fileSystemClient.createBucket(fsTestBucket);
    }
    
    private NetworkLatencyResult measureMinioLatency() {
        List<Long> latencies = new ArrayList<>();
        int attempts = 15;
        
        try {
            for (int i = 0; i < attempts; i++) {
                long startTime = System.nanoTime();
                minioService.listBuckets();
                long latency = System.nanoTime() - startTime;
                latencies.add(latency);
                Thread.sleep(100);
            }
        } catch (Exception e) {
            logger.warn("MinIO latency measurement failed", e);
        }
        
        return new NetworkLatencyResult("MinIO", latencies);
    }
    
    private NetworkLatencyResult measureFileSystemLatency() {
        List<Long> latencies = new ArrayList<>();
        int attempts = 15;
        
        try {
            for (int i = 0; i < attempts; i++) {
                long startTime = System.nanoTime();
                fileSystemClient.listBuckets();
                long latency = System.nanoTime() - startTime;
                latencies.add(latency);
                Thread.sleep(100);
            }
        } catch (Exception e) {
            logger.warn("Filesystem latency measurement failed", e);
        }
        
        return new NetworkLatencyResult("FileSystem HTTP", latencies);
    }
    
    private FairBenchmarkResult benchmarkMinioHttp(int fileSize, int iterations) throws Exception {
        byte[] testData = generateTestData(fileSize);
        List<Long> uploadTimes = new ArrayList<>();
        List<Long> downloadTimes = new ArrayList<>();
        List<Long> deleteTimes = new ArrayList<>();
        
        for (int i = 0; i < iterations; i++) {
            String objectName = "test-" + fileSize + "-" + i + ".dat";
            
            long startTime = System.nanoTime();
            try (ByteArrayInputStream inputStream = new ByteArrayInputStream(testData)) {
                minioService.uploadObject(minioTestBucket, objectName, inputStream, 
                                        testData.length, "application/octet-stream");
            }
            long uploadTime = System.nanoTime() - startTime;
            uploadTimes.add(uploadTime);
            
            startTime = System.nanoTime();
            byte[] downloadedData;
            try (InputStream inputStream = minioService.getObject(minioTestBucket, objectName)) {
                downloadedData = inputStream.readAllBytes();
            }
            long downloadTime = System.nanoTime() - startTime;
            downloadTimes.add(downloadTime);
            
            if (!Arrays.equals(testData, downloadedData)) {
                throw new RuntimeException("MinIO data integrity check failed");
            }
            
            startTime = System.nanoTime();
            minioService.deleteObject(minioTestBucket, objectName);
            long deleteTime = System.nanoTime() - startTime;
            deleteTimes.add(deleteTime);
        }
        
        return new FairBenchmarkResult(
            "MinIO HTTP",
            fileSize,
            iterations,
            calculateAverage(uploadTimes),
            calculateAverage(downloadTimes),
            calculateAverage(deleteTimes)
        );
    }
    
    private FairBenchmarkResult benchmarkFileSystemHttp(int fileSize, int iterations) throws Exception {
        byte[] testData = generateTestData(fileSize);
        List<Long> uploadTimes = new ArrayList<>();
        List<Long> downloadTimes = new ArrayList<>();
        List<Long> deleteTimes = new ArrayList<>();
        
        for (int i = 0; i < iterations; i++) {
            String objectName = "test-" + fileSize + "-" + i + ".dat";
            
            long startTime = System.nanoTime();
            fileSystemClient.uploadObject(fsTestBucket, objectName, testData);
            long uploadTime = System.nanoTime() - startTime;
            uploadTimes.add(uploadTime);
            
            startTime = System.nanoTime();
            byte[] downloadedData = fileSystemClient.downloadObject(fsTestBucket, objectName);
            long downloadTime = System.nanoTime() - startTime;
            downloadTimes.add(downloadTime);
            
            if (!Arrays.equals(testData, downloadedData)) {
                throw new RuntimeException("Filesystem HTTP data integrity check failed");
            }
            
            // Delete test
            startTime = System.nanoTime();
            fileSystemClient.deleteObject(fsTestBucket, objectName);
            long deleteTime = System.nanoTime() - startTime;
            deleteTimes.add(deleteTime);
        }
        
        return new FairBenchmarkResult(
            "FileSystem HTTP",
            fileSize,
            iterations,
            calculateAverage(uploadTimes),
            calculateAverage(downloadTimes),
            calculateAverage(deleteTimes)
        );
    }
    
    private FairBenchmarkResult benchmarkMinioConcurrent(int fileSize, int concurrentTasks) throws Exception {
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
                        minioService.uploadObject(minioTestBucket, objectName, inputStream, 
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
                minioService.deleteObject(minioTestBucket, "concurrent-minio-" + i + ".dat");
            } catch (Exception ignored) {}
        }
        
        return new FairBenchmarkResult(
            "MinIO Concurrent",
            fileSize,
            uploadTimes.size(),
            calculateAverage(uploadTimes),
            0,
            0,
            totalTime
        );
    }
    
    private FairBenchmarkResult benchmarkFileSystemConcurrent(int fileSize, int concurrentTasks) throws Exception {
        byte[] testData = generateTestData(fileSize);
        ExecutorService executor = Executors.newFixedThreadPool(concurrentTasks);
        List<Future<Long>> futures = new ArrayList<>();
        
        long startTime = System.currentTimeMillis();
        
        for (int i = 0; i < concurrentTasks; i++) {
            final int taskId = i;
            futures.add(executor.submit(() -> {
                try {
                    String objectName = "concurrent-fs-" + taskId + ".dat";
                    long taskStart = System.nanoTime();
                    
                    fileSystemClient.uploadObject(fsTestBucket, objectName, testData);
                    
                    return System.nanoTime() - taskStart;
                } catch (Exception e) {
                    logger.error("Filesystem concurrent task {} failed", taskId, e);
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
                logger.error("Failed to get filesystem concurrent result", e);
            }
        }
        
        long totalTime = System.currentTimeMillis() - startTime;
        executor.shutdown();
        
        for (int i = 0; i < concurrentTasks; i++) {
            try {
                fileSystemClient.deleteObject(fsTestBucket, "concurrent-fs-" + i + ".dat");
            } catch (Exception ignored) {}
        }
        
        return new FairBenchmarkResult(
            "FileSystem Concurrent",
            fileSize,
            uploadTimes.size(),
            calculateAverage(uploadTimes),
            0,
            0,
            totalTime
        );
    }
    
    private void cleanupTestEnvironment() {
        try {
            List<String> minioObjects = minioService.listObjects(minioTestBucket);
            for (String object : minioObjects) {
                minioService.deleteObject(minioTestBucket, object);
            }
            minioService.deleteBucket(minioTestBucket);
        } catch (Exception e) {
            logger.warn("Failed to cleanup MinIO test environment", e);
        }
        
        try {
            List<String> fsObjects = fileSystemClient.listObjects(fsTestBucket);
            for (String object : fsObjects) {
                fileSystemClient.deleteObject(fsTestBucket, object);
            }
            fileSystemClient.deleteBucket(fsTestBucket);
        } catch (Exception e) {
            logger.warn("Failed to cleanup Filesystem HTTP test environment", e);
        }
    }
    
    private byte[] generateTestData(int size) {
        byte[] data = new byte[size];
        for (int i = 0; i < size; i++) {
            data[i] = (byte) (i % 256);
        }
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
    
    // Result classes
    public static class NetworkLatencyResult {
        private final String serviceName;
        private final double avgLatencyMs;
        private final double minLatencyMs;
        private final double maxLatencyMs;
        private final int measurements;
        
        public NetworkLatencyResult(String serviceName, List<Long> latenciesNs) {
            this.serviceName = serviceName;
            this.measurements = latenciesNs.size();
            this.avgLatencyMs = latenciesNs.stream().mapToLong(Long::longValue).average().orElse(0.0) / 1_000_000.0;
            this.minLatencyMs = latenciesNs.stream().mapToLong(Long::longValue).min().orElse(0) / 1_000_000.0;
            this.maxLatencyMs = latenciesNs.stream().mapToLong(Long::longValue).max().orElse(0) / 1_000_000.0;
        }
        
        public String getServiceName() { return serviceName; }
        public double getAvgLatencyMs() { return avgLatencyMs; }
        public double getMinLatencyMs() { return minLatencyMs; }
        public double getMaxLatencyMs() { return maxLatencyMs; }
        public int getMeasurements() { return measurements; }
    }
    
    public static class FairBenchmarkResult {
        private final String serviceName;
        private final int fileSize;
        private final int iterations;
        private final double avgUploadTimeMs;
        private final double avgDownloadTimeMs;
        private final double avgDeleteTimeMs;
        private final long totalTimeMs;
        
        public FairBenchmarkResult(String serviceName, int fileSize, int iterations, 
                                 double avgUploadTimeNs, double avgDownloadTimeNs, double avgDeleteTimeNs) {
            this(serviceName, fileSize, iterations, avgUploadTimeNs, avgDownloadTimeNs, avgDeleteTimeNs, 0);
        }
        
        public FairBenchmarkResult(String serviceName, int fileSize, int iterations, 
                                 double avgUploadTimeNs, double avgDownloadTimeNs, double avgDeleteTimeNs, long totalTimeMs) {
            this.serviceName = serviceName;
            this.fileSize = fileSize;
            this.iterations = iterations;
            this.avgUploadTimeMs = avgUploadTimeNs / 1_000_000.0;
            this.avgDownloadTimeMs = avgDownloadTimeNs / 1_000_000.0;
            this.avgDeleteTimeMs = avgDeleteTimeNs / 1_000_000.0;
            this.totalTimeMs = totalTimeMs;
        }
        
        public String getServiceName() { return serviceName; }
        public int getFileSize() { return fileSize; }
        public int getIterations() { return iterations; }
        public double getAvgUploadTimeMs() { return avgUploadTimeMs; }
        public double getAvgDownloadTimeMs() { return avgDownloadTimeMs; }
        public double getAvgDeleteTimeMs() { return avgDeleteTimeMs; }
        public long getTotalTimeMs() { return totalTimeMs; }
        
        public double getUploadThroughputMBps() {
            if (avgUploadTimeMs == 0) return 0;
            return (fileSize / 1024.0 / 1024.0) / (avgUploadTimeMs / 1000.0);
        }
        
        public double getDownloadThroughputMBps() {
            if (avgDownloadTimeMs == 0) return 0;
            return (fileSize / 1024.0 / 1024.0) / (avgDownloadTimeMs / 1000.0);
        }
    }
    
    public static class FairComparisonResults {
        private final Map<Integer, FairBenchmarkResult> minioResults = new HashMap<>();
        private final Map<Integer, FairBenchmarkResult> fileSystemResults = new HashMap<>();
        private FairBenchmarkResult minioConcurrentResult;
        private FairBenchmarkResult fsConcurrentResult;
        private NetworkLatencyResult minioLatencyResult;
        private NetworkLatencyResult fsLatencyResult;
        
        public void addMinioResult(int fileSize, FairBenchmarkResult result) {
            minioResults.put(fileSize, result);
        }
        
        public void addFileSystemResult(int fileSize, FairBenchmarkResult result) {
            fileSystemResults.put(fileSize, result);
        }
        
        public void setConcurrentResults(FairBenchmarkResult minioResult, FairBenchmarkResult fsResult) {
            this.minioConcurrentResult = minioResult;
            this.fsConcurrentResult = fsResult;
        }
        
        public void setLatencyResults(NetworkLatencyResult minioLatency, NetworkLatencyResult fsLatency) {
            this.minioLatencyResult = minioLatency;
            this.fsLatencyResult = fsLatency;
        }
        
        public void printFairComparisonResults() {
            System.out.println("\n" + "=".repeat(100));
            System.out.println("FAIR COMPARISON RESULTS: MinIO HTTP vs Filesystem HTTP");
            System.out.println("=".repeat(100));
            
            if (minioLatencyResult != null && fsLatencyResult != null) {
                System.out.println("\nNetwork Latency Comparison:");
                System.out.printf("  %-20s: Avg=%.2fms | Min=%.2fms | Max=%.2fms%n",
                    minioLatencyResult.getServiceName(),
                    minioLatencyResult.getAvgLatencyMs(),
                    minioLatencyResult.getMinLatencyMs(),
                    minioLatencyResult.getMaxLatencyMs());
                System.out.printf("  %-20s: Avg=%.2fms | Min=%.2fms | Max=%.2fms%n",
                    fsLatencyResult.getServiceName(),
                    fsLatencyResult.getAvgLatencyMs(),
                    fsLatencyResult.getMinLatencyMs(),
                    fsLatencyResult.getMaxLatencyMs());
                System.out.println();
            }
            
            System.out.printf("%-8s %-12s %-12s %-12s %-12s %-12s %-12s%n",
                "Size", "MinIO Up(ms)", "FS Up(ms)", "MinIO Dn(ms)", "FS Dn(ms)", "MinIO MB/s", "FS MB/s");
            System.out.println("-".repeat(100));
            
            for (int size : Arrays.asList(1024, 10240, 102400, 1048576, 5242880)) {
                FairBenchmarkResult minioResult = minioResults.get(size);
                FairBenchmarkResult fsResult = fileSystemResults.get(size);
                
                if (minioResult != null && fsResult != null) {
                    System.out.printf("%-8s %-12.2f %-12.2f %-12.2f %-12.2f %-12.2f %-12.2f%n",
                        formatFileSize(size),
                        minioResult.getAvgUploadTimeMs(),
                        fsResult.getAvgUploadTimeMs(),
                        minioResult.getAvgDownloadTimeMs(),
                        fsResult.getAvgDownloadTimeMs(),
                        minioResult.getUploadThroughputMBps(),
                        fsResult.getUploadThroughputMBps()
                    );
                }
            }
            
            if (minioConcurrentResult != null && fsConcurrentResult != null) {
                System.out.println("\nConcurrent Operations (20 parallel uploads, 1MB files):");
                System.out.printf("  MinIO HTTP      : Total=%dms | Avg per op=%.2fms | Throughput=%.2f MB/s%n",
                    minioConcurrentResult.getTotalTimeMs(),
                    minioConcurrentResult.getAvgUploadTimeMs(),
                    minioConcurrentResult.getUploadThroughputMBps());
                System.out.printf("  FileSystem HTTP : Total=%dms | Avg per op=%.2fms | Throughput=%.2f MB/s%n",
                    fsConcurrentResult.getTotalTimeMs(),
                    fsConcurrentResult.getAvgUploadTimeMs(),
                    fsConcurrentResult.getUploadThroughputMBps());
            }

            System.out.println("=".repeat(100));
        }
        
        private static String formatFileSize(int bytes) {
            if (bytes < 1024) return bytes + "B";
            if (bytes < 1024 * 1024) return (bytes / 1024) + "KB";
            return (bytes / 1024 / 1024) + "MB";
        }
    }
}