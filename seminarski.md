# Implementacija objektnog skladišta podataka koristeći MinIO

## Sadržaj

1. [Osnovne informacije](#osnovne-informacije)
2. [Arhitektura sistema](#arhitektura-sistema)
   - [Sistem za upravljanje pristupnim politikama](#sistem-za-upravljanje-pristupnim-politikama)
3. [Uvod](#uvod)
   - [S3 API kompatibilnost](#s3-api-kompatibilnost)
   - [Bucket i Object operacije](#bucket-i-object-operacije)
   - [Provera integriteta podataka](#provera-integriteta-podataka)
4. [Benchmark analiza](#benchmark-analiza)
   - [Tradicionalno poređenje](#tradicionalno-poređenje-minio-vs-fajl-sistem)
   - [Fer poređenje](#fer-poredjenje-http-vs-http)
   - [Analiza](#analiza)
5. [Zaključak](#zaključak)
6. [Praktični primer implementacije](#praktični-primer-implementacije)
   - [Pokretanje i testiranje](#pokretanje-i-testiranje)
7. [Izvori](#izvori)

## Osnovne informacije

MinIO je sistem za skladištenje objekata objavljen pod GNU Affero General Public License v3.0. 
Kompatibilan je sa API-jem sa Amazon S3 servisom za skladištenje u oblaku.
Sposoban je da radi sa nestrukturiranim podacima kao što su fotografije, video snimci, datoteke dnevnika,
rezervne kopije i slike kontejnera, a maksimalna podržana veličina objekta je 50TB. [1]

MinIO je prvobitno kreiran 2014. godine kao alternativa postojećim cloud storage rešenjima, fokusirajući se 
na jednostavnost, performanse i S3 kompatibilnost. Danas predstavlja jednu od najpopularnijih open-source
implementacija objektnog skladištenja.

Na zvaničnom sajtu MinIO piše da ga koristi 77% Fortune 100 kompanija, 9 od 10 najvećih auto-proizvođača, 
sve velike američke banke i 8 od 10 najvećih američkih maloprodajnih lanaca. Imena nisu javno navedena, ali 
se vidi da MinIO ima široku primenu u finansijama, automobilskoj industriji i maloprodaji. [2]

## Arhitektura sistema

Glavna komponenta je MinIO servisni sloj (MinioService.java). 
Ona sadrži sve osnovne operacije objektnog skladištenja i predstavlja glavnu tačku interakcije sa MinIO serverom.

**Funkcionalnosti**
- Bucket operacije: Kreiranje, brisanje i listanje bucket-ova
- Object operacije: Upload, download, brisanje i listanje objekata
- Stream operacije: Memory-efikasno rukovanje velikim fajlovima
- Provera integriteta: Automatska verifikacija podataka tokom transfer-a

```java

  // Primer implementacije upload operacije
  public void uploadObject(String bucketName, String objectName, 
                          InputStream inputStream, long size, String contentType) {
      try {
          minioClient.putObject(
              PutObjectArgs.builder()
                  .bucket(bucketName)
                  .object(objectName)
                  .stream(inputStream, size, -1)
                  .contentType(contentType)
                  .build()
          );
          logger.info("Object '{}' uploaded successfully to bucket '{}'",
                     objectName, bucketName);
      } catch (Exception e) {
          logger.error("Error uploading object '{}' to bucket '{}'",
                      objectName, bucketName, e);
          throw new RuntimeException("Upload failed", e);
      }
  }
```

### Sistem za upravljanje pristupnim politikama

Policy Service (PolicyService.java) implementira sistem za upravljanje 
pristupom koji omogućava granularno kontrolisanje dozvola na nivou bucket-a.

Politike:
- READ_ONLY: Omogućava samo čitanje objekata (s3:GetObject)
- WRITE_ONLY: Omogućava samo pisanje i listu bucketa (s3:PutObject, s3:ListBucket)
- READ_WRITE: Potpun pristup objektima (s3:GetObject, s3:PutObject, s3:DeleteObject)
- PRIVATE: Nema javni pristup (prazna policy)

Primer JSON-a:
```json
 {
    "Version": "2012-10-17",
    "Statement": [{
      "Effect": "Allow",
      "Principal": {"AWS": ["*"]},
      "Action": ["s3:GetObject", "s3:PutObject", "s3:DeleteObject"],
      "Resource": ["arn:aws:s3:::bucket-name/*"]
    }, {
      "Effect": "Allow",
      "Principal": {"AWS": ["*"]},
      "Action": ["s3:ListBucket"],
      "Resource": ["arn:aws:s3:::bucket-name"]
    }]
 }
```

## Uvod

###  S3 API kompatibilnost

MinIO implementira potpunu kompatibilnost sa Amazon S3 API-jem, što znači da aplikacije napisane za S3 mogu 
bez izmena da koriste MinIO. Ova kompatibilnost se ostvaruje kroz:

### Bucket i Object operacije

Bucket predstavlja osnovnu organizacionu jedinicu u objektnom skladištu, sličnu direktorijumu u tradicionalnim fajl sistemima, ali sa ključnim razlikama:

- Namespace: Objekti se ne organizuju hijerarhijski već se koriste ključevi (nazivi) za identifikaciju
- Unlimited scalability: Teoretski neograničen broj objekata po bucket-u

### Provera integriteta podataka

Implementacija automatski vrši proveru integriteta podataka kroz:

```java
  // Verifikacija tokom download-a
  byte[] uploadedData = generateTestData(fileSize);
  byte[] downloadedData;
  try (InputStream inputStream = minioService.getObject(bucket, objectName)) {
      downloadedData = inputStream.readAllBytes();
  }

  // Automatska provera integriteta
  if (!Arrays.equals(uploadedData, downloadedData)) {
      throw new RuntimeException("Data integrity check failed");
  }
```

## Benchmark analiza

### Tradicionalno poređenje (MinIO vs fajl sistem)

Prva analiza poredi MinIO objektno skladište sa direktnim operacijama na fajl sistemu:

Konfiguracija testa:

- **Veličine fajlova**: 1KB, 10KB, 100KB, 1MB, 10MB
- **Broj iteracija**: 10 po veličini
- **Concurrent test**: 25 paralelnih operacija, 1MB fajlovi

**Rezultati:**

| Veličina | MinIO Write(ms) | FS Write(ms) | MinIO Read(ms) | FS Read(ms) | MinIO MB/s | FS MB/s  |
|----------|-----------------|--------------|----------------|-------------|------------|----------|
| 1KB      | 7.65            | 0.08         | 3.34           | 0.04        | 0.13       | 12.63    |
| 10KB     | 48.65           | 0.16         | 4.06           | 0.12        | 0.20       | 61.89    |
| 100KB    | 49.21           | 0.47         | 4.84           | 0.32        | 1.98       | 209.67   |
| 1MB      | 45.46           | 1.12         | 7.94           | 0.72        | 22.00      | 891.62   |
| 10MB     | 112.97          | 6.94         | 28.14          | 5.95        | 88.52      | 1440.65  |

### Fer poredjenje (HTTP vs HTTP)

Radi tehnkički tačniijeg rezultata, implementiran je i HTTP fajl sistem koji ovo omogućava.

**Rezultati fer poređenja:**

| Veličina | MinIO Up(ms) | FS Up(ms) | MinIO Dn(ms) | FS Dn(ms) | MinIO MB/s | FS MB/s  |
|----------|--------------|-----------|--------------|-----------|------------|----------|
| 1KB      | 7.33         | 1.67      | 3.34         | 1.39      | 0.13       | 0.59     |
| 10KB     | 48.20        | 2.44      | 4.14         | 1.36      | 0.20       | 4.00     |
| 100KB    | 48.45        | 1.54      | 4.50         | 1.56      | 2.02       | 63.46    |
| 1MB      | 52.86        | 7.78      | 8.16         | 6.12      | 18.92      | 128.58   |
| 5MB      | 56.16        | 20.78     | 14.45        | 17.26     | 89.04      | 240.59   |

### Analiza

- MinIO održava izuzetno sličnu latenciju od ~45-55ms bez obzira na veličinu fajla u opsegu koji smo
  testirali (10KB do 10MB), što sugeriše da S3 protokol handshake i metadata operacije uzimaju najviše 
  vremena u odnosu na sam transf podataka.

- Jasno se vidi razlika izmedju dva poređenja, što jasno pokazuje network overhead.

- Dramatičan skok u latenciji sa 7.65ms na 48.65ms između 1KB i 10KB fajlova. 
  Ovo pokazuje da MinIO koristi različite načine obrade za veoma male fajlove.

## Zaključak

Objektno skladište je idealno za backup velikih količina podataka, CDN, data lake... Kod situacija gde ima veći broj malih operacija ne bi bio toliko idealan.

## Praktični primer implementacije

Za testiranje, koristili smo Docker Compose konfiguraciju:

```yaml
  services:
    minio:
      image: minio/minio:latest
      command: server /data --console-address ":9001"
      environment:
        - MINIO_ROOT_USER=minioadmin
        - MINIO_ROOT_PASSWORD=minioadmin
      ports:
        - "9000:9000"
        - "9001:9001"
      volumes:
        - minio_data:/data
      healthcheck:
        test: ["CMD", "curl", "-f", "http://localhost:9000/minio/health/live"]
        interval: 30s
        timeout: 20s
        retries: 3

    filesystem-http:
      build: .
      ports:
        - "9002:9002"
      volumes:
        - ./filesystem-data:/app/data
      depends_on:
        minio:
          condition: service_healthy

  volumes:
    minio_data:
```

## Pokretanje i testiranje

```shell
  # Pokretanje servisa
  docker-compose up -d

  # Osnovne operacije demo
  mvn exec:java -Dexec.args="demo"

  # Test pristupnih politika  
  mvn exec:java -Dexec.args="policy-demo"

  # Tradicionalnao poređenje
  mvn exec:java -Dexec.args="traditional-comparison"

  # Fer poređenje
  mvn exec:java -Dexec.args="fair-comparison"

  # Pokretanje testova
  mvn test
```

## Izvori

[1] - https://en.wikipedia.org/wiki/MinIO

[2] - www.min.io
