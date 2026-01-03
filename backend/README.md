# Collaborative Editing Backend

## Requirements
- Java 17+
- Maven
- Docker & Docker Compose

## Getting Started

1. **Start Database & Redis**
   ```bash
   docker-compose up -d
   ```

2. **Initialize Database**
   Connect to MySQL (port 3306, user: root, pass: root) and run `backend/sql/init.sql`.

3. **Run Backend**
   ```bash
   cd backend
   mvn spring-boot:run
   ```

## API Endpoints

### User Module
- `POST /api/users/register`: Register
- `POST /api/users/login`: Login (Returns JWT)
- `GET /api/users/profile`: Get User Info (Requires `Authorization: Bearer <token>`)

### Document Module
- `POST /api/documents`: Create Document
- `GET /api/documents`: List My Documents
- `GET /api/documents/{id}`: Get Document Detail
- `PUT /api/documents/{id}`: Update Document
- `POST /api/documents/import`: Import Document (File upload)
- `GET /api/documents/{id}/export`: Export Document (Markdown)

### Version Control
- `POST /api/documents/{id}/versions`: Save Version Snapshot
- `GET /api/documents/{id}/versions`: List Versions
- `POST /api/documents/{id}/rollback`: Rollback to Version

### Real-time Collaboration
- WebSocket: `ws://localhost:8080/ws/collab/{docId}`
