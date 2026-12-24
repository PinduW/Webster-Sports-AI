# PINDU Sports AI Scanner — Android + independent data service

This is the first free-first starter release. It is a native Android app project plus a separate FastAPI data service. It is **not yet a compiled APK**.

## Included
- Android app with football, basketball, volleyball, golf, cricket and tennis filters.
- Separate backend service; the phone talks to this service, not to ChatGPT.
- Live2Sport public feed adapter for fixtures, status, results and whatever consensus odds/forecasts the provider returns.
- Zambia time display (Africa/Lusaka).
- No automatic bet placement.
- Conservative handling of missing odds/data; the app does not invent betPawa prices or promise 90% probabilities.
- GitHub Actions workflow to build a debug APK in the cloud.

## Important data limitations
The initial feed is Live2Sport's public API. Its published terms describe free access for personal sports statistics, academic projects and private non-commercial archiving, with gentle polling (no more than one request every 5 seconds) and caching. Check its current terms before publishing or distributing this app. The feed's aggregated market odds are **not guaranteed to be betPawa Zambia odds**. Golf coverage and match-level statistics can vary by competition. The app labels feed odds as consensus/provider odds and never labels them betPawa odds.

The provider says its public endpoint is cached for 60 seconds and supports a rolling date window. The backend caches for 60 seconds and avoids aggressive polling.

## 1. Run the backend locally
Python 3.11+:

```bash
cd backend
python -m venv .venv
# Windows: .venv\Scripts\activate
# macOS/Linux: source .venv/bin/activate
pip install -r requirements.txt
uvicorn main:app --host 0.0.0.0 --port 8000
```

Test: `http://127.0.0.1:8000/health` and `http://127.0.0.1:8000/api/matches?sport=football`

For a phone on the same Wi-Fi, use your computer's LAN IP (for example `http://192.168.1.20:8000`) as the service URL in the app. Android blocks cleartext HTTP by default in production; the starter allows HTTP for local testing. Use HTTPS for an internet deployment.

## 2. Deploy the backend
Create a free web service on a provider that supports Python/FastAPI (for example Render's free web service, subject to its current limits). Set:
- Root directory: `backend`
- Build command: `pip install -r requirements.txt`
- Start command: `uvicorn main:app --host 0.0.0.0 --port $PORT`

Copy the HTTPS service URL.

Free hosting may sleep when idle, have cold starts, or change its free-tier terms. A continuously available service may eventually require paid hosting; no payment is needed to test locally.

## 3. Build the Android APK in GitHub Actions
1. Create a GitHub repository and upload the contents of this project.
2. Open **Actions** and run **Build Android APK** (or push to the main branch).
3. Download the `pindu-debug-apk` artifact from the completed workflow.
4. Install it on the Samsung Galaxy A06. Android may ask you to allow installation from that source.
5. In the app, enter the HTTPS backend URL and tap **Save & refresh**.

This creates a debug APK for testing, not a Play Store release. A signed release build needs a private signing key and a separate release workflow.

## 4. Configure the app
The app remembers the backend URL on the phone. Default is `https://YOUR-BACKEND-URL`. Replace it with your deployed HTTPS URL.

## What is deliberately not claimed
- No guaranteed 90% win rate.
- No claim that provider consensus prices are betPawa prices.
- No bet placement, wallet access, or bookmaker login.
- No picks are presented when the feed has no usable data.
- A probability is shown only when the provider supplies a model probability; it is identified as a provider forecast, not an independently validated PINDU probability.

## Next development stage
Add an independently tested prediction model, verified betPawa Zambia odds integration (only if a lawful/usable feed exists), match-history tracking and notifications. Paper-test first.
