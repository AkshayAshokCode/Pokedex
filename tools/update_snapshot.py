#!/usr/bin/env python3
"""Refreshes the Pokémon index bundled with the app, so a fresh install works offline.

The app updates its own index once a day, so this only needs running before a release.
"""
import json
import pathlib
import urllib.request

FILES = pathlib.Path(__file__).resolve().parent.parent / "shared/src/commonMain/composeResources/files"
query = (FILES / "index.graphql").read_text()
request = urllib.request.Request(
    "https://graphql.pokeapi.co/v1beta2",
    json.dumps({"query": query}).encode(),
    {"content-type": "application/json", "user-agent": "pokedex-snapshot"},
)
with urllib.request.urlopen(request) as response:
    body = json.load(response)
if "errors" in body:
    raise SystemExit(body["errors"])
data = body["data"]
(FILES / "index.json").write_text(json.dumps(body, ensure_ascii=False, separators=(",", ":")))
print(len(data["species"]), "species,", sum(len(s["pokemon"]) for s in data["species"]), "Pokémon including forms")

# The iPhone widget can't read the app's data, so it gets its own short list: [name, first type], in Pokédex order.
species = sorted(data["species"], key=lambda s: s["id"])[:1025]  # 1025 as in Daily, in Play.kt.
daily = [[s["names"][0]["name"], next(p for p in s["pokemon"] if p["main"])["types"][0]["type"]["name"]] for s in species]
WIDGET = FILES.parents[4] / "iosApp/Widget"
(WIDGET / "daily.json").write_text(json.dumps(daily, ensure_ascii=False, separators=(",", ":")))
