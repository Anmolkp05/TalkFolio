# 3. Flowcharts and sequence diagrams

- A **flowchart** shows steps and decisions. Use it for logic with yes/no questions.
- A **sequence diagram** shows who calls whom, in time order from top to bottom.

| Shape | Meaning |
|---|---|
| Rounded box | Start or end |
| Rectangle | A step |
| Diamond | A yes/no decision |

## 3.1 Flowchart: may this request enter?

This is `ApiKeyFilter`.

```mermaid
flowchart TD
    start([Request arrives]) --> headers[Add security headers]
    headers --> preflight{Is it an OPTIONS<br/>preflight request?}
    preflight -- Yes --> pass([Continue into the app])
    preflight -- No --> clean[Use the cleaned path,<br/>not the raw URL text]
    clean --> public{Is the path on<br/>the public list?}
    public -- Yes --> pass
    public -- No --> key{Is the correct<br/>API key present?}
    key -- Yes --> pass
    key -- No --> deny([401 Unauthorized])
```

## 3.2 Flowchart: saving an entry

This is `EntryService.create`, including the rule that only tasks have a status.

```mermaid
flowchart TD
    start([create is called]) --> valid{Are the fields valid?}
    valid -- No --> bad([400 Bad Request])
    valid -- Yes --> user{Does the user exist?}
    user -- No --> missing([404 Not Found])
    user -- Yes --> task{Is the type TASK?}
    task -- Yes --> given{Was a status sent?}
    given -- Yes --> keep[Use that status]
    given -- No --> todo[Set status to TODO]
    task -- No --> status{Was a status sent?}
    status -- Yes --> bad
    status -- No --> copy[Copy the other fields]
    keep --> copy
    todo --> copy
    copy --> save[(Save in PostgreSQL)]
    save --> done([Return the entry])
```

The status codes are what a REST caller sees. Claude receives the same failures as tool errors.

## 3.3 Sequence diagram: "I learned binary search today"

```mermaid
sequenceDiagram
    actor Owner
    participant Claude
    participant Filter as ApiKeyFilter
    participant Tools as TalkfolioTools
    participant Service as EntryService
    participant DB as PostgreSQL
    Owner->>Claude: I learned binary search today
    Claude->>Filter: Call add_entry with the API key
    alt Key is wrong
        Filter-->>Claude: 401 Unauthorized
    else Key is correct
        Filter->>Tools: addEntry(LEARNING, title, ...)
        Tools->>Service: create(owner, request)
        Service->>DB: Find the user
        DB-->>Service: User
        Service->>DB: Insert the entry
        DB-->>Service: Saved with an id
        Service-->>Tools: Entry
        Tools-->>Claude: EntryResponse as JSON
        Claude-->>Owner: Saved
    end
```

## 3.4 Sequence diagram: a visitor opens the portfolio

```mermaid
sequenceDiagram
    actor Visitor
    participant Page as PortfolioController
    participant Service as EntryService
    participant DB as PostgreSQL
    Visitor->>Page: GET /
    Page->>Service: listPublic(owner, null)
    Service->>DB: Entries where is_public is true
    DB-->>Service: Public entries only
    Service-->>Page: List of entries
    Page-->>Visitor: HTML page
```

The step that loads the user's name and profile is left out to keep the picture small.
