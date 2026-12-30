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
