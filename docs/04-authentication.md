# 4. Authentication

## 4.1 Two words that sound the same

| Word | Question | Failure code |
|---|---|---|
| **Authentication** | Who are you? | 401 Unauthorized |
| **Authorization** | Are you allowed to do this? | 403 Forbidden |

At an airport, showing your passport is authentication. Your boarding pass, which lets you onto one flight only, is authorization.

## 4.2 What TalkFolio has today: one API key

An **API key** is one long secret. Whoever sends it is treated as the owner.

| Caller | Needs the key? | Can do |
|---|---|---|
| Visitor | No | Read public entries and the public profile |
| Claude, through `/mcp` | Yes | Everything the MCP tools offer, for the owner only |
| REST client, through `/api/users` | Yes | Read and change any user's data |

What protects it:

- **Deny by default:** every path needs the key unless it is on a short public list.
- **No key, no start:** the app refuses to start if the key is missing or shorter than 16 characters.
- **Constant-time comparison:** response time does not reveal how much of a guess was correct.
- **Kept out of Git:** the key comes from an environment variable.

The flowchart is in [section 3.1](03-flowcharts.md#31-flowchart-may-this-request-enter).

## 4.3 What is missing

- The key identifies a program, not a person. There is no signup, login or logout.
- One key opens every user's data, so it is safe only while there is one owner.
- Claude's connector sends the key inside the URL, and URLs can end up in logs.
- Nothing limits repeated wrong guesses. A long random key makes guessing impractical, but a human password would need a limit.

## 4.4 The common ways to authenticate

| Method | How it works | Good for |
|---|---|---|
| API key | The program sends one long secret | Program to program |
| Session login | The server checks your password, remembers you, and gives the browser a cookie | Websites rendered by the server, like this one |
| JWT | The server gives a signed token, and the client sends it with each request | Mobile apps and separate frontends |
| OAuth 2 | You approve access without sharing your password with the app | "Sign in with Google", or letting Claude act for a user |

Passwords are never stored as text. They are stored as a slow one-way **hash**, for example with BCrypt.
At login the server hashes what you typed and compares the results.

## 4.5 Status

Only the API key in section 4.2 is built. Login for people is planned, and this page will be updated when it is added.
