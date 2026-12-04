# Architecture

The first increment is a single-process, local-first application. `apps/api/ue/core.py` owns SQLite persistence and reusable engineering operations. `server.py` exposes the HTTP API and serves `apps/web`. The browser UI calls the same-origin JSON routes. SQLite is initialized with idempotent `CREATE TABLE IF NOT EXISTS` statements; formal migrations are deferred.

Uploads are bounded and analyzed in memory. ZIP directory entries are inspected without extracting files. Project paths are resolved beneath a configured workspace. Python execution requires an explicit approval boolean and is logged; process timeout and clean environment do not constitute a security sandbox.

Provider credentials are detected through environment variables only. No model request is currently made. Modules planned in the master specification are not inferred to exist merely from names or dashboard divisions.
