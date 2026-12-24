# TalkFolio

A personal work log (projects, achievements, daily learning, tasks) that you update by **talking to Claude**.
Anyone can use it: a developer, a video editor, an engineer. Your public entries become your portfolio.

**Status:** Step 3 of 4 done. Live at **https://talkfolio.onrender.com**: a portfolio website, a REST API and an **MCP server** that Claude uses to update it. 190 automated tests, Docker, CI, free hosting on Render + Neon (sections 8 and 9).

![CI](https://github.com/Anmolkp05/TalkFolio/actions/workflows/ci.yml/badge.svg)

---

**Design documents:** [architecture and HLD, LLD, flowcharts and authentication](docs/README.md), with diagrams.

## 1. How to run it on your laptop

**You need:** Java 21 (or newer) and PostgreSQL. You do *not* need Maven installed, because the project ships with `mvnw` (the Maven Wrapper downloads the right Maven for you).

**a) Start PostgreSQL (pick one option)**

- **Option 1, with Docker:** `docker compose up -d`
- **Option 2, Postgres installed directly** (from postgresql.org): open `psql` as the `postgres` user and run:
  ```sql
  CREATE USER talkfolio WITH PASSWORD 'talkfolio';
  CREATE DATABASE talkfolio OWNER talkfolio;
  ```

**b) Set your API key (new in Step 2)**

The app refuses to start without the `TALKFOLIO_API_KEY` environment variable. See section 7 below for how to make a key and set it in IntelliJ.

**c) Start the app**

```bash
./mvnw spring-boot:run        # Mac/Linux
mvnw.cmd spring-boot:run      # Windows
```

When you see `Started TalkfolioApplication`, it's running at `http://localhost:8080`.

**d) Try it:** import `talkfolio.postman_collection.json` into Postman, and set the collection variable `apiKey` to your key.

---

## 2. The big picture

```
 Claude ──MCP──► ApiKeyFilter ──► TalkfolioTools ─┐
                 (checks key)     (MCP tools)      ▼
 Postman ──────► ApiKeyFilter ──► Controller ──► Service ──► Repository ──► PostgreSQL
 Portfolio ────► (public: no key) ──► PublicEntryController ─┘
 site (Step 3)
```

Each layer has **one job**:

| Layer | File | Job |
|---|---|---|
| Controller | `EntryController`, `PublicEntryController`, `UserController` | Turn HTTP requests into Java calls, and Java objects back into JSON |
| Service | `EntryService`, `UserService` | Business rules ("only tasks can have a status") |
| Repository | `EntryRepository`, `UserRepository` | Talk to the database |
| Entity | `Entry`, `User` | Java class = one table row |
| DTO | `EntryDtos`, `UserDtos` | The shape of JSON going in and out |

**Why split it like this?** In Step 2 the MCP server will call the **same `EntryService`**. If the rules lived in the controller, we'd have to copy them. Because they live in the service, Claude and the website follow exactly the same rules for free.

---

## 3. The database design

Only **two tables**. That's on purpose.

**`users`**: one row per person. `username` is used in public URLs, like `/api/public/anmol/entries`.

**`entries`**: one row per item, for every user and every kind of item.

| Column | Why it exists |
|---|---|
| `user_id` | Which user it belongs to. Built in from day 1, so supporting many users later needs no redesign |
| `type` | `PROJECT`, `ACHIEVEMENT`, `LEARNING`, `TASK`. One table instead of four, because they share 90% of their fields |
| `title`, `description`, `link`, `entry_date` | Common fields every profession needs |
| `tags` | A **Postgres array** (`TEXT[]`), for example `{java,dsa}`. In MySQL you'd need a separate table for this |
| `status` | Only used for tasks: `TODO`, `IN_PROGRESS`, `DONE` |
| `is_public` | `true` = shown on the portfolio. Tasks are private by default |
| `extra` | **JSONB**: free-form fields. A developer stores `{"techStack": [...]}`, a video editor stores `{"software": "Premiere Pro"}`. Same table, no schema change |

**Example rows:**

