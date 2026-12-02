import XCTest
@testable import SmokeLog

final class CookCompareTests: XCTestCase {
    private func cook(_ day: Int, _ meat: String, _ cut: String = "") -> Cook {
        var c = Cook()
        c.meat = meat; c.cut = cut
        c.startTime = Date(timeIntervalSince1970: Double(day) * 86_400)
        return c
    }

    func testMatchesSameMeatAndCutNewestFirst() {
        let a = cook(1, "Brisket", "Whole packer"), b = cook(2, "brisket ", "whole packer"), flat = cook(3, "Brisket", "Flat")
        let pork = cook(4, "Pork butt / shoulder"), e = cook(5, "Brisket", "Whole packer")
        let all = [a, b, flat, pork, e]
        XCTAssertEqual(CookCompare.matches(all, a).map(\.id), [e.id, b.id, a.id])
        XCTAssertEqual(CookCompare.matches(all, a, allCuts: true).map(\.id), [e.id, flat.id, b.id, a.id])
        XCTAssertEqual(CookCompare.matches(all, cook(9, "Brisket")).count, 4)
        let none = cook(9, "")
        XCTAssertEqual(CookCompare.matches(all, none).map(\.id), [none.id])
    }

    func testDefaultSelectionKeepsThisCookAndTheNewestOthers() {
        let all = (1...8).map { cook($0, "Brisket") }
        let sel = CookCompare.defaultSelection(CookCompare.matches(all, all[0]), all[0])
        XCTAssertEqual(sel.count, CookCompare.max)
        XCTAssertTrue(sel.contains(all[0].id) && sel.contains(all[7].id) && sel.contains(all[6].id))
    }

    private func readings(_ pts: [(Double, Double)]) -> [TempReading] {
        pts.map { TempReading(time: Date(timeIntervalSince1970: $0.0 * 3600), probeF: $0.1) }
    }

    func testStallIsTheLongestFlatStretch() {
        let r = readings([(0, 40), (2, 120), (3, 150), (4, 158), (5, 160), (6, 162), (7, 164), (8, 180), (9, 200)])
        XCTAssertEqual(CookCompare.stallMinutes(r), 180)
        XCTAssertEqual(CookCompare.stallMinutes(readings([(0, 140), (0.25, 150), (0.5, 160), (0.75, 170), (1, 180)])), 0)
        XCTAssertNil(CookCompare.stallMinutes(readings([(0, 40), (1, 100)])))
    }

    func testTableHidesMeasuresNoCookHas() {
        var a = cook(1, "Brisket"); a.weightLb = 14; a.offTime = a.startTime! + 12 * 3600; a.wrapMethod = WrapMethod.none; a.rating = 4
        var b = cook(2, "Brisket"); b.weightLb = 12
        let rows = Dictionary(uniqueKeysWithValues: CookCompare.table([a, b]).map { ($0.label, $0.values) })
        XCTAssertEqual(rows["Weight"], ["14 lb", "12 lb"])
        XCTAssertEqual(rows["Wrap"], ["Not wrapped", ""])
        XCTAssertEqual(rows["Rating"], ["★★★★☆", ""])
        XCTAssertEqual(rows["Hours per lb"]?.first, "0.86")
        XCTAssertNil(rows["Smoker"]); XCTAssertNil(rows["Stall"])
    }
}
