import SwiftUI
import WidgetKit

// Widgetene til Life. De regner ut alt selv fra fødselsdatoen appen har lagret.

private enum LifeStyle {
    static let background = Color(hex: "#17140F")
    static let left = Color(hex: "#8CD47E")
    static let now = Color(hex: "#F4A259")
    static let accent = Color(hex: "#9B8CE8")
    static let lived = Color.white.opacity(0.18)
}

/// Tallene for én dag.
struct LifeDay {
    let birth: Date
    let today: Date
    /// Klokkeslettet tallene gjelder for. Bare året regnes finere enn hele dager.
    var now = Date.now

    private static var calendar: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .current
        return calendar
    }

    private func days(_ from: Date, _ to: Date) -> Int {
        Self.calendar.dateComponents([.day], from: from, to: to).day ?? 0
    }

    private func adding(_ component: Calendar.Component, _ value: Int, to date: Date) -> Date {
        Self.calendar.date(byAdding: component, value: value, to: date) ?? date
    }

    var totalDays: Int { max(1, days(birth, adding(.year, 80, to: birth))) }
    var livedDays: Int { min(max(0, days(birth, today)), totalDays) }
    var fraction: Double { Double(livedDays) / Double(totalDays) }
    var percentText: String { String(format: "%.2f%%", fraction * 100) }

    var nextPercent: Int { min(100, livedDays * 100 / totalDays + 1) }
    var daysToNextPercent: Int { max(0, (nextPercent * totalDays + 99) / 100 - livedDays) }

    var livedMonths: Int {
        min(960, max(0, Self.calendar.dateComponents([.month], from: birth, to: today).month ?? 0))
    }

    var year: Int { Self.calendar.component(.year, from: today) }

    private var yearStart: Date { Self.calendar.date(from: DateComponents(year: year, month: 1, day: 1)) ?? today }
    private var yearEnd: Date { adding(.year, 1, to: yearStart) }

    var yearFraction: Double {
        min(1, max(0, now.timeIntervalSince(yearStart) / max(1, yearEnd.timeIntervalSince(yearStart))))
    }
    var yearPercentText: String { String(format: "%.2f%%", yearFraction * 100) }
    var daysLeftInYear: Int { days(today, yearEnd) }

    /// Alderen man fyller neste gang, i dag medregnet.
    var nextAge: Int {
        var age = max(1, year - Self.calendar.component(.year, from: birth))
        while adding(.year, age, to: birth) < today { age += 1 }
        return age
    }

    var daysToBirthday: Int { days(today, adding(.year, nextAge, to: birth)) }

    /// Hvor langt det er fra forrige bursdag til neste.
    var birthdayProgress: Double {
        let previous = adding(.year, nextAge - 1, to: birth)
        let next = adding(.year, nextAge, to: birth)
        return 1 - Double(daysToBirthday) / Double(max(1, days(previous, next)))
    }

    static func startOfDay(_ date: Date) -> Date { calendar.startOfDay(for: date) }

    static func startOfHour(_ date: Date) -> Date { calendar.dateInterval(of: .hour, for: date)?.start ?? date }

    static func day(after start: Date, _ offset: Int) -> Date {
        calendar.date(byAdding: .day, value: offset, to: start) ?? start
    }

    static func date(_ text: String) -> Date? {
        let parts = text.split(separator: "-").compactMap { Int($0) }
        guard parts.count == 3 else { return nil }
        return calendar.date(from: DateComponents(year: parts[0], month: parts[1], day: parts[2]))
    }
}

struct LifeEntry: TimelineEntry {
    let date: Date
    /// `nil` til fødselsdatoen er lagt inn.
    let day: LifeDay?
}

struct LifeProvider: TimelineProvider {
    /// Én oppføring i timen i stedet for én om dagen.
    var hourly = false

    private var sample: LifeEntry {
        let today = LifeDay.startOfDay(.now)
        return LifeEntry(date: .now, day: LifeDay(birth: LifeDay.date("1998-03-20") ?? today, today: today))
    }

    private var birth: Date? { LifeWidgetData.load().flatMap { LifeDay.date($0.birth) } }

    func placeholder(in context: Context) -> LifeEntry { sample }

    func getSnapshot(in context: Context, completion: @escaping (LifeEntry) -> Void) {
        if let birth {
            completion(LifeEntry(date: .now, day: LifeDay(birth: birth, today: LifeDay.startOfDay(.now))))
        } else {
            completion(context.isPreview ? sample : LifeEntry(date: .now, day: nil))
        }
    }

