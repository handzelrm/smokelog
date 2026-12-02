import Charts
import SwiftUI

/// Cooks of the same cut side by side: probe curves on one chart, a table of the numbers,
/// and Claude's comparison.
struct CompareView: View {
    let cookId: UUID
    @Environment(CookStore.self) private var store
    @Environment(AppSettings.self) private var settings
    @Environment(\.ai) private var ai
    @Environment(\.colorScheme) private var scheme
    @State private var allCuts = false
    /// Cooks the person picked; nil until they change the default selection.
    @State private var picked: Set<UUID>?
    @State private var question = ""
    @State private var result: String?
    @State private var error: String?
    @State private var busy = false
    @State private var sentToClaude = false

    /// The chart palette's categorical slots, one per compared cook.
    private var colors: [Color] {
        scheme == .dark
            ? [Color(hex: 0xD95926), Color(hex: 0x3987E5), Color(hex: 0x199E70), Color(hex: 0xC98500), Color(hex: 0xD55181)]
            : [Color(hex: 0xEB6834), Color(hex: 0x2A78D6), Color(hex: 0x1BAF7A), Color(hex: 0xEDA100), Color(hex: 0xE87BA4)]
    }

    var body: some View {
        if let base = store.cook(cookId) {
            let matches = CookCompare.matches(store.cooks, base, allCuts: allCuts)
            let selected = (picked ?? CookCompare.defaultSelection(matches, base)).filter { id in matches.contains { $0.id == id } }
            // Oldest first, so the table and chart read like a timeline.
            let shown = Array(matches.filter { selected.contains($0.id) }.reversed())
            let colorOf = Dictionary(uniqueKeysWithValues: shown.enumerated().map { ($1.id, colors[$0 % colors.count]) })
            List {
                if matches.count < 2 {
                    Text("This is your only \(base.displayTitle.lowercased()) cook so far. Log another one to compare them."
                         + (!base.cut.isEmpty && !allCuts ? " Or include every \(base.meat.lowercased()) cut below." : ""))
                        .foregroundStyle(.secondary)
                }
                Section {
                    ForEach(matches) { c in
                        let on = selected.contains(c.id)
                        Button {
                            var next = selected
                            if on { next.remove(c.id) } else if next.count < CookCompare.max { next.insert(c.id) }
                            picked = next
                        } label: {
                            HStack {
                                Circle().fill(colorOf[c.id] ?? .clear).frame(width: 10, height: 10)
                                Text([Fmt.date(c.sortDate), c.weightLb.map { "\(Fmt.num($0)) lb" }, allCuts && !c.cut.isEmpty ? c.cut : nil]
                                    .compactMap { $0 }.joined(separator: " · "))
                                    .foregroundStyle(.primary)
                                Spacer()
                                if let r = c.rating { Text(Fmt.stars(r)).font(.caption).foregroundStyle(.tint) }
                                Image(systemName: on ? "checkmark.circle.fill" : "circle").foregroundStyle(on ? Color.accentColor : .secondary)
                            }
                        }
                        .disabled(!on && selected.count >= CookCompare.max)
                    }
                    if !base.cut.isEmpty {
                        Toggle("Include every \(base.meat.lowercased()) cut", isOn: $allCuts)
                    }
                } header: { Text("Cooks") } footer: { Text("Pick up to \(CookCompare.max).") }

                if shown.count >= 2 {
                    Section {
                        let curves = shown.map { ($0, CookCompare.curve($0)) }
                        if curves.allSatisfy({ $0.1.count < 2 }) {
                            Text("None of these cooks has probe readings to chart.").foregroundStyle(.secondary)
                        } else {
                            overlayChart(curves, colorOf)
                        }
                    } header: { Text("Internal temperature") } footer: { Text("Main probe, hours since the meat went on.") }

                    Section("Side by side") { table(shown, colorOf) }
                    aiSection(shown)
                } else if matches.count >= 2 {
                    Text("Pick at least two cooks.").foregroundStyle(.secondary)
                }
            }
            .navigationTitle("Compare cooks")
            .inlineTitle()
        } else {
            ContentUnavailableView("Cook not found", systemImage: "questionmark")
        }
    }

    private struct ChartPoint: Identifiable {
        let id = UUID()
        let cook: UUID
        let segment: String
        let hours: Double
        let temp: Double
    }

