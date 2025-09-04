# MinIO Object Data Store Implementation

This project demonstrates the implementation of a simple object data store using MinIO - a high-performance, S3-compatible open source object store. It includes comprehensive demonstrations of basic operations, access policy configuration, and performance analysis compared to traditional file systems.

## 🎯 Project Overview

MinIO is an open-source, S3-compatible object storage server that offers high-performance storage for cloud-native applications. This project showcases:

- **Basic Object Store Operations**: Complete CRUD functionality for buckets and objects
- **Access Policy Management**: Demonstration of different security policies
- **Performance Benchmarking**: Comparative analysis with traditional file systems
- **Production-Ready Code**: Comprehensive error handling, logging, and testing

## 📋 Prerequisites

- **Java 21** or higher
- **Maven 3.6+**
- **Docker and Docker Compose**
- **8GB RAM** (recommended for performance testing)

## 🚀 Quick Start

### 1. Start MinIO Server
```bash
# Start MinIO server in the background
docker-compose up -d

# Verify services are running
docker-compose ps
```

### 2. Access MinIO Console
- **Web Console**: http://localhost:9001
- **API Endpoint**: http://localhost:9000
- **Username**: `minioadmin`
- **Password**: `minioadmin123`

### 3. Build and Run the Application
```bash
# Compile the project
mvn compile

# Run interactive demo
mvn exec:java

# Run specific demonstrations
mvn exec:java -Dexec.args="demo"
mvn exec:java -Dexec.args="traditional-comparison"
mvn exec:java -Dexec.args="fair-comparison"
mvn exec:java -Dexec.args="policy-demo"
```

### 4. Run Tests
```bash
# Run all tests
mvn test

# Run specific test class
mvn test -Dtest=MinioServiceTest
mvn test -Dtest=PolicyServiceTest
```

## 🏗️ Project Architecture

```
src/
├── main/java/org/miniotesting/
│   ├── Main.java                    # Application entry point
│   ├── cli/
│   │   └── MinioCliApplication.java # Command-line interface
│   ├── client/
│   │   └── MinioClientManager.java  # MinIO client connection management
│   ├── config/
│   │   └── MinioConfig.java         # Configuration constants
│   ├── performance/
│   │   └── PerformanceBenchmark.java # Performance testing utilities
│   └── service/
│       ├── MinioService.java        # Core MinIO operations
│       └── PolicyService.java       # Access policy management
└── test/java/org/miniotesting/
    ├── MinioServiceTest.java        # Service layer tests
    └── PolicyServiceTest.java       # Policy management tests
```

## 🔧 Core Features

### Object Storage Operations

- **Bucket Management**: Create, list, and delete buckets
- **Object Upload**: Support for files, streams, and text content
- **Object Download**: Retrieve objects as files or streams
- **Object Metadata**: Get detailed information about stored objects
- **Object Listing**: List objects with optional prefix filtering

### Access Policy Management

Four policy types supported:
- **READ_ONLY**: Public read access to objects
- **WRITE_ONLY**: Upload-only access with listing permissions
- **READ_WRITE**: Full public access (read, write, delete)
- **PRIVATE**: No public access (authenticated users only)

### Fair Comparison Features
- **Identical Network Protocol**: Both use HTTP REST APIs
- **Same Client Logic**: Identical request/response patterns
- **Real Network Overhead**: Both services include network latency
- **Disk Synchronization**: FileSystem service includes fsync operations
- **Data Integrity Checks**: Both verify data consistency

This comparison reveals the true performance characteristics by eliminating unfair advantages.

## 🛡️ Security Features

### Access Policies
- JSON-based policy configuration
- Granular permission control
- Bucket-level and object-level restrictions
- Support for temporary access URLs

## 🧪 Testing

### Test Coverage
- **Unit Tests**: Core functionality testing
- **Integration Tests**: End-to-end workflow testing
- **Performance Tests**: Benchmark validation
- **Error Handling Tests**: Exception scenarios

### Running Tests
```bash
# All tests with coverage
mvn test

# Performance benchmarks (longer running)
mvn exec:java -Dexec.args="benchmark"

# Integration tests against live MinIO instance
mvn test -Dtest="*Test" -DskipUnitTests=false
```

## Command Line Interface

### Interactive Mode
Run without arguments for interactive menu:
```bash
mvn exec:java
```

### Command Line Arguments
```bash
# Basic operations demonstration
mvn exec:java -Dexec.args="demo"

# Access policies demonstration
mvn exec:java -Dexec.args="policy-demo"

# Traditional comparison (MinIO vs Filesystem - task requirement)
mvn exec:java -Dexec.args="traditional-comparison"

# Fair HTTP comparison (MinIO HTTP vs Filesystem HTTP)
mvn exec:java -Dexec.args="fair-comparison"

# Help and usage information
mvn exec:java -Dexec.args="help"
```

## 🔧 Configuration

### MinIO Server Configuration
Edit `docker-compose.yml` to customize:
- **Ports**: Default 9000 (API) and 9001 (Console)
- **Credentials**: MINIO_ROOT_USER and MINIO_ROOT_PASSWORD
- **Storage**: Volume mounting and persistence

### Application Configuration
Modify `src/main/java/org/miniotesting/config/MinioConfig.java`:
```java
public static final String ENDPOINT = "http://localhost:9000";
public static final String ACCESS_KEY = "minioadmin";
public static final String SECRET_KEY = "minioadmin123";
```

## 🔄 Docker Commands

```bash
# Start all services (MinIO + Filesystem HTTP)
docker-compose up -d

# View logs from specific services
docker-compose logs -f minio
docker-compose logs -f filesystem-http

# Check service health
docker-compose ps

# Stop services
docker-compose down

# Remove volumes (data will be lost)
docker-compose down -v

# Restart specific services
docker-compose restart minio
docker-compose restart filesystem-http

# Build and start filesystem HTTP service
docker-compose up -d --build filesystem-http
```

## 📚 Additional Resources

- [MinIO Documentation](https://docs.min.io/)
- [MinIO Java Client SDK](https://docs.min.io/docs/java-client-quickstart-guide.html)
- [S3 API Compatibility](https://docs.min.io/docs/minio-server-limits-per-tenant.html)
- [Performance Tuning Guide](https://docs.min.io/docs/minio-server-limits-per-tenant.html)

## 🤝 Contributing

This is a demonstration project, but suggestions and improvements are welcome:
1. Fork the repository
2. Create a feature branch
3. Add tests for new functionality
4. Submit a pull request
