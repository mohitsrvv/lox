# LOX Playground — deployment package

This package contains a responsive browser playground and a Java 17 HTTP API.
See `DEPLOYMENT_GUIDE.md` for step-by-step GitHub, Render, Netlify and Vercel setup.

Quick summary:
- Deploy `backend/` as a Docker web service on Render (or another Java/Docker host).
- Set `frontend/app.js` API_URL to the backend's public `/api/run` endpoint.
- Deploy `frontend/` as a static site on Netlify or Vercel.

The current browser demo supports an educational Lox subset: arithmetic, strings, booleans,
nil, variables, assignment, comparison, logical operators, print, blocks, if/else, while,
and comments. It is not the complete jlox implementation from the book.
