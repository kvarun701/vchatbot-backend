# 🚀 Local MVP RAG Chatbot

A world-class, premium Retrieval-Augmented Generation (RAG) Chatbot backend built with **Spring Boot**, **MySQL**, and **Ollama** running the local `qwen2.5-coder:1.5b` LLM model.

---

## 🛠️ Technology Stack
* **Backend**: Spring Boot 4.0.6, Spring Data JPA, Java 17, Hibernate
* **Database**: MySQL 9.x (storing both conversation history and knowledge embeddings)
* **Local LLM**: Ollama (`qwen2.5-coder:1.5b`)
* **Vector Engine**: Custom, highly-optimized in-memory Cosine Similarity matching in Java (with BLOB embedding serialization in MySQL)
* **API Structure**: Mobile-ready REST API with full CORS support (`@CrossOrigin`)

---

## 💡 Architecture & RAG Flow

1. **Ingestion**:
   * Documents are split into overlapping text chunks (150 words per chunk, 30 words overlap).
   * Chunks are sent to the local Ollama embeddings API (`/api/embeddings`) to generate vector representations.
   * Content and embeddings (stored as raw binary floats) are saved to MySQL.
   
2. **Retrieval**:
   * The user asks a question.
   * The query is converted to a vector using Ollama.
   * Java retrieves all chunks from MySQL and calculates **Cosine Similarity** between the query vector and all stored document vectors.
   * The top-K most similar chunks are selected.

3. **Generation**:
   * The top-K chunks are injected into a highly formatted system prompt along with chat history.
   * Ollama generates a context-aware response using `qwen2.5-coder:1.5b`.

---

## 📋 API Reference (Mobile Ingestion, Chat & Database Administration)

All endpoints are mapped under the `/api` prefix and support cross-origin resource sharing (CORS) from any origin.

### 📂 Knowledge Base Management APIs

#### 1. Ingest Knowledge Document
Segments a long document, computes vector representations using Ollama, and persists chunks/vectors to MySQL.
* **Endpoint**: `POST /api/knowledge/ingest`
* **Content-Type**: `application/json`
* **Request Body**:
  ```json
  {
    "title": "Return Policy",
    "content": "Our return policy lasts 30 days. If 30 days have gone by since your purchase, unfortunately we cannot offer you a refund or exchange. To be eligible for a return, your item must be unused and in the same condition that you received it."
  }
  ```
* **Sample Request (cURL)**:
  ```bash
  curl -X POST http://localhost:8080/api/knowledge/ingest \
    -H "Content-Type: application/json" \
    -d '{"title": "Return Policy", "content": "Our return policy lasts 30 days. If 30 days have gone by since your purchase, unfortunately we cannot offer you a refund or exchange."}'
  ```
* **Response Body** (`200 OK`):
  ```json
  {
    "status": "success",
    "chunksCreated": 1
  }
  ```

---

#### 2. Inspect Stored Document Chunks
Retrieves all parsed text segments and metadata currently stored in MySQL (excludes heavy raw float vectors to keep payload size lightweight).
* **Endpoint**: `GET /api/knowledge/chunks`
* **Sample Request (cURL)**:
  ```bash
  curl http://localhost:8080/api/knowledge/chunks
  ```
* **Response Body** (`200 OK`):
  ```json
  [
    {
      "id": 1,
      "title": "Return Policy",
      "content": "Our return policy lasts 30 days...",
      "embeddingDimensions": 1536
    }
  ]
  ```

---

#### 3. Delete Specific Knowledge Chunk
Deletes a specific knowledge chunk from the vector database using its unique ID.
* **Endpoint**: `DELETE /api/knowledge/chunks/{id}`
* **Sample Request (cURL)**:
  ```bash
  curl -X DELETE http://localhost:8080/api/knowledge/chunks/1
  ```
* **Response Status**: `204 No Content` (or `404 Not Found` if the chunk does not exist)

---

#### 4. Clear All Knowledge Chunks
Wipes the entire vector database (all stored chunks, text, and vector embeddings are removed).
* **Endpoint**: `DELETE /api/knowledge/chunks`
* **Sample Request (cURL)**:
  ```bash
  curl -X DELETE http://localhost:8080/api/knowledge/chunks
  ```
* **Response Status**: `204 No Content`

---

### 📱 Chat & Conversation Memory APIs

