from datetime import datetime, timezone
from zoneinfo import ZoneInfo
from typing import Optional
import asyncio
import time

import httpx
from fastapi import FastAPI, HTTPException, Query
from fastapi.middleware.cors import CORSMiddleware

app = FastAPI(title="PINDU Sports Data Service", version="0.1.0",
              description="Independent data gateway for the PINDU Android app.")
app.add_middleware(
    CORSMiddleware, allow_origins=["*"], allow_methods=["GET"], allow_headers=["*"]
)

PROVIDER = "https://live2sport.com/api/v1/matches"
SPORT_MAP = {
    "football": "soccer",
    "basketball": "basketball",
    "volleyball": "volleyball",
    "golf": "golf",
    "cricket": "cricket",
    "tennis": "tennis",
}
_cache = {}
_cache_lock = asyncio.Lock()
CACHE_SECONDS = 60

def _first(d, *keys):
    for key in keys:
        value = d.get(key)
        if value not in (None, ""):
            return value
    return None

def normalize_match(m: dict, sport: str) -> dict:
    odds = m.get("market_odds") or {}
    forecast = m.get("forecast") or {}
    score = m.get("score") or {}
    return {
        "id": str(_first(m, "id", "match_id", "slug") or ""),
        "sport": sport,
        "league": _first(m, "league", "tournament", "competition") or "Competition not supplied",
        "home": _first(m, "home_team", "home", "participant_home") or "Home team unavailable",
        "away": _first(m, "away_team", "away", "participant_away") or "Away team unavailable",
        "kickoffUtc": _first(m, "kickoff_utc", "start_time", "date"),
        "status": _first(m, "status") or "unknown",
        "score": score.get("live") or score.get("final"),
        "liveDetail": _first(score, "live_period", "live_detail"),
        "odds": {
            "home": odds.get("home"),
            "draw": odds.get("draw"),
            "away": odds.get("away"),
            "source": "Provider consensus (not verified betPawa odds)" if odds else None
        } if odds else None,
        "providerForecast": {
            "pick": _first(forecast, "model_pick"),
            "probabilityPct": _first(forecast, "model_prob_pct"),
            "predictedScore": _first(forecast, "predicted_score"),
            "label": "Provider model forecast — not a guaranteed probability"
        } if forecast else None,
        "venue": _first(m, "venue"),
        "source": "Live2Sport",
    }

@app.get("/health")
async def health():
    return {"ok": True, "service": "PINDU Sports Data Service", "version": "0.1.0"}

@app.get("/api/sports")
async def sports():
    return {"sports": list(SPORT_MAP.keys()), "timezone": "Africa/Lusaka"}

@app.get("/api/matches")
async def matches(
    sport: str = Query("football"),
    status: Optional[str] = Query("prematch"),
    limit: int = Query(100, ge=1, le=250),
):
    sport = sport.lower().strip()
    if sport not in SPORT_MAP:
        raise HTTPException(status_code=400, detail="Unsupported sport. Choose football, basketball, volleyball, golf, cricket or tennis.")
    cache_key = (sport, status, limit)
    now = time.monotonic()
    async with _cache_lock:
        cached = _cache.get(cache_key)
        if cached and now - cached["at"] < CACHE_SECONDS:
            return {**cached["data"], "cached": True}

    # Provider's date parameter is America/New_York calendar date.
    date_et = datetime.now(ZoneInfo("America/New_York")).date().isoformat()
    params = {"sport": SPORT_MAP[sport], "date": date_et, "limit": limit}
    if status and status != "all":
        params["status"] = status

    try:
        async with httpx.AsyncClient(timeout=20.0, headers={"User-Agent": "PINDU-Sports-Scanner/0.1"}) as client:
            response = await client.get(PROVIDER, params=params)
            response.raise_for_status()
            payload = response.json()
    except (httpx.HTTPError, ValueError) as exc:
        raise HTTPException(status_code=502, detail=f"Sports data provider unavailable: {type(exc).__name__}") from exc

    raw = payload.get("matches", []) if isinstance(payload, dict) else []
    normalized = [normalize_match(m, sport) for m in raw if isinstance(m, dict)]
    result = {
        "sport": sport,
        "timezone": "Africa/Lusaka",
        "providerDate": date_et,
        "provider": "Live2Sport",
        "providerNotice": "Provider consensus odds are not verified betPawa Zambia prices. Missing values are intentionally left blank.",
        "updatedAtUtc": datetime.now(timezone.utc).isoformat(),
        "count": len(normalized),
        "matches": normalized,
        "cached": False,
    }
    async with _cache_lock:
        _cache[cache_key] = {"at": time.monotonic(), "data": result}
    return result
