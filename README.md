# DOKit – AI-Powered Document Intelligence Platform

A production-grade microservices-based document processing platform built with **Java 21**, **Spring Boot 3**, **React**, and **Docker**.

## 🏗️ Architecture

DOKit follows a **microservices architecture** with event-driven communication:

| Service | Port | Description |
|---------|------|-------------|
| **API Gateway** | 8080 | Spring Cloud Gateway – routing, JWT validation, rate limiting |
| **Auth Service** | 8081 | User registration, login, JWT token management |
| **File Upload Service** | 8082 | File validation, MinIO storage, upload event publishing |
| **Metadata Service** | 8083 | Document CRUD, status tracking, search |
| **Processing Service** | 8084 | Text extraction, statistics, PDF report generation |
| **Notification Service** | 8085 | User notification storage and retrieval |

## 🛠️ Tech Stack

- **Backend:** Java 21, Spring Boot 3.2, Spring Cloud Gateway
- **Security:** Spring Security + JWT (jjwt)
- **Database:** PostgreSQL 16, Spring Data JPA
- **Messaging:** Apache Kafka
- **Caching:** Redis
- **Object Storage:** MinIO
- **Document Processing:** Apache Tika, Apache PDFBox
- **Frontend:** React 18, TypeScript, Vite
- **Testing:** JUnit 5, Mockito
- **Containerization:** Docker, Docker Compose

## 🚀 Quick Start

### Prerequisites
- Docker & Docker Compose
- Java 21
- Maven 3.9+
- Node.js 18+

### Run with Docker Compose

```bash
# Build all services
mvn clean package -DskipTests

# Start infrastructure + services
docker-compose up -d
```

### Run Locally (Development)

```bash
# Start infrastructure only
docker-compose up -d postgres redis kafka zookeeper minio

# Build common module first
cd common && mvn clean install

# Run each service (separate terminals)
cd auth-service && mvn spring-boot:run
cd api-gateway && mvn spring-boot:run
cd file-upload-service && mvn spring-boot:run
cd metadata-service && mvn spring-boot:run
cd processing-service && mvn spring-boot:run
cd notification-service && mvn spring-boot:run

# Run frontend
cd dokit-frontend && npm install && npm run dev
```

### Access Points

| Service | URL |
|---------|-----|
| API Gateway | http://localhost:8080 |
| React Dashboard | http://localhost:5173 |
| MinIO Console | http://localhost:9001 |
| Kafka | localhost:9092 |

## 📡 API Endpoints

### Auth Service
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/auth/register` | Register a new user |
| POST | `/api/auth/login` | Login and get JWT token |
| POST | `/api/auth/refresh` | Refresh access token |

### File Upload Service
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/documents/upload` | Upload a document (PDF, DOCX, TXT) |

### Metadata Service
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/documents` | List user's documents |
| GET | `/api/documents/{id}` | Get document details |
| GET | `/api/documents/{id}/status` | Get processing status |
| DELETE | `/api/documents/{id}` | Delete a document |

### Processing Service
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/documents/{id}/report` | Download PDF report |
| POST | `/api/documents/{id}/retry` | Retry failed processing |

### Notification Service
| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/notifications` | List user's notifications |
| PUT | `/api/notifications/{id}/read` | Mark notification as read |

## 🧪 Testing

```bash
# Run all tests
mvn test

# Run tests for a specific service
cd auth-service && mvn test
```

## 📂 Project Structure

```
dokit/
├── docker-compose.yml          # Full infrastructure + services
├── init-databases.sql          # PostgreSQL initialization
├── pom.xml                     # Parent POM (multi-module)
├── common/                     # Shared DTOs, events, exceptions
├── api-gateway/                # Spring Cloud Gateway
├── auth-service/               # Authentication + JWT
├── file-upload-service/        # Upload + MinIO
├── metadata-service/           # Document metadata + status
├── processing-service/         # Text extraction + PDF reports
├── notification-service/       # User notifications
└── dokit-frontend/             # React + TypeScript dashboard
```

## 📄 License

MIT License