    /// Én oppføring for hver dag to uker fram, så tallene skifter ved midnatt.
    /// Med `hourly` blir det én for hver time tre dager fram.
    func getTimeline(in context: Context, completion: @escaping (Timeline<LifeEntry>) -> Void) {
        let start = LifeDay.startOfDay(.now)
        let birth = birth
        let hour = LifeDay.startOfHour(.now)
        let dates = hourly
            ? (0..<72).map { hour.addingTimeInterval(Double($0) * 3600) }
            : (0..<14).map { LifeDay.day(after: start, $0) }
        let entries = dates.map { date -> LifeEntry in
            let today = LifeDay.startOfDay(date)
            return LifeEntry(date: date, day: birth.map { LifeDay(birth: $0, today: today, now: date) })
        }
        completion(Timeline(entries: entries, policy: .atEnd))
    }
}

/// Det alle Life-widgetene har felles: bakgrunn, lenke og beskjeden når datoen mangler.
private struct LifeContainer<Content: View>: View {
    let entry: LifeEntry
    @ViewBuilder let content: (LifeDay) -> Content

    var body: some View {
        Group {
            if let day = entry.day {
                content(day)
            } else {
                Text("Open Life to add your birth date")
                    .font(.system(size: 12, weight: .semibold))
                    .multilineTextAlignment(.center)
                    .minimumScaleFactor(0.6)
            }
        }
        .foregroundStyle(.white)
        .containerBackground(for: .widget) { LifeStyle.background }
        .widgetURL(URL(string: "salat://life"))
    }
}

private struct LifeRing<Center: View>: View {
    let fraction: Double
    let color: Color
    @ViewBuilder let center: () -> Center

    var body: some View {
        ZStack {
            Circle().stroke(LifeStyle.lived, lineWidth: 9)
            Circle()
                .trim(from: 0, to: fraction)
                .stroke(color, style: StrokeStyle(lineWidth: 9, lineCap: .round))
                .rotationEffect(.degrees(-90))
            center()
        }
        .padding(4.5)
    }
}

// MARK: Livet i ruter

private struct LifeGridView: View {
    let day: LifeDay

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("LIFE IN MONTHS")
                    .font(.system(size: 10, weight: .bold))
                    .tracking(0.8)
                    .opacity(0.7)
                Spacer()
                Text("\(960 - day.livedMonths) left")
                    .font(.system(size: 12, weight: .bold, design: .rounded))
            }
            Canvas { context, size in
                let total = 960
                let columns = Int((Double(total) * Double(size.width / max(1, size.height))).squareRoot().rounded(.up))
                let rows = (total + columns - 1) / max(1, columns)
                let cell = min(size.width / CGFloat(columns), size.height / CGFloat(rows))
                let left = (size.width - cell * CGFloat(columns)) / 2
                for index in 0..<total {
                    let rect = CGRect(
                        x: left + CGFloat(index % columns) * cell,
                        y: CGFloat(index / columns) * cell,
                        width: cell * 0.78,
                        height: cell * 0.78
                    )
                    let color = index < day.livedMonths ? LifeStyle.lived : index == day.livedMonths ? LifeStyle.now : LifeStyle.left
                    context.fill(Path(roundedRect: rect, cornerRadius: cell * 0.2), with: .color(color))
                }
            }
        }
    }
}

struct LifeGridWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: WidgetKind.lifeGrid, provider: LifeProvider()) { entry in
            LifeContainer(entry: entry) { LifeGridView(day: $0) }
        }
        .configurationDisplayName("Life: Grid")
        .description("One square for every month until you turn 80.")
        .supportedFamilies([.systemMedium, .systemLarge])
    }
}

// MARK: Prosent

private struct LifePercentView: View {
    let day: LifeDay
    @Environment(\.widgetFamily) private var family

    private var next: String {
        "\(day.nextPercent)% in \(day.daysToNextPercent) days"
    }

