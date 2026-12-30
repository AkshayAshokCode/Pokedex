# Pokédex
Gotta Catch 'Em All

![A Poké Ball on a pile of Pokémon cards](pokedex_image.jpeg)

Every Pokémon and form, on iPhone and Android, from one Compose Multiplatform codebase. Data and artwork come from [PokeAPI](https://pokeapi.co).

## What it does

- **Pokédex:** all 1,025 Pokémon plus Mega, Gigantamax, regional and other forms. Search by name or number, filter by generation, type or group, and sort by any stat.
- **Latest:** what each recent game added, newest first.
- **Details:** Pokédex entries, abilities, base stats, damage taken by type, level 100 ranges, evolutions and how they happen, and moves. Swipe sideways for the next Pokémon.
- **Artwork:** official art, shiny art and 3D renders, full screen with zoom.
- **Cries:** tap a Pokémon to hear it. It bounces and the phone vibrates in time. *Retro* plays the older game sounds (up to Gen 5), and the speaker button mutes.
- **Living artwork:** it breathes, tilts with the phone, and has effects for its type. Shiny art arrives with a burst of stars.
- **Play:** catch the Pokémon of the day or a wild one by flicking a ball, and fill your collection. Or guess Pokémon from the silhouette, or from the cry alone.
- **Camera:** place a Pokémon in your room, then drag, pinch and take a photo.
- **GO:** Max CP, stats, best raid moves and shiny availability in Pokémon GO.
- **Widget:** the Pokémon of the day on your Home Screen.
- **Favourites:** tap the heart, or hold a card.
- **Offline:** the full list and base stats ship with the app. Details, artwork, cries and GO pages are saved once you have opened them, until the phone needs the space.

New Pokémon appear by themselves: the app checks PokeAPI once a day.

## Run it

**Android:** open the folder in Android Studio and run `androidApp`, or:

```bash
./gradlew :androidApp:installDebug
```

**iPhone simulator:** open `iosApp/Pokedex.xcodeproj` in Xcode and press Run.

**Your own iPhone:** first create `iosApp/Configuration/Local.xcconfig` (git-ignored) with your Apple team ID:

```
DEVELOPMENT_TEAM = ABCDE12345
```

The app and its widget are both signed with that team.

**Tests:**

```bash
./gradlew :shared:testAndroidHostTest :shared:iosSimulatorArm64Test
```

## How it's built

| Part | What's there |
|---|---|
| `shared/` | Everything: `data` (Ktor, Room, repository), `domain` (type chart, filters, evolutions) and `ui` (Compose) |
| `androidApp/`, `iosApp/` | Thin shells that show the shared UI |
| `shared/src/commonMain/composeResources/files/` | The GraphQL queries, and the bundled index |
| `tools/` | `update_snapshot.py` refreshes the bundled index; `make_ios_icon.swift` draws the icon |

The Xcode project is generated from `iosApp/project.yml`. After changing that file, run `xcodegen` in `iosApp/`.

## Credits

- Data and artwork: [PokeAPI](https://pokeapi.co)
- Cries: [PokeAPI/cries](https://github.com/PokeAPI/cries)
- Pokémon GO data, unofficial: [pokemon-go-api](https://github.com/pokemon-go-api/pokemon-go-api) and [PoGo API](https://pogoapi.net)
- Sound decoding on iPhone: [stb_vorbis](https://github.com/nothings/stb) by Sean Barrett, public domain or MIT
- The card-to-detail artwork transition was inspired by [skydoves/pokedex-kmp](https://github.com/skydoves/pokedex-kmp). No code was copied.

---

A personal fan project. Pokémon and its artwork belong to Nintendo, Game Freak, Creatures and The Pokémon Company.
