# LOX Java API

A small Java 17 HTTP API wrapping the educational tree-walk interpreter in `Main.java`.

## Run locally
```bash
cd backend
javac -d out src/main/java/app/Main.java
java -cp out app.Main
```
The API listens on `http://localhost:8080`. Health check: `/health`.
POST JSON to `/api/run`: `{"source":"print 1 + 2;"}`.

## Current demo language subset
Numbers, strings, booleans, `nil`, `var`, assignment, arithmetic, comparison,
equality, `and`/`or`, `print`, blocks, `if`/`else`, `while`, and `//` comments.
This is an educational subset, not the complete jlox implementation from the book.
A 10,000-iteration guard prevents accidental infinite loops in the public demo.
