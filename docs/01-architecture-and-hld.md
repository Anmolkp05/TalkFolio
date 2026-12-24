# 1. Architecture and High Level Design (HLD)

**HLD** shows the big parts of a system, how they talk to each other, and why each part was chosen.
**Architecture** is the overall style behind those parts. HLD is the document where we write the architecture down.

## 1.1 What the system must do

**Functional requirements** (what it does)

- The owner adds, reads, changes and deletes projects, achievements, learnings and tasks by talking to Claude.
- Visitors see a portfolio website that contains only public entries.
- Other programs can read public entries through a REST API.

**Non-functional requirements** (how well it does it)

- Private entries must never reach the public site or public API.
- Hosting costs ₹0.
- The same rules apply whether a change comes from Claude or from the REST API.
- The database design must allow more users later.

## 1.2 System diagram

```mermaid
flowchart LR
    owner([Owner]) --> claude[Claude]
    visitor([Visitor's browser])
    pinger[cron-job.org pinger]

    subgraph render [Render, Singapore]
        app[Spring Boot app<br/>website + REST API + MCP server]
    end

    subgraph neon [Neon, Singapore]
        db[(PostgreSQL)]
    end

    claude -- "MCP over HTTPS, API key" --> app
    visitor -- "HTTPS, no key" --> app
    pinger -- "health check" --> app
    app -- "JDBC over SSL" --> db
```

## 1.3 Architecture style: a layered monolith

A **monolith** is one application that is built and deployed as a single unit.
**Layered** means the code inside it is split by job, and each layer calls only the layer below it.

```mermaid
flowchart TB
    subgraph security [Security layer]
        filters[SecurityHeadersFilter, ApiKeyFilter]
    end
    subgraph entrypoints [Entry points]
        web[PortfolioController<br/>HTML pages]
        rest[REST controllers<br/>JSON]
        mcp[TalkfolioTools<br/>MCP tools]
    end
    subgraph business [Business layer]
        services[EntryService, UserService, ProfileService]
    end
    subgraph data [Data layer]
        repos[EntryRepository, UserRepository]
    end
    db[(PostgreSQL)]

    filters --> web & rest & mcp
    web & rest & mcp --> services
    services --> repos
    repos --> db
```

There are three ways in, but only one business layer. That is why Claude and the REST API follow the same rules.

## 1.4 How code reaches production

```mermaid
flowchart LR
    push[git push to main] --> ci[GitHub Actions<br/>tests + Docker build]
    ci -- pass --> build[Render builds the Dockerfile]
    ci -- fail --> stop[No deploy]
    build --> live[New version is live]
```

## 1.5 Decisions and trade-offs

Interviewers care about this table more than the diagram, because every choice gives something up.

| Decision | Why | What we give up |
|---|---|---|
| Monolith, not microservices | One developer and little traffic. One thing to test and deploy | Parts can't be scaled separately |
| PostgreSQL, not MongoDB | Users and entries are clearly related, and JSONB still allows flexible fields | Fields inside JSONB get fewer checks from the database |
| One `entries` table with a `type` | The four types share most of their fields | `status` is empty for everything except tasks |
| Thymeleaf pages, not React | No separate frontend to build or host | Rich interactive screens take more work |
| Free hosting | ₹0 | Slow start after a sleep, 512 MB RAM, one instance |

## 1.6 If traffic grew

These are **not built**. They are the order in which we would solve problems as they appear.

1. **Pagination:** lists currently return every matching entry, so return one page at a time.
2. **Caching:** the homepage changes rarely but queries the database on every visit, so keep a copy for a short time.
3. **More instances behind a load balancer:** the API key check keeps no session in memory, so any instance can answer any request.
4. **Read replicas:** visitors mostly read, so copies of the database could serve those reads.