    var body: some View {
        switch family {
        case .accessoryCircular:
            Gauge(value: day.fraction) {
                Text("Life")
            } currentValueLabel: {
                Text("\(Int(day.fraction * 100))%")
            }
            .gaugeStyle(.accessoryCircular)
        case .accessoryRectangular:
            VStack(alignment: .leading, spacing: 2) {
                Text("\(day.percentText) lived")
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .widgetAccentable()
                Gauge(value: day.fraction) { EmptyView() }
                    .gaugeStyle(.accessoryLinearCapacity)
                Text(next)
                    .font(.system(size: 12, weight: .medium))
                    .foregroundStyle(.secondary)
            }
        default:
            VStack(spacing: 6) {
                LifeRing(fraction: day.fraction, color: LifeStyle.accent) {
                    VStack(spacing: 0) {
                        Text(day.percentText)
                            .font(.system(size: 20, weight: .bold, design: .rounded))
                            .lineLimit(1)
                            .minimumScaleFactor(0.6)
                        Text("lived").font(.system(size: 11)).opacity(0.7)
                    }
                    .padding(.horizontal, 12)
                }
                Text(next)
                    .font(.system(size: 11, weight: .medium))
                    .opacity(0.8)
            }
        }
    }
}

struct LifePercentWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: WidgetKind.lifePercent, provider: LifeProvider()) { entry in
            LifeContainer(entry: entry) { LifePercentView(day: $0) }
        }
        .configurationDisplayName("Life: Percentage")
        .description("How much of your life you have lived.")
        .supportedFamilies([.systemSmall, .accessoryCircular, .accessoryRectangular])
    }
}

// MARK: Året

private struct LifeYearView: View {
    let day: LifeDay

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(String(day.year))
                .font(.system(size: 13, weight: .bold))
                .opacity(0.7)
            Spacer(minLength: 0)
            Text(day.yearPercentText)
                .font(.system(size: 34, weight: .bold, design: .rounded))
                .lineLimit(1)
                .minimumScaleFactor(0.6)
            ProgressView(value: day.yearFraction)
                .tint(LifeStyle.now)
            Text("\(day.daysLeftInYear) days left")
                .font(.system(size: 13, weight: .medium))
                .opacity(0.8)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
    }
}

struct LifeYearWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: WidgetKind.lifeYear, provider: LifeProvider(hourly: true)) { entry in
            LifeContainer(entry: entry) { LifeYearView(day: $0) }
        }
        .configurationDisplayName("Life: This year")
        .description("How much of the year is gone.")
        .supportedFamilies([.systemSmall])
    }
}

// MARK: Bursdag

private struct LifeBirthdayView: View {
    let day: LifeDay
    @Environment(\.widgetFamily) private var family

    private var isToday: Bool { day.daysToBirthday == 0 }

    private var line: String {
        isToday ? "Happy birthday!" : "\(day.daysToBirthday) days until you turn \(day.nextAge)"
    }

    var body: some View {
        switch family {
        case .accessoryCircular:
            ZStack {
                AccessoryWidgetBackground()
                VStack(spacing: 0) {
                    Image(systemName: "birthday.cake.fill")
                        .font(.system(size: isToday ? 22 : 12))
                        .widgetAccentable()
                    if !isToday {
                        Text("\(day.daysToBirthday)")
                            .font(.system(size: 17, weight: .bold, design: .rounded))
                            .minimumScaleFactor(0.6)
                    }
                }
            }
        case .accessoryRectangular:
            VStack(alignment: .leading, spacing: 2) {
                Label(isToday ? "Today" : "Birthday", systemImage: "birthday.cake.fill")
                    .font(.system(size: 12, weight: .semibold))
                    .widgetAccentable()
                Text(line)
                    .font(.system(size: 15, weight: .bold, design: .rounded))
                    .lineLimit(2)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        case .accessoryInline:
            Text("\(Image(systemName: "birthday.cake")) \(line)")
        default:
            LifeRing(fraction: isToday ? 1 : day.birthdayProgress, color: LifeStyle.now) {
                VStack(spacing: 1) {
                    if isToday {
                        Text("🎂").font(.system(size: 36))
                        Text("Happy \(day.nextAge)!")
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                    } else {
                        Text("\(day.daysToBirthday)")
                            .font(.system(size: 34, weight: .bold, design: .rounded))
                        Text("days to \(day.nextAge)")
                            .font(.system(size: 11))
                            .opacity(0.75)
                    }
                }
            }
        }
    }
}

struct LifeBirthdayWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: WidgetKind.lifeBirthday, provider: LifeProvider()) { entry in
            LifeContainer(entry: entry) { LifeBirthdayView(day: $0) }
        }
        .configurationDisplayName("Life: Birthday")
        .description("Days until your next birthday.")
        .supportedFamilies([.systemSmall, .accessoryCircular, .accessoryRectangular, .accessoryInline])
    }
}