    private func overlayChart(_ curves: [(Cook, [(hours: Double, temp: Double)])], _ colorOf: [UUID: Color]) -> some View {
        var points: [ChartPoint] = []
        for (c, curve) in curves {
            var segment = 0
            for (i, p) in curve.enumerated() {
                if i > 0, p.hours - curve[i - 1].hours > CookCompare.gapHours { segment += 1 }
                points.append(ChartPoint(cook: c.id, segment: "\(c.id)-\(segment)", hours: p.hours, temp: p.temp))
            }
        }
        return Chart(points) { p in
            LineMark(x: .value("Hours", p.hours), y: .value("°F", p.temp), series: .value("Line", p.segment))
                .foregroundStyle(colorOf[p.cook] ?? .gray)
                .lineStyle(StrokeStyle(lineWidth: 2.5, lineCap: .round, lineJoin: .round))
        }
        .chartXAxis {
            AxisMarks { v in
                AxisGridLine()
                AxisValueLabel { if let h = v.as(Double.self) { Text("\(Int(h))h") } }
            }
        }
        .chartYAxis {
            AxisMarks(position: .leading) { v in
                AxisGridLine()
                AxisValueLabel { if let f = v.as(Double.self) { Text("\(Int(f))°") } }
            }
        }
        .chartYScale(domain: yDomain(points.map(\.temp)))
        .frame(height: 220)
        .padding(.vertical, 4)
    }

    /// Whole 25°F steps around the data.
    private func yDomain(_ temps: [Double]) -> ClosedRange<Double> {
        guard let lo = temps.min(), let hi = temps.max() else { return 0...250 }
        let a = (lo / 25).rounded(.down) * 25, b = (hi / 25).rounded(.up) * 25
        return a...Swift.max(b, a + 50)
    }

    private func table(_ cooks: [Cook], _ colorOf: [UUID: Color]) -> some View {
        let rows = CookCompare.table(cooks)
        let labelW: CGFloat = 96, colW: CGFloat = 140
        return ScrollView(.horizontal, showsIndicators: false) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 0) {
                    Color.clear.frame(width: labelW, height: 4)
                    ForEach(cooks) { c in
                        Capsule().fill(colorOf[c.id] ?? .gray).frame(width: colW - 8, height: 4).padding(.trailing, 8)
                    }
                }
                .padding(.bottom, 6)
                ForEach(Array(rows.enumerated()), id: \.element.id) { i, r in
                    if i > 0 { Divider() }
                    HStack(alignment: .top, spacing: 0) {
                        Text(r.label).font(.caption).foregroundStyle(.secondary).frame(width: labelW, alignment: .leading)
                        ForEach(Array(r.values.enumerated()), id: \.offset) { _, v in
                            Text(v.isEmpty ? "–" : v)
                                .font(r.label == "Date" ? .subheadline.weight(.semibold) : .subheadline)
                                .frame(width: colW - 8, alignment: .leading)
                                .padding(.trailing, 8)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                    }
                    .padding(.vertical, 6)
                }
            }
        }
    }

    @ViewBuilder private func aiSection(_ cooks: [Cook]) -> some View {
        Section {
            if !settings.hasAI {
                Text("Add an Anthropic API key in Settings, or switch the AI assistant to the Claude app, to have Claude compare these cooks.")
                    .font(.footnote).foregroundStyle(.secondary)
            } else if let ai { AIConsentGate {
                Text("Claude looks at what changed between these cooks and what to try next time.")
                    .font(.footnote).foregroundStyle(.secondary)
                if let result { Text(result).textSelection(.enabled) }
                if let error { Text(error).foregroundStyle(.red).font(.footnote) }
                TextField("Ask something specific (optional)", text: $question, prompt: Text("e.g. Which wrap worked better?"), axis: .vertical)
                if settings.usesClaudeApp {
                    ClaudeShareButton(title: "Compare in Claude",
                                      prompt: { ai.compareRequestForClaudeApp(cooks, question: question) },
                                      onShare: { sentToClaude = true })
                    if sentToClaude {
                        Text("Pick Claude in the share sheet and send. Copy the reply and paste it here.")
                            .font(.footnote).foregroundStyle(.secondary)
                        PasteButton(payloadType: String.self) { strings in
                            guard let text = strings.first?.trimmingCharacters(in: .whitespacesAndNewlines), !text.isEmpty else { return }
                            Task { @MainActor in result = text }
                        }
                    }
                } else {
                    Button {
                        Task {
                            busy = true; error = nil
                            defer { busy = false }
                            do { result = try await ai.compare(cooks, question: question) }
                            catch { self.error = error.localizedDescription }
                        }
                    } label: {
                        HStack {
                            Label(question.isEmpty ? "Compare with AI" : "Ask", systemImage: "sparkles")
                            if busy { Spacer(); ProgressView() }
                        }
                    }
                    .disabled(busy)
                }
            } }
        } header: { Label("AI comparison", systemImage: "sparkles") }
    }
}
