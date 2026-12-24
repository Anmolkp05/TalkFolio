# 2. Low Level Design (LLD)

**LLD** zooms into one box from the HLD and shows how its code is built: classes, methods, relationships and tables.
Here the box is the Spring Boot app.

## 2.1 Class diagram: entries

Only the important fields and methods are shown.

```mermaid
classDiagram
    direction TB
    class EntryController {
        +create(username, req) EntryResponse
        +list(username, type) List
        +get(username, id) EntryResponse
        +update(username, id, req) EntryResponse
        +delete(username, id) void
    }
    class PublicEntryController {
        +list(username, type) List
    }
    class PortfolioController {
        +home(model) String
    }
    class TalkfolioTools {
        -String owner
        +addEntry(...) EntryResponse
        +listEntries(type, status) List
        +completeTask(id) EntryResponse
    }
    class EntryService {
        +create(username, req) Entry
        +list(username, type) List
        +listPublic(username, type) List
        +get(username, id) Entry
        +update(username, id, req) Entry
        +setTaskStatus(username, id, status) Entry
        +delete(username, id) void
    }
    class UserService {
        +create(req) User
        +getByUsername(username) User
    }
    class EntryRepository {
        <<interface>>
        +findByIdAndUserId(id, userId) Optional
    }
    class UserRepository {
        <<interface>>
        +findByUsername(username) Optional
    }
    EntryController --> EntryService
    PublicEntryController --> EntryService
    PortfolioController --> EntryService
    PortfolioController --> UserService
    TalkfolioTools --> EntryService
    EntryService --> EntryRepository
    EntryService --> UserService
    UserService --> UserRepository
```

An arrow means "uses". `ProfileController` and `TalkfolioTools` use `ProfileService` in the same way, and it uses `UserService`.

## 2.2 Class diagram: the data

```mermaid
classDiagram
    direction LR
    class User {
        -Long id
        -String username
        -String name
        -String headline
        -Profile profile
    }
    class Entry {
        -Long id
        -String title
        -List~String~ tags
        -boolean isPublic
        -LocalDate entryDate
        -Map extra
    }
    class Profile {
        <<record>>
        String about
        List links
        List education
        List skills
    }
    class EntryType {
        <<enumeration>>
        PROJECT
        ACHIEVEMENT
        LEARNING
        TASK
    }
    class TaskStatus {
        <<enumeration>>
        TODO
        IN_PROGRESS
        DONE
    }
    User "1" *-- "1" Profile : contains
    User "1" <-- "many" Entry : belongs to
    Entry --> EntryType
    Entry --> TaskStatus : tasks only
```

## 2.3 Database design (ER diagram)

ER means Entity Relationship. It shows tables, while a class diagram shows Java classes.

```mermaid
erDiagram
    USERS ||--o{ ENTRIES : owns
    USERS {
        bigserial id PK
        varchar username UK
        varchar name
        varchar headline
        jsonb profile
        timestamptz created_at
    }
    ENTRIES {
        bigserial id PK
        bigint user_id FK
        varchar type
        varchar title
        text description
        varchar link
        text_array tags
        varchar status
        boolean is_public
        date entry_date
        jsonb extra
        timestamptz created_at
        timestamptz updated_at
    }
```

The index on `(user_id, type, entry_date DESC)` matches the most common query: one user's entries of one type, newest first.

## 2.4 SOLID, with examples from this code

| Principle | Simple meaning | Where to see it |
|---|---|---|
| **S**ingle Responsibility | One class, one job | `EntryController` handles HTTP, `EntryService` holds the rules |
| **O**pen/Closed | Add behaviour without editing working code | A security check can be added as a new filter, without changing any controller |
| **L**iskov Substitution | A child class must work wherever its parent is expected | Spring can run both of our filters because each works as a normal `OncePerRequestFilter` |
| **I**nterface Segregation | Keep interfaces small and focused | `UserRepository` and `EntryRepository` are separate |
| **D**ependency Inversion | Depend on an abstraction, not on concrete details | `EntryService` uses the `EntryRepository` interface, and Spring supplies the implementation |

## 2.5 Design patterns, with examples from this code

| Pattern | Simple meaning | Where to see it |
|---|---|---|
| Repository | Hide database code behind an interface | `EntryRepository` |
| DTO | Use separate objects for data going in and out | `EntryRequest`, `EntryResponse` |
| Dependency Injection | Receive what you need instead of creating it | Every constructor in the services |
| Singleton | One shared object | Spring creates one `EntryService` by default |
| Chain of Responsibility | Pass a request through steps, and any step may stop it | `ApiKeyFilter` answers 401 or calls `chain.doFilter` |
| Static factory method | A named method that builds an object | `EntryResponse.from(entry)` |
