# Deploying NiyamAtlas

The project has two parts that deploy separately:

| Part | What it is | Where it can go |
| --- | --- | --- |
| Frontend (`frontend/`) | Static HTML, CSS and JavaScript | Vercel (or any static host) |
| Backend (`backend/`) | A Java server that stays running | A host that runs Docker containers, such as Render, Railway or Fly.io |

Vercel cannot run the backend. It runs short-lived functions, while this app keeps a background job and open database connections running.

Do the steps in this order, because each one gives you a value the next one needs.

## 1. Create the hosted MySQL database

Use any managed MySQL (for example Aiven, Railway or PlanetScale-compatible hosts). Create an empty database and note the host, port, database name, user and password. Most hosts also give a connection string. Check each provider's current free-tier limits.

If the host requires SSL, build a JDBC URL like this and use it as `DB_URL`:

```
jdbc:mysql://HOST:PORT/DBNAME?sslMode=REQUIRED
```

The tables are created automatically the first time the backend starts.

## 2. Create the hosted Redis

Use a managed Redis (for example Upstash). From its dashboard, copy the host, port and password. Hosted Redis normally requires TLS, so set `REDIS_SSL=true`.

## 3. Deploy the backend

On Render (other Docker hosts are similar):

1. Create a new **Web Service** from your GitHub repository.
2. Set **Root Directory** to `backend` and **Runtime** to Docker. It uses `backend/Dockerfile`.
3. Set the health check path to `/api/health`.
4. Add these environment variables:

| Variable | Value |
| --- | --- |
| `JWT_SECRET` | A random string of 32+ characters (`openssl rand -base64 48`) |
| `DB_URL` | The JDBC URL from step 1 |
| `DB_USER`, `DB_PASSWORD` | From step 1 |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | From step 2 |
| `REDIS_SSL` | `true` |
| `CORS_ALLOWED_ORIGINS` | Fill in after step 4 (your Vercel address) |

5. Deploy. When it is live, open `https://YOUR-BACKEND/api/health`. It should return `{"status":"UP"}`.

Free tiers often put idle services to sleep, so the first request after a break can take up to a minute.

## 4. Deploy the frontend on Vercel

1. Open `frontend/js/config.js` and set the backend address (it must end in `/api`):

   ```js
   window.NIYAM_CONFIG = { API_BASE_URL: "https://YOUR-BACKEND/api" };
   ```

2. Commit and push.
3. In Vercel, import the repository and set:
   - **Root Directory:** `frontend`
   - **Framework Preset:** Other
   - **Build Command:** leave empty
   - **Output Directory:** leave empty (or `.`)
4. Deploy and note the address, for example `https://niyamatlas.vercel.app`.

## 5. Allow the frontend to call the backend

Go back to the backend's environment variables and set `CORS_ALLOWED_ORIGINS` to the exact Vercel address with no trailing slash. To also allow Vercel preview deployments, add a second entry such as `https://*.vercel.app`. Separate entries with commas, then redeploy the backend.

## 6. First sign-in

Open the Vercel address and choose **Create account**. The first account becomes the administrator. Promote other people on the **Team** page.

Only set `DEMO_PASSWORD` if you want the sample users and incidents. Leave it unset for real use.

## Troubleshooting

| Symptom | Likely cause |
| --- | --- |
| "Can't reach the server" on the sign-in page | Wrong `API_BASE_URL` in `config.js`, or the backend is asleep or down |
| Browser console shows a CORS error | `CORS_ALLOWED_ORIGINS` is missing the exact Vercel address |
| Backend crashes on start with a JWT message | `JWT_SECRET` is missing or shorter than 32 characters |
| Backend cannot connect to the database | Check `DB_URL`, the user and password, and that the host allows your backend's address |
| Every request returns 401 after sign-in | The backend cannot reach Redis (check `REDIS_*` and `REDIS_SSL`) |