#### 5. Query Chatbot (RAG Flow)
Submits a user message, performs Cosine Similarity semantic search on MySQL to retrieve context chunks, loads chat history, queries the local Ollama LLM, and persists both query and response.
* **Endpoint**: `POST /api/chat`
* **Content-Type**: `application/json`
* **Request Body**:
  ```json
  {
    "message": "Can I return an item after 40 days?",
    "sessionId": "mobile-user-session-1"
  }
  ```
* **Sample Request (cURL)**:
  ```bash
  curl -X POST http://localhost:8080/api/chat \
    -H "Content-Type: application/json" \
    -d '{"message": "Can I return an item after 40 days?", "sessionId": "mobile-user-session-1"}'
  ```
* **Response Body** (`200 OK`):
  ```json
  {
    "response": "According to the verified return policy, you cannot return an item after 40 days since the policy is strictly limited to 30 days.",
    "sessionId": "mobile-user-session-1",
    "retrievedChunks": [
      {
        "id": 1,
        "title": "Return Policy",
        "content": "Our return policy lasts 30 days...",
        "similarityScore": 0.885
      }
    ],
    "metrics": {
      "retrievalTimeMs": 12,
      "generationTimeMs": 1105,
      "totalExecutionTimeMs": 1117
    }
  }
  ```

---

#### 6. Get Session History
Fetches chronological conversation logs (alternating USER/ASSISTANT messages) for a given session identifier.
* **Endpoint**: `GET /api/chat/history`
* **Query Parameters**:
  * `sessionId` (String, required): The session identifier to load.
* **Sample Request (cURL)**:
  ```bash
  curl -G "http://localhost:8080/api/chat/history" \
    --data-urlencode "sessionId=mobile-user-session-1"
  ```
* **Response Body** (`200 OK`):
  ```json
  [
    {
      "id": 1,
      "sessionId": "mobile-user-session-1",
      "sender": "USER",
      "content": "Can I return an item after 40 days?",
      "timestamp": "2026-05-24T16:13:07"
    },
    {
      "id": 2,
      "sessionId": "mobile-user-session-1",
      "sender": "ASSISTANT",
      "content": "According to the verified return policy...",
      "timestamp": "2026-05-24T16:13:08"
    }
  ]
  ```

---

#### 7. List Active Session IDs
Lists all unique session identifiers currently active in the database (perfect for sidebar navigation in chat apps).
* **Endpoint**: `GET /api/chat/sessions`
* **Sample Request (cURL)**:
  ```bash
  curl http://localhost:8080/api/chat/sessions
  ```
* **Response Body** (`200 OK`):
  ```json
  [
    "mobile-user-session-1"
  ]
  ```

---

#### 8. Delete Specific Session History
Deletes conversational history and session logs for a specific session identifier.
* **Endpoint**: `DELETE /api/chat/history`
* **Query Parameters**:
  * `sessionId` (String, required): The session identifier to delete.
* **Sample Request (cURL)**:
  ```bash
  curl -X DELETE -G "http://localhost:8080/api/chat/history" \
    --data-urlencode "sessionId=mobile-user-session-1"
  ```
* **Response Status**: `204 No Content`

---

#### 9. Clear All Sessions
Clears all chat message logs and conversation history from the MySQL database.
* **Endpoint**: `DELETE /api/chat/sessions`
* **Sample Request (cURL)**:
  ```bash
  curl -X DELETE http://localhost:8080/api/chat/sessions
  ```
* **Response Status**: `204 No Content`

---

## ⚙️ Configuration & Prerequisites

### 1. Ollama LLM
Ensure Ollama is running and has the `qwen2.5-coder:1.5b` model pulled:
```bash
ollama run qwen2.5-coder:1.5b
```

### 2. MySQL Database
The application connects to a MySQL database named `chatdb` running on port `3306` with username `root` and password `Varun@7070`.
The application automatically creates the database and required tables on startup.

---

## 🚀 How to Run

Since the project uses Spring Boot 4.0.6 which requires Java 17, but the system default is Java 8, compile and run the application explicitly targeting your Java 17 installation:

### Clean and Build:
```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./mvnw clean compile
```

### Run the Application:
```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./mvnw spring-boot:run
```
Once started, you can immediately test these API routes from any external tool (such as Postman or terminal `curl`).