| user | type | title | is_public | extra |
|---|---|---|---|---|
| anmol | PROJECT | TalkFolio | true | `{"techStack":["Spring Boot"]}` |
| anmol | TASK | Solve 3 LeetCode problems | false | `{}` |
| riya (video editor, later) | PROJECT | Wedding film | true | `{"software":"Premiere Pro"}` |

---

## 4. Things worth understanding (interview material)

1. **Flyway migrations** (`src/main/resources/db/migration/V1__...sql`)
   The tables are created by a versioned SQL file, not by Hibernate guessing. Flyway runs each file once and records it in a `flyway_schema_history` table. To change the schema later, you add `V2__add_xyz.sql`. You never edit V1. Hibernate is set to `ddl-auto=validate`, so it only *checks* that the Java classes match the tables. This is how real companies manage databases.

2. **DTOs vs entities**
   The API returns `EntryResponse`, never the `Entry` entity itself. Why? (a) The entity has a `user` field that would leak user data or crash with lazy loading. (b) You can rename a DB column without breaking the API.

3. **Ownership check**
   `findByIdAndUserId(id, userId)` instead of `findById(id)`. Even if someone guesses entry id 5, they can't read it through another user's URL. This matters once there are many users.

4. **Public vs owner API**
   `/api/public/{username}/entries` only returns `is_public = true`. Your portfolio calls this one, so your todo list can never appear on it by accident.

5. **Validation and error handling**
   `@NotBlank`, `@Size` on the DTO reject bad input before it reaches the service. `GlobalExceptionHandler` turns exceptions into clean JSON errors with the right status code (400, 404). Example:
   ```json
   {"title":"Bad Request","status":400,"detail":"title: must not be blank"}
   ```

6. **`@Transactional` and dirty checking**
   Look at `EntryService.update()`: there's no `save()` call. Inside a transaction, Hibernate tracks the loaded entity, and any setter changes are written to the database automatically at commit.

7. **Environment variables for config**
   `application.properties` uses `${DB_URL:jdbc:postgresql://localhost...}`. Locally it uses the default. When deployed (Step 3), the host sets `DB_URL`, so passwords never go into your code.

---

## 5. API reference

| Method | URL | What it does |
|---|---|---|
| POST | `/api/users` | Create a user |
| GET | `/api/users/{username}` | Get a user |
| POST | `/api/users/{username}/entries` | Add an entry |
| GET | `/api/users/{username}/entries?type=TASK` | List entries (type is optional) |
| GET | `/api/users/{username}/entries/{id}` | Get one entry |
| PUT | `/api/users/{username}/entries/{id}` | Update an entry |
| DELETE | `/api/users/{username}/entries/{id}` | Delete an entry |
| GET | `/api/public/{username}/entries?type=PROJECT` | Public entries only (for the portfolio) |
| GET | `/api/public/{username}/profile` | Public profile (about, skills, education, links, highlights) |
| GET / PATCH | `/api/users/{username}/profile` | Read / partly update your profile (only the fields you send change) |
| GET | `/` | The portfolio website |
| POST | `/mcp` | The MCP endpoint Claude talks to |

🔒 Everything under `/api/users/**` and `/mcp` needs the API key. `/`, `/api/public/**`, `/actuator/health` and static files (`/css`, `/js`, `/fonts`, `/images`) are open. Anything not on that list is blocked by default.

---

## 6. Try it yourself (small exercises)

1. Add an `ACHIEVEMENT` with `"extra": {"issuer": "Google", "certificateId": "ABC123"}` and see it come back.
2. Add a new endpoint: `GET /api/users/{username}/entries/stats` that returns how many entries of each type exist. (Hint: add a method to `EntryRepository`, call it from `EntryService`.)
3. Write `V2__add_user_bio.sql` that adds a `bio TEXT` column to `users`, then add the field to `User.java`. Restart and watch Flyway apply it.

## 7. Step 2: the MCP server (what, why, how)

### 7.1 What is MCP, in one minute

