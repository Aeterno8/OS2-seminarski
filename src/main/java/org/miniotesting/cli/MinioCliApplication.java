package org.miniotesting.cli;

import org.miniotesting.config.MinioConfig;
import org.miniotesting.performance.TraditionalFilesystemBenchmark;
import org.miniotesting.performance.FairComparisonBenchmark;
import org.miniotesting.service.MinioService;
import org.miniotesting.service.PolicyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

public class MinioCliApplication {
    private static final Logger logger = LoggerFactory.getLogger(MinioCliApplication.class);
    private final MinioService minioService;
    private final PolicyService policyService;
    private final Scanner scanner;
    
    public MinioCliApplication() {
        this.minioService = new MinioService();
        this.policyService = new PolicyService();
        this.scanner = new Scanner(System.in);
    }
    
    public void run(String[] args) {
        printWelcome();
        
        if (args.length > 0) {
            handleCommandLineArgs(args);
        } else {
            runInteractiveMode();
        }
        
        scanner.close();
    }
    
    private void printWelcome() {
        System.out.println("╔════════════════════════════════════════════════════════════╗");
        System.out.println("║              MinIO Object Data Store Demo                  ║");
        System.out.println("║                                                            ║");
        System.out.println("║  A demonstration of MinIO object storage operations        ║");
        System.out.println("║  and performance comparison with traditional file systems  ║");
        System.out.println("╚════════════════════════════════════════════════════════════╝");
        System.out.println();
        System.out.println("MinIO Server: " + MinioConfig.ENDPOINT);
        System.out.println("Default Bucket: " + MinioConfig.DEFAULT_BUCKET);
        System.out.println();
    }
    
    private void handleCommandLineArgs(String[] args) {
        String command = args[0].toLowerCase();
        
        try {
            switch (command) {
                case "demo":
                    runBasicDemo();
                    break;
                case "traditional-comparison":
                    runTraditionalComparison();
                    break;
                case "fair-comparison":
                    runFairComparison();
                    break;
                case "policy-demo":
                    runPolicyDemo();
                    break;
                case "help":
                    printHelp();
                    break;
                default:
                    System.err.println("Unknown command: " + command);
                    printHelp();
            }
        } catch (Exception e) {
            System.err.println("Error executing command: " + e.getMessage());
            logger.error("Command execution error", e);
        }
    }
    
    private void runInteractiveMode() {
        boolean running = true;
        
        while (running) {
            printMenu();
            System.out.print("Enter your choice: ");
            
            String choice = scanner.nextLine().trim();
            
            try {
                switch (choice) {
                    case "1":
                        runBasicDemo();
                        break;
                    case "2":
                        runPolicyDemo();
                        break;
                    case "3":
                        runTraditionalComparison();
                        break;
                    case "4":
                        runFairComparison();
                        break;
                    case "5":
                        interactiveBucketOperations();
                        break;
                    case "6":
                        interactiveObjectOperations();
                        break;
                    case "0":
                        running = false;
                        System.out.println("Goodbye!");
                        break;
                    default:
                        System.out.println("Invalid choice. Please try again.");
                }
            } catch (Exception e) {
                System.err.println("Error: " + e.getMessage());
                logger.error("Interactive operation error", e);
            }
            
            if (running) {
                System.out.println("\nPress Enter to continue...");
                scanner.nextLine();
            }
        }
    }
    
    private void printMenu() {
        System.out.println("\n" + "=".repeat(50));
        System.out.println("MinIO Demo Application - Main Menu");
        System.out.println("=".repeat(50));
        System.out.println("1. Basic Operations Demo");
        System.out.println("2. Access Policies Demo");
        System.out.println("3. Traditional Filesystem Comparison");
        System.out.println("4. Fair HTTP Comparison");
        System.out.println("5. Interactive Bucket Operations");
        System.out.println("6. Interactive Object Operations");
        System.out.println("0. Exit");
        System.out.println("=".repeat(50));
    }
    
