import SwiftUI

/// Asks once before SmokeLog sends anything to Anthropic (or hands it to the Claude app).
/// App Review requires explicit permission before personal data goes to a third-party AI.
enum AIConsent {
    static let key = "ai_consent"
    static let privacyURL = URL(string: "https://github.com/handzelrm/smokelog/blob/main/docs/PRIVACY.md")!
    static let title = "Share cook data with Claude?"
    static let message = """
        The AI pitmaster sends what it needs to answer to Anthropic, the company that makes Claude: \
        the cook's details (meat, weight, times, temperatures and temperature readings), your notes, \
        details and notes from your similar past cooks, and your question. Photos and your Traeger login are never sent.

        With the API key option SmokeLog sends it directly; with the Claude app option SmokeLog opens \
        the share sheet with that text. Anthropic handles it under its own privacy policy.

        You can withdraw this in Settings. Nothing is sent unless you tap an AI button.
        """
}

/// Shows [content] once the user has allowed sharing with Claude; until then, the explanation and an Allow button.
struct AIConsentGate<Content: View>: View {
    @AppStorage(AIConsent.key) private var granted = false
    @ViewBuilder var content: () -> Content

    var body: some View {
        if granted {
            content()
        } else {
            VStack(alignment: .leading, spacing: 8) {
                Text(AIConsent.title).font(.headline)
                Text(AIConsent.message).font(.footnote).foregroundStyle(.secondary)
            }
            Button("Allow sharing with Claude") { granted = true }
        }
    }
}
