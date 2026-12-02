import StoreKit
import SwiftUI

/// One-time tips through Apple's In-App Purchase (App Review requires IAP for tips to the
/// developer). The consumable products tip_1, tip_3, tip_5 and tip_10 are created in
/// App Store Connect; ios/StoreKit/Tips.storekit mirrors them for testing.
@MainActor @Observable
final class TipJar {
    static let productIDs = ["tip_1", "tip_3", "tip_5", "tip_10"]

    private(set) var products: [Product] = []
    private(set) var status: String? = "Loading tips…"
    private(set) var buying = false

    func load() async {
        do {
            products = try await Product.products(for: Self.productIDs).sorted { $0.price < $1.price }
            status = products.isEmpty ? "Tips aren't available right now." : nil
        } catch {
            status = "Tips aren't available right now."
        }
    }

    /// [purchase] shows Apple's purchase sheet over the current screen: SwiftUI's `\.purchase`
    /// action in the app, a scene-bound purchase in tests.
    func buy(_ product: Product, using purchase: (Product) async throws -> Product.PurchaseResult) async {
        buying = true; defer { buying = false }
        do {
            switch try await purchase(product) {
            case .success(.verified(let transaction)):
                await transaction.finish()
                status = "Thank you for the tip! 🔥"
            case .success(.unverified):
                status = "The tip couldn't be verified. If you were charged, Apple will refund it."
            case .pending:
                status = "Your tip is pending. Thank you!"
            case .userCancelled:
                break
            @unknown default:
                break
            }
        } catch {
            status = "The tip didn't go through. Nothing was charged."
        }
    }

    /// Finishes tips that complete outside the purchase sheet (Ask to Buy, interrupted purchases).
    /// Started once when the app launches.
    nonisolated static func finishUpdates() async {
        for await update in Transaction.updates {
            if case .verified(let transaction) = update { await transaction.finish() }
        }
    }
}

/// The "Support SmokeLog" section of Settings.
struct SupportSection: View {
    @State private var jar = TipJar()
    @Environment(\.purchase) private var purchase

    var body: some View {
        Section {
            Text("SmokeLog is free, with no ads. If it helped your cook, you can leave a tip. Tips are one-time and don't unlock anything.")
                .font(.footnote).foregroundStyle(.secondary)
            ForEach(jar.products, id: \.id) { product in
                Button {
                    Task { await jar.buy(product) { try await purchase($0) } }
                } label: {
                    HStack {
                        Text(product.displayName)
                        Spacer()
                        Text(product.displayPrice).foregroundStyle(.secondary)
                    }
                }
                .disabled(jar.buying)
            }
            if let status = jar.status { Text(status).font(.footnote) }
        } header: { Text("Support SmokeLog") }
        .task { await jar.load() }
    }
}
