import SwiftUI
import WidgetKit

/// The Pokémon of the day. Tapping it opens the app, ready to catch it.
@main
struct DailyWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "daily", provider: DailyProvider()) { DailyView(entry: $0) }
            .configurationDisplayName("Pokémon of the day")
            .description("A new Pokémon every day. Tap to catch it.")
            .supportedFamilies([.systemSmall, .systemMedium])
    }
}

struct DailyEntry: TimelineEntry {
    let date: Date
    let id: Int
    let name: String
    let type: String
    var image: UIImage?

    init(date: Date) {
        self.date = date
        // The same sum as Daily in Play.kt, so the app and the widget agree.
        let seconds = Int(date.timeIntervalSince1970.rounded(.down)) + TimeZone.current.secondsFromGMT(for: date)
        let day = Int((Double(seconds) / 86_400).rounded(.down))
        id = (day * 577) % 1025 + 1
        let pokemon = DailyEntry.all.indices.contains(id - 1) ? DailyEntry.all[id - 1] : ["Pokémon", "normal"]
        name = pokemon[0]
        type = pokemon[1]
    }

    /// Name and first type, in Pokédex order.
    private static let all: [[String]] = {
        guard let url = Bundle.main.url(forResource: "daily", withExtension: "json"),
              let data = try? Data(contentsOf: url) else { return [] }
        return (try? JSONDecoder().decode([[String]].self, from: data)) ?? []
    }()
}

struct DailyProvider: TimelineProvider {
    func placeholder(in context: Context) -> DailyEntry { DailyEntry(date: Date()) }

    func getSnapshot(in context: Context, completion: @escaping (DailyEntry) -> Void) {
        Task { completion(await load()) }
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<DailyEntry>) -> Void) {
        Task {
            let entry = await load()
            let midnight = Calendar.current.startOfDay(for: Date()).addingTimeInterval(86_400 + 60)
            // Without its picture (no internet), try again sooner.
            let next = entry.image == nil ? min(midnight, Date().addingTimeInterval(30 * 60)) : midnight
            completion(Timeline(entries: [entry], policy: .after(next)))
        }
    }

    private func load() async -> DailyEntry {
        var entry = DailyEntry(date: Date())
        let path = "sprites/pokemon/other/official-artwork/\(entry.id).png"
        for base in ["https://raw.githubusercontent.com/PokeAPI/sprites/master/", "https://cdn.jsdelivr.net/gh/PokeAPI/sprites@master/"] {
            guard let url = URL(string: base + path),
                  let (data, response) = try? await URLSession.shared.data(from: url),
                  (response as? HTTPURLResponse)?.statusCode == 200,
                  let image = UIImage(data: data) else { continue }
            entry.image = image
            break
        }
        return entry
    }
}

struct DailyView: View {
    let entry: DailyEntry
    @Environment(\.widgetFamily) private var family

    var body: some View {
        Group {
            if family == .systemMedium {
                HStack {
                    title
                    Spacer()
                    picture
                }
            } else {
                VStack(alignment: .leading, spacing: 2) {
                    picture.frame(maxWidth: .infinity)
                    title
                }
            }
        }
        .foregroundColor(Color(red: 0.09, green: 0.09, blue: 0.11))
        .widgetURL(URL(string: "pokedex://daily"))
        .background(for: entry.type)
    }

    private var title: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("Today").font(.caption2.weight(.semibold)).opacity(0.7)
            Text(entry.name).font(.headline.weight(.black)).lineLimit(1).minimumScaleFactor(0.6)
            if family == .systemMedium { Text("Tap to catch it").font(.caption).padding(.top, 4) }
        }
    }

    @ViewBuilder private var picture: some View {
        if let image = entry.image {
            Image(uiImage: image).resizable().scaledToFit()
        } else {
            Image(systemName: "questionmark").font(.largeTitle).frame(maxHeight: .infinity)
        }
    }
}

private extension View {
    @ViewBuilder func background(for type: String) -> some View {
        let color = typeColors[type] ?? 0x9FA19F
        let tint = Color(
            red: Double(color >> 16 & 0xFF) / 255, green: Double(color >> 8 & 0xFF) / 255, blue: Double(color & 0xFF) / 255
        )
        let gradient = LinearGradient(colors: [tint.opacity(0.75), tint.opacity(0.35)], startPoint: .topLeading, endPoint: .bottomTrailing)
        if #available(iOS 17, *) {
            containerBackground(for: .widget) { ZStack { Color.white; gradient } }
        } else {
            padding().background(gradient).background(Color.white)
        }
    }
}

/// As in Theme.kt.
private let typeColors: [String: Int] = [
    "normal": 0x9FA19F, "fire": 0xF2703A, "water": 0x3F8BE0, "electric": 0xF7C62F, "grass": 0x4FB054, "ice": 0x63CBC3,
    "fighting": 0xD03E5C, "poison": 0xA45BC9, "ground": 0xCB7A41, "flying": 0x86A6E6, "psychic": 0xF2667A, "bug": 0x93B52B,
    "rock": 0xB9A873, "ghost": 0x6A5FAE, "dragon": 0x3B62CF, "dark": 0x5B5262, "steel": 0x5B92A8, "fairy": 0xE98BDD,
]