**MCP (Model Context Protocol)** is a standard way for an AI like Claude to use outside apps. Your app says: "here is a list of **tools** I have, and here is what each one needs". Claude reads that list, and when you say *"I learned binary search today, log it"*, Claude picks the `add_entry` tool and sends:

```json
{ "type": "LEARNING", "title": "Learned binary search", "tags": ["dsa"], "isPublic": true }
```

Your Java method runs, saves the entry, and returns the result to Claude. That's the whole idea.

**Streamable HTTP** is how the messages travel: plain HTTP POST requests to one URL, `http://localhost:8080/mcp`. That's why it fits inside our existing Spring Boot app with no extra server.

### 7.2 What was added

| File | What it does |
|---|---|
| `pom.xml` | Adds the Spring AI BOM (version **2.0.4**, the line built for Spring Boot 4.1) and `spring-ai-starter-mcp-server-webmvc` |
| `mcp/TalkfolioTools.java` | The 6 tools Claude can use (below) |
| `security/ApiKeyFilter.java` | Blocks any request to `/mcp` or `/api/users/**` without the right key |
| `entry/EntryService.java` | New `setTaskStatus()` method, used by `complete_task` |
| `application.properties` | MCP server name/settings, owner username, API key setting |

**The 6 tools:**

| Tool | What Claude uses it for | Example you'd say |
|---|---|---|
| `add_entry` | Add a project, achievement, learning or task | "Add a task: finish DBMS assignment by Friday" |
| `list_entries` | List entries, filter by type and task status | "What tasks are still pending?" |
| `get_entry` | Show one entry by id | "Show me entry 4" |
| `update_entry` | Change only the fields you mention | "Add the GitHub link to my TalkFolio project" |
| `complete_task` | Mark a task DONE | "I finished the LeetCode task" |
| `delete_entry` | Delete an entry (marked *destructive*, so Claude asks you first) | "Delete the test entry" |

Step 3 added two more (8 in total): `get_profile` and `update_profile` ("Update my CGPA to 8.2"), plus `links`, `highlights` and `featured` options on `add_entry` / `update_entry`.

### 7.3 How a tool works (read `TalkfolioTools.java` alongside this)

```java
@McpTool(name = "complete_task", description = "Mark a TASK as DONE. ...")
public EntryResponse completeTask(@McpToolParam(description = "The task's entry id") Long id) {
    return EntryResponse.from(service.setTaskStatus(owner, id, TaskStatus.DONE));
}
```

1. At startup Spring AI scans for `@McpTool` methods. You'll see `Registered tools: 6` in the log.
2. From the method's parameters it builds a **JSON schema** automatically. `EntryType` becomes `"enum": ["PROJECT", "ACHIEVEMENT", "LEARNING", "TASK"]`, `List<String>` becomes an array, and `required = false` makes a parameter optional.
3. When Claude calls the tool, Spring AI converts the JSON into Java values, calls your method, and turns the return value back into JSON.
4. If your code throws an exception (like `NotFoundException`), Claude gets the message as a tool error, for example `"Entry 999 not found"`, and can explain it to you or try again.

**Why the descriptions matter so much:** Claude never sees your Java code. The tool name, description and parameter descriptions are *all* it knows. A vague description means Claude picks the wrong tool. Writing them is like writing an API doc for a new teammate.

**Why the tools call `EntryService`, not the database:** the same business rules (like "only tasks have a status") apply to Claude, Postman and the website, written once. This is the payoff of the layer design from Step 1.

**Annotations (`readOnlyHint`, `destructiveHint`):** hints for Claude. `list_entries` is read-only (safe to call anytime), `delete_entry` is destructive (Claude should confirm with you first).

### 7.4 The API key, explained gently

**Problem:** once the app is online (Step 3), anyone who finds the URL could add or delete your entries.

**Solution:** a long random secret, the **API key**. Every protected request must carry it. `ApiKeyFilter` checks it *before* the request reaches any controller or tool. Wrong or missing key gives `401 Unauthorized`.

