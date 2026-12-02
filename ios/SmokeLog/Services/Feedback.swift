import Foundation
#if canImport(UIKit)
import UIKit
#endif

/// Feedback goes to the project's GitHub issues, using the same templates as the website, with
/// the app version and iPhone filled in. The person reviews and posts it in the browser.
enum Feedback: CaseIterable, Identifiable {
    case bug, feature
    var id: Self { self }

    var label: String { self == .bug ? "Report a problem" : "Suggest a feature" }
    var systemImage: String { self == .bug ? "ladybug" : "lightbulb" }
    private var ghLabel: String { self == .bug ? "bug" : "enhancement" }
    private var body: String {
        switch self {
        case .bug: "**What happened?**\n\n\n**What did you expect?**\n\n\n**Steps to reproduce**\n1.\n2.\n"
        case .feature: "**What would you like SmokeLog to do?**\n\n\n**Why? What cook or situation would it help with?**\n\n\n**Anything else (screenshots, examples, other apps that do it well)?**\n"
        }
    }

    static var deviceLine: String {
        let info = Bundle.main.infoDictionary
        let version = info?["CFBundleShortVersionString"] as? String ?? "?"
        let build = info?["CFBundleVersion"] as? String ?? "?"
        #if canImport(UIKit)
        let os = "iOS \(UIDevice.current.systemVersion)"
        #else
        let os = ProcessInfo.processInfo.operatingSystemVersionString
        #endif
        var size = utsname(); uname(&size)
        let model = withUnsafeBytes(of: &size.machine) { String(decoding: $0.prefix { $0 != 0 }, as: UTF8.self) }
        return "SmokeLog \(version) (\(build)) · \(os) · \(model)"
    }

    var url: URL {
        var c = URLComponents(string: "https://github.com/handzelrm/smokelog/issues/new")!
        c.queryItems = [URLQueryItem(name: "labels", value: ghLabel),
                        URLQueryItem(name: "body", value: body + "\n---\n" + Self.deviceLine)]
        return c.url!
    }
}
