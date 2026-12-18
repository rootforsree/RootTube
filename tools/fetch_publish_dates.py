#!/usr/bin/env python3
"""Fetch real YouTube publish dates for HackerTube catalog via InnerTube
player endpoint microformat.publishDate. Cache: tools/publish_dates.json
{vid: "YYYY-MM-DD"}; reruns only fetch missing. CI never runs this."""
import json, os, sys, time, urllib.request, urllib.error
from concurrent.futures import ThreadPoolExecutor, as_completed

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSET = os.path.join(ROOT, "smarttubetv/src/main/assets/hackertube_videos.json")
CACHE = os.path.join(ROOT, "tools/publish_dates.json")

def fetch(vid):
    body = json.dumps({"context": {"client": {"clientName": "WEB",
        "clientVersion": "2.20241201.00.00", "hl": "en", "gl": "US"}},
        "videoId": vid}).encode()
    for attempt in range(3):
        try:
            req = urllib.request.Request(
                "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
                data=body, headers={"Content-Type": "application/json",
                "User-Agent": "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36"})
            with urllib.request.urlopen(req, timeout=25) as r:
                d = json.load(r)
            mf = d.get("microformat", {}).get("playerMicroformatRenderer", {})
            date = mf.get("publishDate") or mf.get("uploadDate") or ""
            return vid, date[:10] if len(date) >= 10 else ""
        except Exception:
            time.sleep(1.5 * (attempt + 1))
    return vid, ""

def main():
    catalog = json.load(open(ASSET))
    cache = json.load(open(CACHE)) if os.path.exists(CACHE) else {}
    todo = [e["v"] for e in catalog if not cache.get(e["v"])]
    print(f"catalog {len(catalog)} cached {len(catalog)-len(todo)} todo {len(todo)}", flush=True)
    done = 0
    with ThreadPoolExecutor(max_workers=24) as ex:
        futs = [ex.submit(fetch, v) for v in todo]
        for f in as_completed(futs):
            vid, date = f.result()
            if date:
                cache[vid] = date
            done += 1
            if done % 500 == 0:
                json.dump(cache, open(CACHE, "w"), sort_keys=True)
                print(f"{done}/{len(todo)} cached_total {len(cache)}", flush=True)
    json.dump(cache, open(CACHE, "w"), sort_keys=True)
    missing = [e["v"] for e in catalog if not cache.get(e["v"])]
    print(f"done coverage {len(catalog)-len(missing)}/{len(catalog)} missing {len(missing)}")
    print("missing sample", missing[:20])

if __name__ == "__main__":
    main()
