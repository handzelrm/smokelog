import Foundation

/// Side-by-side numbers for cooks of the same meat and cut (same rules as Android).
enum CookCompare {
    /// Most cooks shown side by side (and colors in the chart).
    static let max = 5
    /// Longest span the overlay chart shows, in hours; later readings are left off.
    static let chartHours = 36.0
    /// A chart line breaks where readings are more than this many hours apart.
    static let gapHours = 1.0

    private static func norm(_ s: String) -> String { s.trimmingCharacters(in: .whitespaces).lowercased() }

    /// Cooks of the same meat as `cook`, newest first, including it. Same cut too, unless
    /// `allCuts` or the cook has no cut.
    static func matches(_ all: [Cook], _ cook: Cook, allCuts: Bool = false) -> [Cook] {
        if cook.meat.trimmingCharacters(in: .whitespaces).isEmpty { return [cook] }
        return all.filter { c in
            norm(c.meat) == norm(cook.meat) && (allCuts || cook.cut.isEmpty || norm(c.cut) == norm(cook.cut))
        }.sorted { $0.sortDate > $1.sortDate }
    }

    /// The cooks picked at first: this one plus the most recent others, up to `max`.
    static func defaultSelection(_ matches: [Cook], _ cook: Cook) -> Set<UUID> {
        Set(([cook.id] + matches.filter { $0.id != cook.id }.map(\.id)).prefix(max))
    }

    /// The longest time, in minutes, the meat probe stayed within an 8°F band while between
    /// 140 and 185°F: the stall. 0 when no stretch lasted 30 minutes; nil without probe
    /// readings in that range.
    static func stallMinutes(_ readings: [TempReading]) -> Int? {
        let pts = readings.sorted { $0.time < $1.time }
            .compactMap { r in r.mainProbeF.map { (r.time, $0) } }
            .filter { (140...185).contains($0.1) }
        guard pts.count >= 2 else { return nil }
        var best = 0.0
        for i in pts.indices {
            var lo = pts[i].1, hi = lo, j = i
            while j + 1 < pts.count {
                let v = pts[j + 1].1
                if Swift.max(hi, v) - Swift.min(lo, v) > 8 { break }
                // A gap of over an hour isn't a continuous stall.
                if pts[j + 1].0.timeIntervalSince(pts[j].0) > 3600 { break }
                lo = Swift.min(lo, v); hi = Swift.max(hi, v); j += 1
            }
            best = Swift.max(best, pts[j].0.timeIntervalSince(pts[i].0))
        }
        let minutes = Int(best / 60)
        return minutes >= 30 ? minutes : 0
    }

    struct Row: Identifiable {
        let label: String
        let values: [String]
        var id: String { label }
    }

    /// The comparison table: one row per measure, one value per cook (blank = not recorded).
    static func table(_ cooks: [Cook]) -> [Row] {
        func row(_ label: String, _ f: (Cook) -> String?) -> Row { Row(label: label, values: cooks.map { f($0) ?? "" }) }
        func nonEmpty(_ s: String) -> String? { s.isEmpty ? nil : s }
        let rows = [
            row("Date") { Fmt.date($0.sortDate) },
            row("Cut") { nonEmpty($0.cut) },
            row("Weight") { $0.weightLb.map { "\(Fmt.num($0)) lb" } },
            row("Pit") { $0.smokerTempF.map { "\($0)°F" } },
            row("Smoker") { nonEmpty($0.smoker) },
            row("Pellets / wood") { nonEmpty($0.fuel) },
            row("Seasoning") { nonEmpty($0.seasoning) },
            row("Total cook") { $0.cookMinutes.map { Fmt.duration($0) } },
            row("Hours per lb") { c in
                guard let m = c.cookMinutes, let w = c.weightLb, w > 0 else { return nil }
                return String(format: "%.2f", Double(m) / 60 / w)
            },
            row("Stall") { stallMinutes($0.readings).map { $0 == 0 ? "None" : Fmt.duration($0) } },
            row("Wrap") { c in
                if c.wrapMethod == WrapMethod.none { return "Not wrapped" }
                if c.wrapTime == nil && c.wrapMethod == nil { return nil }
                return [c.wrapMethod?.label, c.wrapInternalF.map { "at \($0)°F" }, c.wrapElapsedMinutes.map { "\(Fmt.duration($0)) in" }]
                    .compactMap { $0 }.joined(separator: ", ")
            },
            row("Pulled at") { $0.offInternalF.map { "\($0)°F" } },
            row("Rest") { c in nonEmpty([c.effectiveRestMinutes.map { Fmt.duration($0) }, c.restLocation?.label].compactMap { $0 }.joined(separator: ", ")) },
            row("Rating") { $0.rating.map(Fmt.stars) },
            row("Result") { nonEmpty($0.resultNotes) },
            row("Next time") { nonEmpty($0.nextCookNotes) },
        ]
        // Hide measures no cook has.
        return rows.filter { $0.label == "Date" || $0.values.contains { !$0.isEmpty } }
    }

    /// Main-probe curve as (hours since the meat went on, °F), for the overlay chart.
    static func curve(_ cook: Cook) -> [(hours: Double, temp: Double)] {
        let sorted = cook.readings.sorted { $0.time < $1.time }
        guard let t0 = cook.startTime ?? sorted.first?.time else { return [] }
        return sorted.compactMap { r in r.mainProbeF.map { (r.time.timeIntervalSince(t0) / 3600, $0) } }
            .filter { (0...chartHours).contains($0.hours) }
    }
}
