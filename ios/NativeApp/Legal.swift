import SwiftUI

enum LegalDocument: String, CaseIterable {
    case privacy = "privacy-policy"
    case terms = "terms-of-use"

    var title: String { L10n.string(self == .privacy ? "legal_privacy" : "legal_terms") }

    func load() -> [String]? {
        guard let url = Bundle.main.url(forResource: rawValue, withExtension: "md", subdirectory: "legal/en"),
              let text = try? String(contentsOf: url, encoding: .utf8) else { return nil }
        let lines = text.split(whereSeparator: \.isNewline)
            .map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        guard lines.first == (self == .privacy ? "# Privacy Policy" : "# Terms of Use"),
              lines.dropFirst().first?.hasPrefix("Last updated: ") == true,
              lines.last?.hasPrefix("<mailto:") == true, lines.last?.hasSuffix(">") == true else { return nil }
        var section = 0
        for (index, line) in lines.enumerated() where line.hasPrefix("## ") {
            section += 1
            guard line.hasPrefix("## \(section). "), index + 1 < lines.count,
                  !lines[index + 1].hasPrefix("## ") else { return nil }
        }
        guard section > 1, lines.dropLast().last == "## \(section). Contact Us" else { return nil }
        return Array(lines.dropFirst())
    }
}

struct LegalReader: View {
    let document: LegalDocument
    @State private var lines: [String]?
    @Environment(\.openURL) private var openURL
    @State private var failedLink: URL?
    @State private var failed = false

    private func reload() {
        lines = document.load()
        failed = lines == nil
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                if let lines {
                    ForEach(lines.indices, id: \.self) { index in
                        let line = lines[index]
                        if line.hasPrefix("## ") {
                            Text(String(line.dropFirst(3))).font(.headline).padding(.top, 12)
                                .accessibilityAddTraits(.isHeader)
                        } else if line.hasPrefix("<"), line.hasSuffix(">"),
                                  let url = URL(string: String(line.dropFirst().dropLast())),
                                  url.scheme == "https" || url.scheme == "mailto" {
                            let label = AttributedString(url.absoluteString.replacingOccurrences(of: "mailto:", with: ""))
                            if failedLink == url {
                                Text(L10n.string("legal_link_error"))
                                Text(label)
                            } else {
                                Text(link(label, to: url))
                                    .environment(\.openURL, OpenURLAction { destination in
                                        openURL(destination) { opened in
                                            failedLink = opened ? nil : destination
                                        }
                                        return .handled
                                    })
                            }
                        } else {
                            Text(verbatim: line).lineSpacing(3)
                        }
                    }
                } else if failed {
                    Text(L10n.string("legal_load_error"))
                    retryButton
                } else {
                    ProgressView()
                }
            }.frame(maxWidth: .infinity, alignment: .leading).padding(20).textSelection(.enabled)
        }.background(Palette.background.ignoresSafeArea()).foregroundStyle(Palette.text)
            .navigationBarHidden(false).navigationBarTitleDisplayMode(.inline).navigationTitle(document.title)
            .task(id: document) { reload() }
    }

    private func link(_ label: AttributedString, to url: URL) -> AttributedString {
        var result = label
        result.link = url
        result.underlineStyle = .single
        return result
    }

    private var retryButton: some View {
        Button(action: reload) {
            Text(L10n.string("files_retry")).fontWeight(.semibold)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                .padding(8).frame(maxWidth: .infinity, minHeight: 48)
                .background(Palette.accent).cornerRadius(12)
        }.buttonStyle(.plain)
    }
}