    private void runBasicDemo() throws Exception {
        System.out.println("\n🚀 Running Basic MinIO Operations Demo...");
        
        String demoBucket = "demo-bucket";
        
        // Create bucket
        System.out.println("\n1. Creating bucket: " + demoBucket);
        minioService.createBucket(demoBucket);
        
        // List buckets
        System.out.println("\n2. Listing all buckets:");
        List<String> buckets = minioService.listBuckets();
        buckets.forEach(bucket -> System.out.println("   - " + bucket));
        
        // Upload text object
        System.out.println("\n3. Uploading text object...");
        String textContent = "Hello, MinIO! This is a demonstration of object storage.\\n" +
                           "Timestamp: " + System.currentTimeMillis();
        minioService.uploadTextObject(demoBucket, "demo.txt", textContent);
        
        // Upload binary data
        System.out.println("\n4. Uploading binary object...");
        byte[] binaryData = new byte[1024];
        Arrays.fill(binaryData, (byte) 42);
        try (ByteArrayInputStream inputStream = new ByteArrayInputStream(binaryData)) {
            minioService.uploadObject(demoBucket, "binary-data.bin", inputStream, 
                                    binaryData.length, "application/octet-stream");
        }
        
        // List objects
        System.out.println("\n5. Listing objects in bucket:");
        List<String> objects = minioService.listObjects(demoBucket);
        objects.forEach(object -> System.out.println("   - " + object));
        
        // Get object info
        System.out.println("\n6. Getting object information:");
        for (String object : objects) {
            MinioService.ObjectStat stat = minioService.getObjectInfo(demoBucket, object);
            System.out.println("   " + stat);
        }
        
        // Download and display text content
        System.out.println("\n7. Reading text object content:");
        String downloadedContent = minioService.getTextObject(demoBucket, "demo.txt");
        System.out.println("   Content: " + downloadedContent.replace("\\n", " "));
        
        // Cleanup
        System.out.println("\n8. Cleaning up demo objects...");
        for (String object : objects) {
            minioService.deleteObject(demoBucket, object);
            System.out.println("   Deleted: " + object);
        }
        
        minioService.deleteBucket(demoBucket);
        System.out.println("   Deleted bucket: " + demoBucket);
        
        System.out.println("\n✅ Basic demo completed successfully!");
    }
    
    private void runPolicyDemo() throws Exception {
        System.out.println("\n🔒 Running Access Policies Demo...");
        
        String policyBucket = "policy-demo-bucket";
        
        // Create bucket
        System.out.println("\n1. Creating bucket: " + policyBucket);
        minioService.createBucket(policyBucket);
        
        // Upload test object
        minioService.uploadTextObject(policyBucket, "policy-test.txt", "This is a policy test file.");
        
        // Demonstrate different policies
        PolicyService.BucketPolicyType[] policies = {
            PolicyService.BucketPolicyType.READ_ONLY,
            PolicyService.BucketPolicyType.WRITE_ONLY,
            PolicyService.BucketPolicyType.READ_WRITE,
            PolicyService.BucketPolicyType.PRIVATE
        };
        
        for (PolicyService.BucketPolicyType policy : policies) {
            System.out.println("\n2. Setting " + policy + " policy...");
            policyService.setBucketPolicy(policyBucket, policy);
            
            System.out.println("   Policy JSON:");
            String policyJson = policyService.getBucketPolicy(policyBucket);
            // Pretty print the policy (simplified)
            System.out.println("   " + policyJson.replace("\\n", "").replace("  ", " "));
        }
        
        // Cleanup
        System.out.println("\n3. Cleaning up policy demo...");
        minioService.deleteObject(policyBucket, "policy-test.txt");
        minioService.deleteBucket(policyBucket);
        
        System.out.println("✅ Policy demo completed successfully!");
    }
    
    private void runTraditionalComparison() throws Exception {
        System.out.println("\n📊 Running Traditional Filesystem Comparison...");
        System.out.println("This compares MinIO object storage with direct filesystem operations.");
        System.out.println("This may take a few minutes...");

        TraditionalFilesystemBenchmark benchmark = new TraditionalFilesystemBenchmark();
        benchmark.runTraditionalComparison();

        System.out.println("✅ Traditional comparison completed!");
    }

    private void runFairComparison() throws Exception {
        System.out.println("\n🏁 Running Fair HTTP Comparison...");
        System.out.println("This compares MinIO with HTTP Filesystem service for fair results.");
        System.out.println("Make sure both services are running (docker-compose up -d)");
        System.out.println("This may take several minutes...");

        FairComparisonBenchmark benchmark = new FairComparisonBenchmark();
        benchmark.runFairComparison();

        System.out.println("✅ Fair comparison completed!");
    }
    
    private void interactiveBucketOperations() throws Exception {
        System.out.println("\n🪣 Interactive Bucket Operations");
        
        while (true) {
            System.out.println("\nBucket Operations:");
            System.out.println("1. List buckets");
            System.out.println("2. Create bucket");
            System.out.println("3. Delete bucket");
            System.out.println("0. Back to main menu");
            System.out.print("Choice: ");
            
            String choice = scanner.nextLine().trim();
            
            switch (choice) {
                case "1":
                    List<String> buckets = minioService.listBuckets();
                    System.out.println("Buckets:");
                    buckets.forEach(bucket -> System.out.println("  - " + bucket));
                    break;
                    
                case "2":
                    System.out.print("Enter bucket name: ");
                    String newBucket = scanner.nextLine().trim();
                    if (!newBucket.isEmpty()) {
                        minioService.createBucket(newBucket);
                        System.out.println("Bucket '" + newBucket + "' created successfully.");
                    }
                    break;
                    
                case "3":
                    System.out.print("Enter bucket name to delete: ");
                    String deleteBucket = scanner.nextLine().trim();
                    if (!deleteBucket.isEmpty()) {
                        minioService.deleteBucket(deleteBucket);
                        System.out.println("Bucket '" + deleteBucket + "' deleted successfully.");
                    }
                    break;
                    
                case "0":
                    return;
                    
                default:
                    System.out.println("Invalid choice.");
            }
        }
    }
    