**Three ways to send the key** (the filter accepts all three):
- `Authorization: Bearer <key>` header: the standard way. Use this in Postman and MCP Inspector.
- `X-API-Key: <key>` header: a common alternative.
- `?api_key=<key>` in the URL: needed for claude.ai custom connectors, which only take a URL and can't send custom headers.

**Three good-practice details in the code (interview material):**
1. **The key is never in the code.** It comes from the `TALKFOLIO_API_KEY` environment variable, so it never ends up on GitHub.
2. **Fail fast.** If the variable is missing or shorter than 16 characters, the app refuses to start. You can never deploy without protection by accident.
3. **Constant-time comparison.** `MessageDigest.isEqual()` always checks every byte. A normal `equals()` stops at the first wrong character, and an attacker can measure that tiny time difference to guess the key one character at a time (a *timing attack*).

**Limits of this approach (be honest about it in interviews):** one shared key for one user. A key in a URL can end up in server logs, so treat the URL like a password. In Step 4 this is replaced by **OAuth** (proper login per user), and only this one filter class needs to change.

### 7.5 How to run it on your laptop

**1) Make a random key.** Open PowerShell and run:

```powershell
$b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); ($b | ForEach-Object { $_.ToString("x2") }) -join ""
```

It prints 64 random hex characters. Copy them. Hex is used on purpose: it has no `+`, `/` or `=`, so it is safe inside a URL.

**2) Give the key to the app in IntelliJ.**
- Top menu **Run → Edit Configurations...**
- Pick your run configuration (the Maven `spring-boot:run` one, or `TalkfolioApplication`).
  - Maven configuration: on the **Runner** tab untick *Use project settings* if needed, then find **Environment variables**. In newer versions it's under **Modify options → Environment variables**.
  - Application configuration: the **Environment variables** field is on the main page.
- Add: `TALKFOLIO_API_KEY=<your key>`
- Optional: `TALKFOLIO_USERNAME=anmol` (that's already the default).

**3) Reload Maven** (Maven tool window → 🔄 *Reload All Maven Projects*) so IntelliJ downloads Spring AI, then run. In the log, look for:

```
Registered tools: 6
Started TalkfolioApplication
```

**4) Postman:** re-import `talkfolio.postman_collection.json`, click the collection → **Variables** → set `apiKey` to your key → Save. All requests now send it automatically. Request 10 has no key on purpose and should return `401`.

### 7.6 Testing with MCP Inspector

