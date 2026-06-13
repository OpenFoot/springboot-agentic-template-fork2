# Task Manager — API & Developer Reference

## Domain model

A **Task** represents a unit of work with the following fields:

| Field | Type | Notes |
|---|---|---|
| `id` | `Long` | Auto-generated |
| `title` | `String` | Required, max 255 chars |
| `description` | `String` | Optional, free text |
| `status` | `TaskStatus` | Defaults to `TODO` on creation |
| `priority` | `TaskPriority` | Defaults to `MEDIUM` on creation |
| `dueDate` | `LocalDate` | Optional (`YYYY-MM-DD`) |
| `createdAt` | `LocalDateTime` | Set on first save, never updated |
| `updatedAt` | `LocalDateTime` | Updated on every save |
| `tags` | `Set<String>` | Managed via dedicated tag endpoints |

### Enums

**TaskStatus** — `TODO` · `IN_PROGRESS` · `DONE` · `CANCELLED`

**TaskPriority** — `LOW` · `MEDIUM` · `HIGH` · `URGENT`

---

## API endpoints

All paths below are the controller-internal paths. They are exposed externally as `/api/tasks/*`
via Nginx (production) or the Vite dev proxy (local dev).

### Create a task

```
POST /tasks
```

**Request body:**

| Field | Type | Required | Notes |
|---|---|---|---|
| `title` | `String` | Yes | Max 255 chars |
| `description` | `String` | No | |
| `priority` | `TaskPriority` | No | Defaults to `MEDIUM` |
| `dueDate` | `String` | No | `YYYY-MM-DD` |

**Responses:**

| Status | When |
|---|---|
| `201 Created` | Task created; `Location: /tasks/{id}` header set |
| `400 Bad Request` | Missing/blank `title` or validation failure |

**Example:**

```bash
curl -s -X POST http://localhost:8080/tasks \
  -H "Content-Type: application/json" \
  -d '{"title":"Ship the feature","priority":"URGENT","dueDate":"2026-06-30"}' | jq .
```

---

### List tasks

```
GET /tasks[?status=<STATUS>][&priority=<PRIORITY>]
```

Both query params are optional and can be combined.

**Responses:**

| Status | When |
|---|---|
| `200 OK` | Always (empty array if nothing matches) |

**Example:**

```bash
curl -s "http://localhost:8080/tasks?status=IN_PROGRESS&priority=URGENT" | jq .
```

---

### Get task by ID

```
GET /tasks/{id}
```

**Responses:**

| Status | When |
|---|---|
| `200 OK` | Task found |
| `404 Not Found` | No task with that ID |

---

### Full replace (PUT)

```
PUT /tasks/{id}
```

Replaces all scalar fields. Tags are **not** affected — manage them via the tag endpoints.
Missing optional fields default: `status → TODO`, `priority → MEDIUM`.

**Request body:**

| Field | Type | Required |
|---|---|---|
| `title` | `String` | Yes |
| `description` | `String` | No |
| `status` | `TaskStatus` | No |
| `priority` | `TaskPriority` | No |
| `dueDate` | `String` | No |

**Responses:**

| Status | When |
|---|---|
| `200 OK` | Replaced |
| `400 Bad Request` | Missing `title` |
| `404 Not Found` | No task with that ID |

**Example:**

```bash
curl -s -X PUT http://localhost:8080/tasks/1 \
  -H "Content-Type: application/json" \
  -d '{"title":"Rewritten task","status":"CANCELLED","priority":"LOW"}' | jq .
```

---

### Partial update (PATCH)

```
PATCH /tasks/{id}
```

Only provided fields are changed. All fields are optional.

**Request body:**

| Field | Type |
|---|---|
| `title` | `String` (max 255) |
| `description` | `String` |
| `status` | `TaskStatus` |
| `priority` | `TaskPriority` |
| `dueDate` | `String` |

**Responses:** `200 OK` · `400 Bad Request` · `404 Not Found`

---

### Update status only

```
PATCH /tasks/{id}/status
```

**Request body:**

| Field | Type | Required |
|---|---|---|
| `status` | `TaskStatus` | Yes |

**Responses:** `200 OK` · `400 Bad Request` · `404 Not Found`

**Example:**

```bash
curl -s -X PATCH http://localhost:8080/tasks/1/status \
  -H "Content-Type: application/json" \
  -d '{"status":"DONE"}' | jq .
```

---

### Delete task

```
DELETE /tasks/{id}
```

**Responses:** `204 No Content` · `404 Not Found`

---

### Add tag

```
POST /tasks/{id}/tags
```

**Request body:** `{"tag": "my-tag"}` (required, max 50 chars)

**Responses:** `200 OK` (returns updated task) · `400 Bad Request` · `404 Not Found`

---

### Remove tag

```
DELETE /tasks/{id}/tags/{tag}
```

**Responses:** `200 OK` (returns updated task, no error if tag was already absent) · `404 Not Found`

---

## Error response shape

All `4xx` / `5xx` responses share this JSON body:

```json
{
  "timestamp": "2026-06-13T10:30:00",
  "status": 404,
  "error": "Not Found",
  "message": "Task not found with id: 99",
  "path": "/tasks/99"
}
```

---

## Running the application

### Option 1 — Local dev (fastest, no Docker)

```bash
./gradlew bootRun
```

Uses H2 in-memory database. Data is lost on restart. API at `http://localhost:8080`.

### Option 2 — Docker Compose (full stack)

```bash
./gradlew clean build -x test
docker compose up --build -d
```

Services: React UI (3000), API (8080), Grafana (3001), Prometheus (9090), Kibana (5601), PostgreSQL (5432).

### Option 3 — Frontend dev server

```bash
cd frontend
npm install
npm run dev
```

Vite proxies `/api/*` → `http://localhost:8080` (stripping `/api`). Open `http://localhost:5173`.

---

## Running tests

```bash
# Unit + controller slice tests (H2, no Docker)
./gradlew test

# Integration tests (Docker required — Testcontainers starts PostgreSQL)
./gradlew integrationTest

# All tests + formatting check
./gradlew check

# Apply code formatting before committing
./gradlew spotlessApply

# Open HTML test report
open build/reports/tests/test/index.html
```

### Test coverage summary

| Suite | Class | What it tests |
|---|---|---|
| Unit | `TaskServiceTest` | Business logic, metric counters, null guards |
| Slice | `TaskControllerTest` | HTTP status codes, JSON shapes, validation errors |
| Integration | `TaskIntegrationTest` | Full HTTP→DB→HTTP cycle on real PostgreSQL |

---

## Observability

| Endpoint | Purpose |
|---|---|
| `GET /actuator/health` | Liveness/readiness — shows DB connection status |
| `GET /actuator/prometheus` | Prometheus scrape target |
| `GET /actuator/metrics` | List of registered Micrometer metric names |
| `GET /info` | App name + version + Java version |

### Custom metrics

| Metric | Type | Tags |
|---|---|---|
| `tasks.created` | Counter | `priority` |
| `tasks.replaced` | Counter | — |
| `tasks.deleted` | Counter | — |
| `tasks.status.updated` | Counter | `status` |
| `tasks.tags.added` | Counter | — |
| `tasks.tags.removed` | Counter | — |
| `tasks.getById.duration` | Timer | — |
| `tasks.list.duration` | Timer | — |
