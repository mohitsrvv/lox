# LOX Playground — Deployment Guide

This package contains a static browser frontend and a Java 17 HTTP backend.
The frontend and backend are deployed separately.

## What is included

- `frontend/` — HTML, CSS and JavaScript playground with Run, Reset, Clear and sample-program controls.
- `backend/` — Java 17 HTTP API and educational tree-walk interpreter subset.
- `backend/Dockerfile` — container build used by Render or another Docker host.
- `frontend/netlify.toml` and `frontend/vercel.json` — static-host configuration.

## Recommended hosting: Netlify + Render

### 1. Upload the project to GitHub

1. Extract this ZIP.
2. Create a new GitHub repository.
3. Upload the `lox-playground` folder and its contents.
4. Keep `frontend` and `backend` as separate folders at the repository root.

### 2. Deploy the Java backend on Render

1. Sign in to Render and choose **New → Web Service**.
2. Connect the GitHub repository.
3. Set **Root Directory** to `backend`.
4. Select **Docker** as the runtime.
5. Deploy the service.
6. Copy the public service URL, for example `https://your-service.onrender.com`.
7. Open `https://your-service.onrender.com/health`. A healthy service returns `{"status":"ok"}`.

The included Dockerfile uses Java 17 and reads the port from the `PORT` environment variable.

### 3. Connect the frontend to the backend

1. Open `frontend/app.js`.
2. Find the `API_URL` constant near the top.
3. Replace `https://YOUR-JAVA-API-URL/api/run` with your Render URL followed by `/api/run`, for example:
   `https://your-service.onrender.com/api/run`
4. Save and push the change to GitHub.

Do not include a trailing slash after `/api/run`.

### 4. Deploy the frontend on Netlify

1. Sign in to Netlify and choose **Add new site → Import an existing project**.
2. Connect the same GitHub repository.
3. Set the **Base directory** to `frontend`.
4. Leave the build command empty.
5. Set the **Publish directory** to `.`.
6. Deploy the site and open the generated public URL.

You can also use Netlify's manual deploy by dragging the contents of the `frontend` folder into its deploy area. If you use manual deploy, make sure the edited `app.js` with your backend URL is included.

## Alternative: Vercel frontend

1. Import the GitHub repository into Vercel.
2. Set the **Root Directory** to `frontend`.
3. Choose **Other** as the framework preset if asked.
4. Leave the build command empty and use `.` as the output directory if the dashboard requests one.
5. Deploy.

The Java backend still needs to run on Render, Railway, Fly.io or another Java/Docker host. Vercel and Netlify are used here for the static frontend.

## Run locally before hosting

From the `backend` folder:

```bash
javac -d out src/main/java/app/Main.java
java -cp out app.Main
```

The API listens on `http://localhost:8080`.

- Health check: `GET http://localhost:8080/health`
- Run program: `POST http://localhost:8080/api/run`
- JSON request: `{"source":"print 1 + 2 * 3;"}`

## Demo language scope — important

The hosted demo currently supports a teaching subset: numbers, strings, booleans, `nil`, variables, assignment, arithmetic, comparison, equality, logical operators, `print`, blocks, `if/else`, `while`, and `//` comments.

It is **not yet the complete jlox implementation** from *Crafting Interpreters*. Do not claim that functions, closures, classes, inheritance or the complete book language are implemented in this demo.

## Public demo safety

The backend includes a source-length limit and a loop-iteration guard for demonstration purposes. The current CORS setting is open for a simple student demo. This is not a hardened public production service; avoid placing secrets or private data in the demo.