MCP Inspector is the official testing tool for MCP servers, like Postman but for MCP. It needs **Node.js** (install the LTS version from nodejs.org if `node -v` doesn't work).

```powershell
npx @modelcontextprotocol/inspector
```

It opens in your browser. Then:
1. **Transport:** `Streamable HTTP`
2. **URL:** `http://localhost:8080/mcp`
3. **Authentication / Headers:** add header `Authorization` with value `Bearer <your key>`
4. Click **Connect**, then **Tools → List Tools**. You should see all 6 tools.
5. Click `add_entry`, fill `type = TASK`, `title = Try MCP Inspector`, then **Run Tool**. Then run `list_entries` and `complete_task` with the new id.

Also try the failure cases: connect without the header (expect a 401 error), and call `get_entry` with id `999` (expect "Entry 999 not found").

### 7.7 Exercises for Step 2

1. Add a tool `search_entries(String keyword)` that finds entries whose title contains the keyword. (Hint: `findByUserIdAndTitleContainingIgnoreCase` in the repository.)
2. Add a tool `weekly_summary()` that returns how many entries of each type you added in the last 7 days.
3. Change a tool description to something vague, like `"does stuff"`, and see how MCP Inspector shows it. Imagine Claude trying to pick tools from that list.

## 8. Step 3: tests, security and going live

### 8.1 The automated tests

Run them all from IntelliJ (Maven tool window → *Lifecycle* → `test`) or a terminal: `mvn test`.
**Docker Desktop must be running**, because the tests start their own throwaway PostgreSQL with
[Testcontainers](https://testcontainers.com/). Your local `talkfolio` database is never touched.

| Test class | What it proves |
|---|---|
| `ApiKeyFilterTest` | Key formats, wrong keys, too-short keys refuse to start, which paths are public |
| `PathBypassTest` | 18 disguised URLs (`/mcp;x=1`, `/%6Dcp`...) sent over a raw socket are all blocked |
| `SecurityIntegrationTest` | No key = nothing changes in the database; unknown paths are locked too |
| `EntryApiTest`, `UserApiTest` | Create/read/update/delete, defaults, 19 validation cases, 404s, one user can't touch another's data |
| `PublicApiTest` | Private entries and tasks never appear publicly; the public API is read-only |
| `TalkfolioToolsTest` | Each of the 6 MCP tools, including partial updates and task rules |
| `McpProtocolTest` | A real MCP client connects over HTTP with `?api_key=` (exactly like claude.ai) |
| `HealthEndpointTest`, `ProdProfileTest` | Health checks are public but reveal nothing; production settings load |

GitHub Actions runs the same tests on every push (`.github/workflows/ci.yml`). Render only deploys a commit after they pass.

### 8.2 The security bug the tests found (interview story)

The Step 2 filter compared the **raw URL text** with `"/mcp"`. But `/mcp;x=1` and `/%6Dcp` reach the same
endpoint while not being equal to `"/mcp"` as text, so they skipped the key check completely.

The fix has two parts:
1. **Deny by default.** Every path needs the key except a short allow-list (`/api/public/**`, `/actuator/health/**`, `/error`).
   A forgotten or disguised path now ends up *more* locked, never less.
2. **Check the path the server really routes to** (`getServletPath()`: already decoded and cleaned by Tomcat), not the raw text.

Lesson: in security code, list what is **allowed**, not what is forbidden, and always compare normalised input.

### 8.3 How the live setup fits together

```
 claude.ai ──HTTPS──▶ Render (free, Singapore)  ──SSL──▶  Neon PostgreSQL (free, Singapore)
 visitors  ──HTTPS──▶   Docker: Spring Boot app
 cron-job.org ─every 10 min─▶ /actuator/health/liveness   (keeps Render awake, lets Neon sleep)
 GitHub push ──▶ GitHub Actions (tests) ──pass──▶ Render builds the Dockerfile and deploys
```

- **Secrets** (database password, API key) live only in Render's dashboard as environment variables. Never in Git.
- **Free-tier limits:** Render sleeps after 15 min without traffic and takes about 2 min to wake (we measured ~110 s
  startup at 0.1 CPU), hence the pinger. 750 free hours/month covers one always-on app (a month has at most 744 hours).
  Neon sleeps after 5 min idle and wakes in under a second; the pool closes idle connections so it can sleep.

### 8.4 Deploy checklist (do these in order)

**1. Push the code to GitHub.** In IntelliJ: **Git → Push** (Ctrl+Shift+K). Check that the **Actions** tab on GitHub shows a green ✓.

**2. Create the database on Neon** ([neon.com](https://neon.com), sign up with GitHub, no card).
- *Create project*: name `talkfolio`, Postgres **17**, region **AWS Asia Pacific (Singapore)**.
- Click **Connect**. Turn **Connection pooling OFF** (Flyway needs a direct connection).
- From the connection details note the **host** (`ep-....ap-southeast-1.aws.neon.tech`), **database** (`neondb`), **user** and **password**.
- Your `DB_URL` is: `jdbc:postgresql://<host>/neondb?sslmode=require`

**3. Make a production API key** (different from your laptop one) with the PowerShell command in section 7.5. Keep it in a password manager.

**4. Create the app on Render** ([render.com](https://render.com), sign in with GitHub).
- **New + → Blueprint** → connect the `TalkFolio` repo. Render reads `render.yaml`.
- Fill in the 4 secret values: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `TALKFOLIO_API_KEY` → **Apply**.
- Wait for the build (~5-8 min) and startup (~2 min). Then open `https://<your-app>.onrender.com/actuator/health` → `{"status":"UP"}`.

**5. Create your user once** (PowerShell, replace the two values):
```powershell
$url = "https://<your-app>.onrender.com"; $key = "<your production key>"
Invoke-RestMethod -Method Post "$url/api/users" -Headers @{Authorization="Bearer $key"} -ContentType "application/json" `
  -Body '{"username":"anmol","name":"Anmol Kamalapuri","headline":"B.Tech CSE student | Java backend developer"}'
```
Check: `https://<your-app>.onrender.com/api/public/anmol/entries` returns `[]`.

**6. Keep it awake** ([cron-job.org](https://cron-job.org), free): *Create cronjob* → URL
`https://<your-app>.onrender.com/actuator/health/liveness` → every **10 minutes** → Save.

**7. Connect Claude.** claude.ai → **Settings → Connectors → Add custom connector**:
- Name: `TalkFolio`
- URL: `https://<your-app>.onrender.com/mcp?api_key=<your production key>`
- Leave the OAuth fields empty → **Add**. In a new chat, enable TalkFolio in the tools menu and say:
  *"Add a public PROJECT called TalkFolio: my portfolio that I update by talking to Claude."*
- Check `/api/public/anmol/entries`: your entry is there. 🎉

**Treat the connector URL like a password:** it contains your key. If it ever leaks, make a new key, update it in Render
(Environment → `TALKFOLIO_API_KEY` → Save, which redeploys) and update the connector URL.

### 8.5 If something goes wrong

| Symptom | Likely cause and fix |
|---|---|
| Render log: `Set the TALKFOLIO_API_KEY environment variable` | Key missing or shorter than 16 characters |
| Render log: `Could not resolve placeholder 'DB_URL'` | A database variable is missing in Render → Environment |
| Render log: `password authentication failed` | Wrong `DB_USERNAME`/`DB_PASSWORD`, copy them again from Neon |
| Render log: Flyway hangs or `prepared statement ... already exists` | You used Neon's *pooled* host (has `-pooler` in it). Use the direct host |
| Claude says the connector failed | App was asleep: open `/actuator/health` once, wait 2 min, retry. Check the pinger is on |
| `401` everywhere | Key in the URL doesn't match Render's value exactly (no spaces) |


## 9. The portfolio website (what, why, how)

**What:** `GET /` renders your public profile and public entries as a modern, dark, editorial-style page: hero, highlights, skills marquee, about, selected work, toolkit, education, achievements, learning log and contact.

**Why server-side (Thymeleaf) and not React:** one app, one deploy, nothing extra to host, and search engines see real HTML. Thymeleaf escapes all text, so a `<script>` saved in a title shows as text instead of running.

**How it stays safe:**
- Only `is_public = true` entries are read, through the same service as the public API.
- Links pass `SafeLinks` first: only `http://` and `https://` become clickable (no `javascript:`).
- `SecurityHeadersFilter` sends a strict Content-Security-Policy (only our own scripts, styles and fonts), `X-Frame-Options: DENY`, `nosniff` and more. Fonts are self-hosted, so there are no outside requests.

**How the motion works (plain CSS + JS, no libraries):** IntersectionObserver adds an `in` class when a section scrolls into view, and CSS transitions do the rest. Mouse effects (3D tilt, spotlight, magnetic buttons, cursor ring) only run on mouse devices. Everything is off when the visitor presses **Motion off** or their OS asks for reduced motion.

**Change the look:** all colours are CSS variables at the top of `static/css/portfolio.css` (`--accent`, `--accent-rgb`, `--accent-2`, `--bg`, `--text`, `--text-rgb`).

**Change the content:** just tell Claude, e.g. *"Add a featured project called X with these highlights..."* or *"Update my availability to 'Open to summer 2027 internships'"*. No code, no push.

## Roadmap

- [x] **Step 1:** Spring Boot + PostgreSQL backend
- [x] **Step 2:** MCP server (Spring AI) so Claude can add, update and list entries
- [x] **Step 3:** Tests, security fix, Docker + CI, free deployment, Claude connector, portfolio website
- [ ] **Step 4:** Signup/login and a dashboard for every user
