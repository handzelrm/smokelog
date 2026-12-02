import StoreKit
import StoreKitTest
import UIKit
import XCTest
@testable import SmokeLog

/// Runs the tip jar against StoreKit/Tips.storekit (Apple's local test store).
@MainActor
final class TipJarTests: XCTestCase {
    private var session: SKTestSession!

    override func setUp() async throws {
        let url = try XCTUnwrap(Bundle(for: Self.self).url(forResource: "Tips", withExtension: "storekit"))
        session = try SKTestSession(contentsOf: url)
        session.resetToDefaultState()
        session.disableDialogs = true
        session.askToBuyEnabled = false
        session.clearTransactions()
    }

    /// Buys through the app's window scene, as the purchase sheet requires.
    private func buy(_ jar: TipJar, _ product: Product) async throws {
        let scene = try XCTUnwrap(UIApplication.shared.connectedScenes.first as? UIWindowScene)
        await jar.buy(product) { try await $0.purchase(confirmIn: scene) }
    }

    func testLoadsTipsInPriceOrder() async {
        let jar = TipJar()
        await jar.load()
        XCTAssertEqual(jar.products.map(\.id), ["tip_1", "tip_3", "tip_5", "tip_10"])
        XCTAssertNil(jar.status)
    }

    func testTipCanBeGivenTwice() async throws {
        let jar = TipJar()
        await jar.load()
        let tip = try XCTUnwrap(jar.products.first)
        try await buy(jar, tip)
        XCTAssertEqual(jar.status, "Thank you for the tip! 🔥")
        try await buy(jar, tip) // consumable: finishing the first one allows another
        XCTAssertEqual(jar.status, "Thank you for the tip! 🔥")
        XCTAssertEqual(session.allTransactions().count, 2)
    }

    func testFailedPurchaseSaysNothingCharged() async throws {
        let jar = TipJar()
        await jar.load()
        try await session.setSimulatedError(.generic(.unknown), forAPI: .purchase)
        try await buy(jar, try XCTUnwrap(jar.products.last))
        XCTAssertEqual(jar.status, "The tip didn't go through. Nothing was charged.")
    }
}