    private void interactiveObjectOperations() throws Exception {
        System.out.print("Enter bucket name: ");
        String bucketName = scanner.nextLine().trim();
        
        if (bucketName.isEmpty()) {
            bucketName = MinioConfig.DEFAULT_BUCKET;
            System.out.println("Using default bucket: " + bucketName);
        }
        
        // Ensure bucket exists
        minioService.createBucket(bucketName);
        
        System.out.println("\n📄 Interactive Object Operations for bucket: " + bucketName);
        
        while (true) {
            System.out.println("\nObject Operations:");
            System.out.println("1. List objects");
            System.out.println("2. Upload text object");
            System.out.println("3. Upload file");
            System.out.println("4. Download object");
            System.out.println("5. Get object info");
            System.out.println("6. Delete object");
            System.out.println("0. Back to main menu");
            System.out.print("Choice: ");
            
            String choice = scanner.nextLine().trim();
            
            switch (choice) {
                case "1":
                    List<String> objects = minioService.listObjects(bucketName);
                    System.out.println("Objects in " + bucketName + ":");
                    objects.forEach(object -> System.out.println("  - " + object));
                    break;
                    
                case "2":
                    System.out.print("Enter object name: ");
                    String objectName = scanner.nextLine().trim();
                    System.out.print("Enter text content: ");
                    String content = scanner.nextLine();
                    if (!objectName.isEmpty()) {
                        minioService.uploadTextObject(bucketName, objectName, content);
                        System.out.println("Text object '" + objectName + "' uploaded successfully.");
                    }
                    break;
                    
                case "3":
                    System.out.print("Enter file path: ");
                    String filePath = scanner.nextLine().trim();
                    System.out.print("Enter object name (or press Enter for filename): ");
                    String objName = scanner.nextLine().trim();
                    
                    if (!filePath.isEmpty()) {
                        Path path = Paths.get(filePath);
                        if (Files.exists(path)) {
                            String finalObjName = objName.isEmpty() ? path.getFileName().toString() : objName;
                            minioService.uploadObject(bucketName, finalObjName, path);
                            System.out.println("File uploaded as '" + finalObjName + "'");
                        } else {
                            System.out.println("File not found: " + filePath);
                        }
                    }
                    break;
                    
                case "4":
                    System.out.print("Enter object name: ");
                    String downloadObject = scanner.nextLine().trim();
                    System.out.print("Enter download path: ");
                    String downloadPath = scanner.nextLine().trim();
                    
                    if (!downloadObject.isEmpty() && !downloadPath.isEmpty()) {
                        minioService.downloadObject(bucketName, downloadObject, downloadPath);
                        System.out.println("Object downloaded to: " + downloadPath);
                    }
                    break;
                    
                case "5":
                    System.out.print("Enter object name: ");
                    String infoObject = scanner.nextLine().trim();
                    if (!infoObject.isEmpty()) {
                        MinioService.ObjectStat stat = minioService.getObjectInfo(bucketName, infoObject);
                        System.out.println("Object Info: " + stat);
                    }
                    break;
                    
                case "6":
                    System.out.print("Enter object name to delete: ");
                    String deleteObject = scanner.nextLine().trim();
                    if (!deleteObject.isEmpty()) {
                        minioService.deleteObject(bucketName, deleteObject);
                        System.out.println("Object '" + deleteObject + "' deleted successfully.");
                    }
                    break;
                    
                case "0":
                    return;
                    
                default:
                    System.out.println("Invalid choice.");
            }
        }
    }
    
    private void printHelp() {
        System.out.println("MinIO Demo Application - Command Line Usage:");
        System.out.println();
        System.out.println("java -jar miniOTest.jar [command]");
        System.out.println();
        System.out.println("Commands:");
        System.out.println("  demo                   - Run basic operations demonstration");
        System.out.println("  policy-demo            - Run access policies demonstration");
        System.out.println("  traditional-comparison - Run MinIO vs filesystem comparison (task requirement)");
        System.out.println("  fair-comparison        - Run fair HTTP comparison (requires both services)");
        System.out.println("  help                   - Show this help message");
        System.out.println();
        System.out.println("If no command is provided, interactive mode will start.");
        System.out.println();
        System.out.println("Prerequisites:");
        System.out.println("  - MinIO server running on " + MinioConfig.ENDPOINT);
        System.out.println("  - Access credentials configured");
        System.out.println("  - Run 'docker-compose up -d' to start MinIO server");
    }
}
